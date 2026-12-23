package com.example.exchangerate.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter

sealed class FetchResult {
    data class Success(val rates: ExchangeRates, val fromCache: Boolean) : FetchResult()
    data class Error(val message: String, val fallbackRates: ExchangeRates?) : FetchResult()
}

sealed class HistoryFetchResult {
    data class Success(val history: RateHistory, val fromCache: Boolean) : HistoryFetchResult()
    data class Unsupported(val message: String) : HistoryFetchResult()
    data class Error(val message: String, val fallback: RateHistory?) : HistoryFetchResult()
}

class ExchangeRateRepository(
    context: Context,
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSelectedCurrencies(): List<Currency> {
        val raw = prefs.getString(KEY_SELECTED_CURRENCIES, null) ?: return Currency.defaults
        val parsed = raw.split(",")
            .mapNotNull { Currency.fromCode(it.trim()) }
            .distinct()
        return parsed.ifEmpty { Currency.defaults }
    }

    fun saveSelectedCurrencies(currencies: List<Currency>) {
        val serialized = currencies.distinct().joinToString(",") { it.code }
        prefs.edit().putString(KEY_SELECTED_CURRENCIES, serialized).apply()
    }

    fun getCachedRates(): ExchangeRates? {
        val raw = prefs.getString(KEY_CACHED_RATES, null) ?: return null
        return ExchangeRateParser.fromCacheJson(raw)
    }

    private fun saveCachedRates(rates: ExchangeRates) {
        val json = ExchangeRateParser.toCacheJson(rates)
        prefs.edit().putString(KEY_CACHED_RATES, json).apply()
    }

    private fun getCachedHistory(currency: Currency): RateHistory? {
        val raw = prefs.getString(historyKey(currency), null) ?: return null
        return ExchangeRateParser.historyFromCacheJson(raw)
    }

    private fun saveCachedHistory(history: RateHistory) {
        val json = ExchangeRateParser.historyToCacheJson(history)
        prefs.edit().putString(historyKey(history.currency), json).apply()
    }

    /**
     * Loads exchange rates ensuring today's rate is always fetched when missing or outdated.
     */
    suspend fun loadRates(forceRefresh: Boolean = false): FetchResult = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val nowMillis = System.currentTimeMillis()
        val cached = getCachedRates()

        // Ensure cache also contains newly supported currencies (e.g. after upgrading from v0.1)
        val hasExtendedCurrencies = cached?.let { it.krwPerUnit.size >= 10 } ?: false
        if (!forceRefresh && hasExtendedCurrencies && !ExchangeRateParser.shouldRefresh(cached, today, nowMillis)) {
            return@withContext FetchResult.Success(rates = cached!!, fromCache = true)
        }

        val todayIso = today.format(DateTimeFormatter.ISO_LOCAL_DATE)

        // Primary provider: ExchangeRate-API (daily UTC update, all 28 supported currencies)
        val primaryResult = runCatching {
            val body = httpGet(PRIMARY_URL, readTimeoutMs = 10_000)
            ExchangeRateParser.parseOpenErApiUsd(
                jsonText = body,
                fetchedDate = todayIso,
                fetchedAtMillis = nowMillis,
            )
        }

        val fetched = primaryResult.getOrElse {
            // Fallback provider: Frankfurter (open-source central bank rates, EUR base)
            runCatching {
                val body = httpGet(FALLBACK_URL, readTimeoutMs = 12_000)
                ExchangeRateParser.parseFrankfurterEur(
                    jsonText = body,
                    fetchedDate = todayIso,
                    fetchedAtMillis = nowMillis,
                )
            }.getOrNull()
        }

        if (fetched != null && fetched.hasAllCurrencies()) {
            saveCachedRates(fetched)
            FetchResult.Success(rates = fetched, fromCache = false)
        } else {
            val errorMsg = if (cached != null) {
                "최신 환율을 불러오지 못해 ${cached.formattedRateDateKorean()} 기준 환율을 표시합니다."
            } else {
                "인터넷 연결을 확인하고 다시 시도해주세요."
            }
            FetchResult.Error(message = errorMsg, fallbackRates = cached)
        }
    }

    /**
     * Loads the past 3 months of daily KRW exchange rates for a single currency.
     */
    suspend fun loadThreeMonthHistory(
        currency: Currency,
        forceRefresh: Boolean = false,
    ): HistoryFetchResult = withContext(Dispatchers.IO) {
        if (!currency.supportsHistory) {
            return@withContext HistoryFetchResult.Unsupported(
                "${currency.koreanName}는 무료 중앙은행 API에서 3개월 변동 그래프 데이터를 제공하지 않습니다."
            )
        }

        val today = LocalDate.now()
        val cached = getCachedHistory(currency)
        if (!forceRefresh && cached != null && cached.isFetchedOn(today)) {
            return@withContext HistoryFetchResult.Success(history = cached, fromCache = true)
        }

        val startIso = today.minusMonths(3).format(DateTimeFormatter.ISO_LOCAL_DATE)
        val endIso = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val url = "https://api.frankfurter.dev/v1/$startIso..$endIso?base=${currency.code}&symbols=KRW"

        // Retry once on transient network timeout
        var lastError: Throwable? = null
        repeat(2) {
            val attempt = runCatching {
                val body = httpGet(url, readTimeoutMs = 15_000)
                ExchangeRateParser.parseHistoryJson(
                    jsonText = body,
                    currency = currency,
                    fetchedDate = endIso,
                )
            }
            attempt.onSuccess { history ->
                saveCachedHistory(history)
                return@withContext HistoryFetchResult.Success(history = history, fromCache = false)
            }
            lastError = attempt.exceptionOrNull()
        }

        val message = if (cached != null) {
            "최신 3개월 데이터를 불러오지 못해 이전 그래프를 표시합니다."
        } else {
            lastError?.let { "3개월 환율 그래프를 불러오지 못했습니다. 잠시 후 다시 시도해주세요." }
                ?: "3개월 환율 그래프를 불러오지 못했습니다."
        }
        HistoryFetchResult.Error(message = message, fallback = cached)
    }

    private fun historyKey(currency: Currency): String = "history_cache_v1_${currency.code}"

    private fun httpGet(urlString: String, readTimeoutMs: Int = READ_TIMEOUT_MS): String {
        val url = URL(urlString)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = readTimeoutMs
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "ExchangeRateApp/0.2.0")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("HTTP $code from $urlString")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val PREFS_NAME = "exchange_rate_cache"
        private const val KEY_CACHED_RATES = "cached_rates_v1"
        private const val KEY_SELECTED_CURRENCIES = "selected_currencies_v1"

        private const val PRIMARY_URL = "https://open.er-api.com/v6/latest/USD"
        private const val FALLBACK_URL = "https://api.frankfurter.dev/v1/latest?base=EUR"

        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 10_000
    }
}
