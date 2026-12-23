package com.example.exchangerate.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object ExchangeRateParser {

    /**
     * Parses https://open.er-api.com/v6/latest/USD response for all supported currencies present.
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
        validatePositive(krwPerUsd, "KRW")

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

        val krwPerUnit = mutableMapOf<Currency, Double>()
        Currency.entries.forEach { currency ->
            if (currency == Currency.USD) {
                krwPerUnit[currency] = krwPerUsd
            } else if (ratesObj.has(currency.code)) {
                val perUsd = ratesObj.optDouble(currency.code, Double.NaN)
                if (perUsd.isFinite() && perUsd > 0.0) {
                    krwPerUnit[currency] = krwPerUsd / perUsd
                }
            }
        }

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
     * Parses https://api.frankfurter.dev/v1/latest?base=EUR response for all supported currencies present.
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
        validatePositive(krwPerEur, "KRW")

        val krwPerUnit = mutableMapOf<Currency, Double>()
        Currency.entries.forEach { currency ->
            if (currency == Currency.EUR) {
                krwPerUnit[currency] = krwPerEur
            } else if (ratesObj.has(currency.code)) {
                val perEur = ratesObj.optDouble(currency.code, Double.NaN)
                if (perEur.isFinite() && perEur > 0.0) {
                    krwPerUnit[currency] = krwPerEur / perEur
                }
            }
        }

        return ExchangeRates(
            krwPerUnit = krwPerUnit,
            rateDate = rateDate,
            fetchedDate = fetchedDate,
            fetchedAtMillis = fetchedAtMillis,
            sourceName = "Frankfurter (중앙은행 기준)",
            sourceUpdatedLabel = rateDate,
        )
    }

    /**
     * Parses https://api.frankfurter.dev/v1/{start}..{end}?base={CODE}&symbols=KRW into sorted display-unit points.
     */
    fun parseHistoryJson(
        jsonText: String,
        currency: Currency,
        fetchedDate: String,
    ): RateHistory {
        val root = JSONObject(jsonText)
        val ratesObj = root.getJSONObject("rates")
        val dates = mutableListOf<String>()
        val iter = ratesObj.keys()
        while (iter.hasNext()) {
            dates.add(iter.next())
        }
        dates.sort()

        val points = dates.mapNotNull { date ->
            val dayObj = ratesObj.optJSONObject(date) ?: return@mapNotNull null
            val rawKrwPerOne = dayObj.optDouble("KRW", Double.NaN)
            if (!rawKrwPerOne.isFinite() || rawKrwPerOne <= 0.0) return@mapNotNull null
            HistoricalRatePoint(
                date = date,
                rate = rawKrwPerOne * currency.baseUnit,
            )
        }

        require(points.isNotEmpty()) { "No historical rate data for ${currency.code}" }

        return RateHistory(
            currency = currency,
            points = points,
            startDate = root.optString("start_date").ifBlank { points.first().date },
            endDate = root.optString("end_date").ifBlank { points.last().date },
            fetchedDate = fetchedDate,
        )
    }

    fun toCacheJson(rates: ExchangeRates): String {
        val ratesObj = JSONObject()
        rates.krwPerUnit.forEach { (currency, value) ->
            if (value.isFinite() && value > 0.0) {
                ratesObj.put(currency.code, value)
            }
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
            val krwPerUnit = mutableMapOf<Currency, Double>()
            val keys = ratesObj.keys()
            while (keys.hasNext()) {
                val code = keys.next()
                val currency = Currency.fromCode(code) ?: continue
                val value = ratesObj.optDouble(code, Double.NaN)
                if (value.isFinite() && value > 0.0) {
                    krwPerUnit[currency] = value
                }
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

    fun historyToCacheJson(history: RateHistory): String {
        val pointsArr = JSONArray()
        history.points.forEach { point ->
            pointsArr.put(
                JSONObject()
                    .put("date", point.date)
                    .put("rate", point.rate)
            )
        }
        return JSONObject()
            .put("code", history.currency.code)
            .put("startDate", history.startDate)
            .put("endDate", history.endDate)
            .put("fetchedDate", history.fetchedDate)
            .put("sourceName", history.sourceName)
            .put("points", pointsArr)
            .toString()
    }

    fun historyFromCacheJson(jsonText: String): RateHistory? {
        return runCatching {
            val root = JSONObject(jsonText)
            val currency = Currency.fromCode(root.getString("code")) ?: return null
            val pointsArr = root.getJSONArray("points")
            val points = buildList {
                for (i in 0 until pointsArr.length()) {
                    val obj = pointsArr.getJSONObject(i)
                    val date = obj.getString("date")
                    val rate = obj.getDouble("rate")
                    if (rate.isFinite() && rate > 0.0) {
                        add(HistoricalRatePoint(date = date, rate = rate))
                    }
                }
            }
            if (points.isEmpty()) return null
            RateHistory(
                currency = currency,
                points = points,
                startDate = root.optString("startDate", points.first().date),
                endDate = root.optString("endDate", points.last().date),
                fetchedDate = root.getString("fetchedDate"),
                sourceName = root.optString("sourceName", "Frankfurter (중앙은행 기준)"),
            )
        }.getOrNull()
    }

    fun shouldRefresh(
        cached: ExchangeRates?,
        today: LocalDate,
        nowMillis: Long,
        staleCheckIntervalMillis: Long = 60L * 60L * 1000L,
    ): Boolean {
        if (cached == null || !cached.hasAllCurrencies()) return true
        if (!cached.isFetchedOn(today)) return true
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
