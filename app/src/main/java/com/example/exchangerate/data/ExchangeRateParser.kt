package com.example.exchangerate.data

import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object ExchangeRateParser {

    /**
     * Parses https://open.er-api.com/v6/latest/USD response.
     * Using USD as base gives 6 significant digits for KRW, JPY, EUR, and AUD.
     */
    fun parseOpenErApiUsd(
        jsonText: String,
        fetchedDate: String,
        fetchedAtMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ExchangeRates {
        val root = JSONObject(jsonText)
        val result = root.optString("result")
        require(result == "success") { "ExchangeRate-API returned result='$result'" }

        val ratesObj = root.getJSONObject("rates")
        val krwPerUsd = ratesObj.getDouble("KRW")
        val jpyPerUsd = ratesObj.getDouble("JPY")
        val eurPerUsd = ratesObj.getDouble("EUR")
        val audPerUsd = ratesObj.getDouble("AUD")

        validatePositive(krwPerUsd, "KRW")
        validatePositive(jpyPerUsd, "JPY")
        validatePositive(eurPerUsd, "EUR")
        validatePositive(audPerUsd, "AUD")

        val unixSeconds = root.optLong("time_last_update_unix", 0L)
        val rateDate = if (unixSeconds > 0L) {
            Instant.ofEpochSecond(unixSeconds)
                .atZone(zoneId)
                .toLocalDate()
                .format(DateTimeFormatter.ISO_LOCAL_DATE)
        } else {
            fetchedDate
        }

        val sourceUpdatedLabel = if (unixSeconds > 0L) {
            val formatter = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm", LocaleHolder.KOREAN)
            Instant.ofEpochSecond(unixSeconds).atZone(zoneId).format(formatter)
        } else {
            root.optString("time_last_update_utc", "")
        }

        val krwPerUnit = mapOf(
            Currency.USD to krwPerUsd,
            Currency.JPY to (krwPerUsd / jpyPerUsd),
            Currency.EUR to (krwPerUsd / eurPerUsd),
            Currency.AUD to (krwPerUsd / audPerUsd),
        )

        return ExchangeRates(
            krwPerUnit = krwPerUnit,
            rateDate = rateDate,
            fetchedDate = fetchedDate,
            fetchedAtMillis = fetchedAtMillis,
            sourceName = "ExchangeRate-API",
            sourceUpdatedLabel = sourceUpdatedLabel,
        )
    }

    /**
     * Parses https://api.frankfurter.dev/v1/latest?base=EUR&symbols=KRW,JPY,USD,AUD response.
     * Using EUR as base avoids rounding loss from KRW's small fractional values.
     */
    fun parseFrankfurterEur(
        jsonText: String,
        fetchedDate: String,
        fetchedAtMillis: Long,
    ): ExchangeRates {
        val root = JSONObject(jsonText)
        val rateDate = root.optString("date").takeIf { it.isNotBlank() } ?: fetchedDate
        val ratesObj = root.getJSONObject("rates")

        val krwPerEur = ratesObj.getDouble("KRW")
        val jpyPerEur = ratesObj.getDouble("JPY")
        val usdPerEur = ratesObj.getDouble("USD")
        val audPerEur = ratesObj.getDouble("AUD")

        validatePositive(krwPerEur, "KRW")
        validatePositive(jpyPerEur, "JPY")
        validatePositive(usdPerEur, "USD")
        validatePositive(audPerEur, "AUD")

        val krwPerUnit = mapOf(
            Currency.EUR to krwPerEur,
            Currency.USD to (krwPerEur / usdPerEur),
            Currency.JPY to (krwPerEur / jpyPerEur),
            Currency.AUD to (krwPerEur / audPerEur),
        )

        return ExchangeRates(
            krwPerUnit = krwPerUnit,
            rateDate = rateDate,
            fetchedDate = fetchedDate,
            fetchedAtMillis = fetchedAtMillis,
            sourceName = "Frankfurter (중앙은행 기준)",
            sourceUpdatedLabel = rateDate,
        )
    }

    fun toCacheJson(rates: ExchangeRates): String {
        val ratesObj = JSONObject()
        Currency.entries.forEach { currency ->
            val value = rates.krwPerUnit[currency] ?: return@forEach
            ratesObj.put(currency.code, value)
        }
        return JSONObject()
            .put("rates", ratesObj)
            .put("rateDate", rates.rateDate)
            .put("fetchedDate", rates.fetchedDate)
            .put("fetchedAtMillis", rates.fetchedAtMillis)
            .put("sourceName", rates.sourceName)
            .put("sourceUpdatedLabel", rates.sourceUpdatedLabel)
            .toString()
    }

    fun fromCacheJson(jsonText: String): ExchangeRates? {
        return runCatching {
            val root = JSONObject(jsonText)
            val ratesObj = root.getJSONObject("rates")
            val krwPerUnit = Currency.entries.associateWith { currency ->
                val v = ratesObj.getDouble(currency.code)
                validatePositive(v, currency.code)
                v
            }
            val parsed = ExchangeRates(
                krwPerUnit = krwPerUnit,
                rateDate = root.getString("rateDate"),
                fetchedDate = root.getString("fetchedDate"),
                fetchedAtMillis = root.getLong("fetchedAtMillis"),
                sourceName = root.optString("sourceName", "캐시됨"),
                sourceUpdatedLabel = root.optString("sourceUpdatedLabel", ""),
            )
            if (parsed.hasAllCurrencies()) parsed else null
        }.getOrNull()
    }

    fun shouldRefresh(
        cached: ExchangeRates?,
        today: LocalDate,
        nowMillis: Long,
        staleCheckIntervalMillis: Long = 60L * 60L * 1000L, // 1 hour re-check if provider date < today
    ): Boolean {
        if (cached == null || !cached.hasAllCurrencies()) return true
        // Always refresh when device date rolls over to a new day
        if (!cached.isFetchedOn(today)) return true
        // If already fetched today, still re-check hourly when provider date hasn't rolled over yet
        if (!cached.isRateDatedOn(today) && (nowMillis - cached.fetchedAtMillis) >= staleCheckIntervalMillis) {
            return true
        }
        return false
    }

    private fun validatePositive(value: Double, code: String) {
        require(value.isFinite() && value > 0.0) { "Invalid rate for $code: $value" }
    }

    private object LocaleHolder {
        val KOREAN: java.util.Locale = java.util.Locale.KOREAN
    }
}
