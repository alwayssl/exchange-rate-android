package com.example.exchangerate.data

enum class Currency(
    val code: String,
    val koreanName: String,
    val unitName: String,
    val symbol: String,
    val flag: String,
    val baseUnit: Int,
    val decimalDigits: Int,
    val quickAmounts: List<Int>,
) {
    USD(
        code = "USD",
        koreanName = "미국 달러",
        unitName = "달러",
        symbol = "$",
        flag = "🇺🇸",
        baseUnit = 1,
        decimalDigits = 2,
        quickAmounts = listOf(10, 50, 100, 1000),
    ),
    JPY(
        code = "JPY",
        koreanName = "일본 엔",
        unitName = "엔",
        symbol = "¥",
        flag = "🇯🇵",
        baseUnit = 100,
        decimalDigits = 0,
        quickAmounts = listOf(1000, 5000, 10000, 50000),
    ),
    EUR(
        code = "EUR",
        koreanName = "유로",
        unitName = "유로",
        symbol = "€",
        flag = "🇪🇺",
        baseUnit = 1,
        decimalDigits = 2,
        quickAmounts = listOf(10, 50, 100, 1000),
    ),
    AUD(
        code = "AUD",
        koreanName = "호주 달러",
        unitName = "호주달러",
        symbol = "A$",
        flag = "🇦🇺",
        baseUnit = 1,
        decimalDigits = 2,
        quickAmounts = listOf(10, 50, 100, 1000),
    );

    val baseUnitLabel: String
        get() = "$baseUnit$unitName"
}
