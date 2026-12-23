package com.example.exchangerate.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object CurrencyCalculator {

    private val symbols = DecimalFormatSymbols(Locale.KOREA)
    private val integerFormat = DecimalFormat("#,##0", symbols)
    private val oneDecimalFormat = DecimalFormat("#,##0.0", symbols)
    private val twoDecimalFormat = DecimalFormat("#,##0.00", symbols)

    private const val MAX_INTEGER_DIGITS = 12
    private const val MAX_DECIMAL_DIGITS = 2

    fun foreignToKrw(amount: Double, currency: Currency, rates: ExchangeRates): Double? {
        val krwPerUnit = rates.rateFor(currency) ?: return null
        if (!amount.isFinite() || amount < 0.0) return null
        return amount * krwPerUnit
    }

    fun krwToForeign(krwAmount: Double, currency: Currency, rates: ExchangeRates): Double? {
        val krwPerUnit = rates.rateFor(currency) ?: return null
        if (!krwAmount.isFinite() || krwAmount < 0.0 || krwPerUnit <= 0.0) return null
        return krwAmount / krwPerUnit
    }

    /**
     * Returns KRW value for the currency's display base unit (e.g. 100 JPY or 1 USD/EUR/AUD).
     */
    fun krwPerDisplayUnit(currency: Currency, rates: ExchangeRates): Double? {
        val krwPerUnit = rates.rateFor(currency) ?: return null
        return krwPerUnit * currency.baseUnit
    }

    fun sanitizeAmountInput(raw: String, allowDecimals: Boolean): String {
        val cleaned = raw.replace(",", "").filter { it.isDigit() || (allowDecimals && it == '.') }
        if (cleaned.isEmpty()) return ""

        val dotIndex = cleaned.indexOf('.')
        val (intPartRaw, fracPartRaw) = if (dotIndex >= 0) {
            cleaned.substring(0, dotIndex) to
                cleaned.substring(dotIndex + 1).replace(".", "").take(MAX_DECIMAL_DIGITS)
        } else {
            cleaned to null
        }

        val intPartNormalized = intPartRaw.trimStart('0').ifEmpty {
            if (intPartRaw.isNotEmpty() || fracPartRaw != null) "0" else ""
        }.take(MAX_INTEGER_DIGITS)

        return if (fracPartRaw != null) {
            "$intPartNormalized.$fracPartRaw"
        } else {
            intPartNormalized
        }
    }

    fun parseAmount(input: String): Double {
        val cleaned = input.replace(",", "").trim()
        if (cleaned.isEmpty() || cleaned == ".") return 0.0
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    }

    fun formatInputWithCommas(sanitized: String): String {
        if (sanitized.isEmpty()) return ""
        val dotIndex = sanitized.indexOf('.')
        return if (dotIndex >= 0) {
            val intPart = sanitized.substring(0, dotIndex)
            val fracPart = sanitized.substring(dotIndex + 1)
            val formattedInt = intPart.toLongOrNull()?.let { integerFormat.format(it) } ?: intPart
            "$formattedInt.$fracPart"
        } else {
            sanitized.toLongOrNull()?.let { integerFormat.format(it) } ?: sanitized
        }
    }

    fun formatKrw(value: Double): String {
        val rounded = BigDecimal.valueOf(value).setScale(0, RoundingMode.HALF_UP)
        return "${integerFormat.format(rounded)}원"
    }

    fun formatKrwPlainNumber(value: Double): String {
        val rounded = BigDecimal.valueOf(value).setScale(0, RoundingMode.HALF_UP)
        return integerFormat.format(rounded)
    }

    fun formatUnitRate(value: Double): String {
        val rounded = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP)
        return "${twoDecimalFormat.format(rounded)}원"
    }

    fun formatForeign(value: Double, currency: Currency): String {
        val numberText = formatForeignNumber(value, currency)
        return "${currency.symbol}$numberText"
    }

    fun formatForeignNumber(value: Double, currency: Currency): String {
        return when (currency.decimalDigits) {
            0 -> {
                if (value > 0.0 && value < 1.0) {
                    oneDecimalFormat.format(BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP))
                } else {
                    integerFormat.format(BigDecimal.valueOf(value).setScale(0, RoundingMode.HALF_UP))
                }
            }
            else -> {
                val rounded = BigDecimal.valueOf(value).setScale(currency.decimalDigits, RoundingMode.HALF_UP)
                twoDecimalFormat.format(rounded)
            }
        }
    }
}
