package com.example.exchangerate.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.exchangerate.data.Currency
import com.example.exchangerate.data.CurrencyCalculator
import com.example.exchangerate.data.ExchangeRateParser
import com.example.exchangerate.data.ExchangeRateRepository
import com.example.exchangerate.data.ExchangeRates
import com.example.exchangerate.data.FetchResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ConversionMode {
    FOREIGN_TO_KRW,
    KRW_TO_FOREIGN,
}

data class ExchangeRateUiState(
    val mode: ConversionMode = ConversionMode.FOREIGN_TO_KRW,
    val selectedCurrency: Currency = Currency.USD,
    val foreignInput: String = "100",
    val krwInput: String = "100000",
    val rates: ExchangeRates? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val todayDateIso: String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE),
) {
    val isRatesForToday: Boolean
        get() = rates?.let {
            it.fetchedDate == todayDateIso && it.rateDate == todayDateIso
        } ?: false

    val isFetchedToday: Boolean
        get() = rates?.fetchedDate == todayDateIso

    val formattedTodayKorean: String
        get() = ExchangeRates.formatDateKorean(todayDateIso)

    val foreignAmount: Double
        get() = CurrencyCalculator.parseAmount(foreignInput)

    val krwAmount: Double
        get() = CurrencyCalculator.parseAmount(krwInput)

    val convertedKrw: Double?
        get() = rates?.let {
            CurrencyCalculator.foreignToKrw(foreignAmount, selectedCurrency, it)
        }

    val convertedAllForeign: Map<Currency, Double>
        get() {
            val currentRates = rates ?: return emptyMap()
            return Currency.entries.mapNotNull { currency ->
                CurrencyCalculator.krwToForeign(krwAmount, currency, currentRates)
                    ?.let { currency to it }
            }.toMap()
        }
}

class ExchangeRateViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ExchangeRateRepository(application)

    private val _uiState = MutableStateFlow(
        ExchangeRateUiState(
            rates = repository.getCachedRates(),
        )
    )
    val uiState: StateFlow<ExchangeRateUiState> = _uiState.asStateFlow()

    init {
        refreshRates(forceRefresh = false)
    }

    /**
     * Called when app returns to foreground so date rollovers always trigger fresh rates.
     */
    fun refreshIfNeeded() {
        val today = LocalDate.now()
        val todayIso = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val cached = _uiState.value.rates
        _uiState.update { it.copy(todayDateIso = todayIso) }

        if (ExchangeRateParser.shouldRefresh(cached, today, System.currentTimeMillis())) {
            refreshRates(forceRefresh = false)
        }
    }

    fun refreshRates(forceRefresh: Boolean = true) {
        if (_uiState.value.isLoading) return

        val todayIso = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        _uiState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
                todayDateIso = todayIso,
            )
        }

        viewModelScope.launch {
            when (val result = repository.loadRates(forceRefresh = forceRefresh)) {
                is FetchResult.Success -> {
                    _uiState.update {
                        it.copy(
                            rates = result.rates,
                            isLoading = false,
                            errorMessage = null,
                            todayDateIso = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE),
                        )
                    }
                }
                is FetchResult.Error -> {
                    _uiState.update {
                        it.copy(
                            rates = result.fallbackRates ?: it.rates,
                            isLoading = false,
                            errorMessage = result.message,
                            todayDateIso = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE),
                        )
                    }
                }
            }
        }
    }

    fun setMode(mode: ConversionMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    fun selectCurrency(currency: Currency) {
        _uiState.update { state ->
            val defaultForeign = when (currency) {
                Currency.JPY -> "10000"
                else -> "100"
            }
            val updatedInput = if (state.foreignInput.isEmpty()) {
                defaultForeign
            } else {
                state.foreignInput
            }
            state.copy(
                selectedCurrency = currency,
                foreignInput = updatedInput,
            )
        }
    }

    fun updateForeignInput(raw: String) {
        val allowDecimals = _uiState.value.selectedCurrency != Currency.JPY
        val sanitized = CurrencyCalculator.sanitizeAmountInput(raw, allowDecimals = allowDecimals)
        _uiState.update { it.copy(foreignInput = sanitized) }
    }

    fun updateKrwInput(raw: String) {
        val sanitized = CurrencyCalculator.sanitizeAmountInput(raw, allowDecimals = false)
        _uiState.update { it.copy(krwInput = sanitized) }
    }

    fun clearCurrentInput() {
        _uiState.update { state ->
            if (state.mode == ConversionMode.FOREIGN_TO_KRW) {
                state.copy(foreignInput = "")
            } else {
                state.copy(krwInput = "")
            }
        }
    }

    fun setQuickForeignAmount(amount: Int) {
        _uiState.update { it.copy(foreignInput = amount.toString()) }
    }

    fun setQuickKrwAmount(amount: Long) {
        _uiState.update { it.copy(krwInput = amount.toString()) }
    }

    /**
     * Switches from FOREIGN_TO_KRW to KRW_TO_FOREIGN carrying over the converted KRW value.
     */
    fun swapToKrwModeWithResult() {
        val state = _uiState.value
        val converted = state.convertedKrw
        val newKrw = if (converted != null && converted >= 1.0) {
            String.format(Locale.US, "%.0f", converted)
        } else {
            state.krwInput
        }
        _uiState.update {
            it.copy(
                mode = ConversionMode.KRW_TO_FOREIGN,
                krwInput = CurrencyCalculator.sanitizeAmountInput(newKrw, allowDecimals = false),
            )
        }
    }

    /**
     * Jumps from KRW_TO_FOREIGN into FOREIGN_TO_KRW for the tapped currency row.
     */
    fun openForeignConversionFor(currency: Currency) {
        val state = _uiState.value
        val converted = state.convertedAllForeign[currency]
        val newForeign = if (converted != null && converted > 0.0) {
            if (currency.decimalDigits == 0) {
                String.format(Locale.US, "%.0f", converted)
            } else {
                String.format(Locale.US, "%.2f", converted)
            }
        } else {
            if (currency == Currency.JPY) "10000" else "100"
        }
        _uiState.update {
            it.copy(
                mode = ConversionMode.FOREIGN_TO_KRW,
                selectedCurrency = currency,
                foreignInput = CurrencyCalculator.sanitizeAmountInput(
                    newForeign,
                    allowDecimals = currency != Currency.JPY,
                ),
            )
        }
    }
}
