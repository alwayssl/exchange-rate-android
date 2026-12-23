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

class ExchangeRateRepository(
    context: Context,
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getCachedRates(): ExchangeRates? {
        val raw = prefs.getString(KEY_CACHED_RATES, null) ?: return null
        return ExchangeRateParser.fromCacheJson(raw)
    }

    private fun saveCachedRates(rates: ExchangeRates) {
        val json = ExchangeRateParser.toCacheJson(rates)
        prefs.edit().putString(KEY_CACHED_RATES, json).apply()
    }

    /**
     * Loads exchange rates ensuring today's rate is always fetched when missing or outdated.
     */
    suspend fun loadRates(forceRefresh: Boolean = false): FetchResult = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val nowMillis = System.currentTimeMillis()
        val cached = getCachedRates()

        if (!forceRefresh && !ExchangeRateParser.shouldRefresh(cached, today, nowMillis)) {
            return@withContext FetchResult.Success(rates = cached!!, fromCache = true)
        }

        val todayIso = today.format(DateTimeFormatter.ISO_LOCAL_DATE)

        // Primary provider: ExchangeRate-API (daily UTC update, 6-digit precision via USD base)
        val primaryResult = runCatching {
            val body = httpGet(PRIMARY_URL)
            ExchangeRateParser.parseOpenErApiUsd(
                jsonText = body,
                fetchedDate = todayIso,
                fetchedAtMillis = nowMillis,
            )
        }

        val fetched = primaryResult.getOrElse {
            // Fallback provider: Frankfurter (open-source central bank rates, EUR base)
            runCatching {
                val body = httpGet(FALLBACK_URL)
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

    private fun httpGet(urlString: String): String {
        val url = URL(urlString)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "ExchangeRateApp/1.0")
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

        private const val PRIMARY_URL = "https://open.er-api.com/v6/latest/USD"
        private const val FALLBACK_URL =
            "https://api.frankfurter.dev/v1/latest?base=EUR&symbols=KRW,JPY,USD,AUD"

        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 8_000
    }
}
