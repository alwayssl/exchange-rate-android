package com.example.exchangerate.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ExchangeRates(
    /** Exchange rate expressed as KRW per 1 unit of foreign currency (e.g. 1 JPY -> ~8.27 KRW). */
    val krwPerUnit: Map<Currency, Double>,
    /** Date reported by the exchange rate provider (yyyy-MM-dd). */
    val rateDate: String,
    /** Local device date when these rates were fetched (yyyy-MM-dd). */
    val fetchedDate: String,
    /** Epoch millis when these rates were fetched. */
    val fetchedAtMillis: Long,
    /** Human-readable provider name shown in UI. */
    val sourceName: String,
    /** Original provider update timestamp text if available. */
    val sourceUpdatedLabel: String = "",
) {
    fun rateFor(currency: Currency): Double? = krwPerUnit[currency]

    fun hasAllCurrencies(): Boolean = Currency.entries.all { currency ->
        val rate = krwPerUnit[currency]
        rate != null && rate.isFinite() && rate > 0.0
    }

    fun isFetchedOn(today: LocalDate): Boolean =
        fetchedDate == today.format(DateTimeFormatter.ISO_LOCAL_DATE)

    fun isRateDatedOn(today: LocalDate): Boolean =
        rateDate == today.format(DateTimeFormatter.ISO_LOCAL_DATE)

    fun formattedRateDateKorean(): String = formatDateKorean(rateDate)

    companion object {
        private val koreanFormatter = DateTimeFormatter.ofPattern("yyyy년 M월 d일", Locale.KOREAN)

        fun formatDateKorean(isoDate: String): String {
            return runCatching {
                LocalDate.parse(isoDate, DateTimeFormatter.ISO_LOCAL_DATE).format(koreanFormatter)
            }.getOrDefault(isoDate)
        }
    }
}
