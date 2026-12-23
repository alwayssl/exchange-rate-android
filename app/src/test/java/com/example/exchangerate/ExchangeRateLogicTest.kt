package com.example.exchangerate

import com.example.exchangerate.data.Currency
import com.example.exchangerate.data.CurrencyCalculator
import com.example.exchangerate.data.ExchangeRateParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ExchangeRateLogicTest {

    private val sampleOpenErJson = """
        {
          "result": "success",
          "time_last_update_unix": 1797984151,
          "time_last_update_utc": "Wed, 23 Dec 2026 00:02:31 +0000",
          "base_code": "USD",
          "rates": {
            "KRW": 1337.544435,
            "JPY": 161.641948,
            "EUR": 0.934368,
            "AUD": 1.538218,
            "GBP": 0.781844,
            "CNY": 6.712404,
            "THB": 34.071202,
            "VND": 26071.876599,
            "TWD": 33.103167
          }
        }
    """.trimIndent()

    private val sampleFrankfurterJson = """
        {
          "amount": 1.0,
          "base": "EUR",
          "date": "2026-12-22",
          "rates": {
            "AUD": 1.6458,
            "JPY": 172.84,
            "KRW": 1431.26,
            "USD": 1.069,
            "GBP": 0.8367
          }
        }
    """.trimIndent()

    private val sampleHistoryJpyJson = """
        {
          "amount": 1.0,
          "base": "JPY",
          "start_date": "2026-09-23",
          "end_date": "2026-12-22",
          "rates": {
            "2026-12-22": {"KRW": 8.2808},
            "2026-09-23": {"KRW": 8.6459},
            "2026-11-01": {"KRW": 8.4500}
          }
        }
    """.trimIndent()

    @Test
    fun parseOpenErApiUsd_computesAccurateCrossRatesAndExtendedCurrencies() {
        val rates = ExchangeRateParser.parseOpenErApiUsd(
            jsonText = sampleOpenErJson,
            fetchedDate = "2026-12-23",
            fetchedAtMillis = 1_798_000_000_000L,
            zoneId = ZoneOffset.UTC,
        )

        assertTrue(rates.hasAllCurrencies())
        assertEquals("2026-12-23", rates.rateDate)
        assertEquals(1337.544435, rates.rateFor(Currency.USD)!!, 0.0001)
        assertEquals(827.47, CurrencyCalculator.krwPerDisplayUnit(Currency.JPY, rates)!!, 0.02)
        assertEquals(1431.49, CurrencyCalculator.krwPerDisplayUnit(Currency.EUR, rates)!!, 0.05)
        assertEquals(869.54, CurrencyCalculator.krwPerDisplayUnit(Currency.AUD, rates)!!, 0.05)
        assertEquals(1710.76, CurrencyCalculator.krwPerDisplayUnit(Currency.GBP, rates)!!, 0.1)
        assertEquals(199.26, CurrencyCalculator.krwPerDisplayUnit(Currency.CNY, rates)!!, 0.1)
        assertEquals(5.13, CurrencyCalculator.krwPerDisplayUnit(Currency.VND, rates)!!, 0.02)
    }

    @Test
    fun parseFrankfurterEur_computesAccurateCrossRates() {
        val rates = ExchangeRateParser.parseFrankfurterEur(
            jsonText = sampleFrankfurterJson,
            fetchedDate = "2026-12-23",
            fetchedAtMillis = 1_798_000_000_000L,
        )

        assertTrue(rates.hasAllCurrencies())
        assertEquals("2026-12-22", rates.rateDate)
        assertEquals(1431.26, rates.rateFor(Currency.EUR)!!, 0.001)
        assertEquals(1338.88, rates.rateFor(Currency.USD)!!, 0.05)
        assertEquals(828.08, CurrencyCalculator.krwPerDisplayUnit(Currency.JPY, rates)!!, 0.05)
        assertEquals(869.64, CurrencyCalculator.krwPerDisplayUnit(Currency.AUD, rates)!!, 0.05)
        assertEquals(1710.60, CurrencyCalculator.krwPerDisplayUnit(Currency.GBP, rates)!!, 0.1)
    }

    @Test
    fun parseHistoryJson_sortsChronologicallyScalesBaseUnitAndCaches() {
        val history = ExchangeRateParser.parseHistoryJson(
            jsonText = sampleHistoryJpyJson,
            currency = Currency.JPY,
            fetchedDate = "2026-12-23",
        )

        assertEquals(3, history.points.size)
        assertEquals("2026-09-23", history.points.first().date)
        assertEquals("2026-12-22", history.points.last().date)
        // JPY baseUnit is 100
        assertEquals(864.59, history.firstRate!!, 0.01)
        assertEquals(828.08, history.lastRate!!, 0.01)
        assertEquals(828.08, history.minRate!!, 0.01)
        assertEquals(864.59, history.maxRate!!, 0.01)
        assertEquals(-36.51, history.changeAmount!!, 0.02)
        assertTrue(history.changePercent!! < 0.0)

        val json = ExchangeRateParser.historyToCacheJson(history)
        val restored = ExchangeRateParser.historyFromCacheJson(json)
        assertNotNull(restored)
        assertEquals(history.currency, restored!!.currency)
        assertEquals(history.points.size, restored.points.size)
        assertEquals(history.firstRate!!, restored.firstRate!!, 0.001)
        assertEquals(history.lastRate!!, restored.lastRate!!, 0.001)
    }

    @Test
    fun foreignAndKrwConversions_roundTripAccurately() {
        val rates = ExchangeRateParser.parseOpenErApiUsd(
            jsonText = sampleOpenErJson,
            fetchedDate = "2026-12-23",
            fetchedAtMillis = 1_798_000_000_000L,
            zoneId = ZoneOffset.UTC,
        )

        listOf(Currency.USD, Currency.JPY, Currency.EUR, Currency.AUD, Currency.GBP, Currency.CNY).forEach { currency ->
            val original = if (currency == Currency.JPY) 10_000.0 else 250.0
            val krw = CurrencyCalculator.foreignToKrw(original, currency, rates)!!
            val back = CurrencyCalculator.krwToForeign(krw, currency, rates)!!
            assertEquals("Round-trip failed for ${currency.code}", original, back, 0.0001)
        }
    }

    @Test
    fun cacheSerialization_roundTripsIntact() {
        val original = ExchangeRateParser.parseOpenErApiUsd(
            jsonText = sampleOpenErJson,
            fetchedDate = "2026-12-23",
            fetchedAtMillis = 1_798_000_000_000L,
            zoneId = ZoneOffset.UTC,
        )
        val json = ExchangeRateParser.toCacheJson(original)
        val restored = ExchangeRateParser.fromCacheJson(json)

        assertNotNull(restored)
        assertEquals(original.rateDate, restored!!.rateDate)
        assertEquals(original.fetchedDate, restored.fetchedDate)
        assertEquals(original.sourceName, restored.sourceName)
        original.krwPerUnit.forEach { (currency, rate) ->
            assertEquals(rate, restored.rateFor(currency)!!, 0.000001)
        }
    }

    @Test
    fun shouldRefresh_triggersOnNewDateOrMissingCache() {
        val today = LocalDate.of(2026, 12, 23)
        val tomorrow = LocalDate.of(2026, 12, 24)
        val now = 1_798_000_000_000L

        assertTrue(ExchangeRateParser.shouldRefresh(null, today, now))

        val freshToday = ExchangeRateParser.parseOpenErApiUsd(
            jsonText = sampleOpenErJson,
            fetchedDate = "2026-12-23",
            fetchedAtMillis = now,
            zoneId = ZoneOffset.UTC,
        )
        assertFalse(ExchangeRateParser.shouldRefresh(freshToday, today, now + 10_000L))
        assertTrue(ExchangeRateParser.shouldRefresh(freshToday, tomorrow, now + 10_000L))

        val olderRateDateFetchedToday = freshToday.copy(rateDate = "2026-12-22")
        assertFalse(
            ExchangeRateParser.shouldRefresh(
                olderRateDateFetchedToday,
                today,
                now + 30L * 60L * 1000L,
            )
        )
        assertTrue(
            ExchangeRateParser.shouldRefresh(
                olderRateDateFetchedToday,
                today,
                now + 61L * 60L * 1000L,
            )
        )
    }

    @Test
    fun sanitizeAndFormatAmounts_handlesEdgeCases() {
        assertEquals("12345", CurrencyCalculator.sanitizeAmountInput("0012,345abc", allowDecimals = false))
        assertEquals("12.34", CurrencyCalculator.sanitizeAmountInput("12.345.6", allowDecimals = true))
        assertEquals("0.5", CurrencyCalculator.sanitizeAmountInput(".5", allowDecimals = true))
        assertEquals("1,234.5", CurrencyCalculator.formatInputWithCommas("1234.5"))
        assertEquals("133,754원", CurrencyCalculator.formatKrw(133754.44))
        assertEquals("1,337.54원", CurrencyCalculator.formatUnitRate(1337.544))
        assertEquals("¥12,085", CurrencyCalculator.formatForeign(12084.9, Currency.JPY))
        assertEquals("$74.76", CurrencyCalculator.formatForeign(74.764, Currency.USD))
        assertEquals("€69.86", CurrencyCalculator.formatForeign(69.856, Currency.EUR))
        assertEquals("A$115.00", CurrencyCalculator.formatForeign(115.0, Currency.AUD))
    }
}
