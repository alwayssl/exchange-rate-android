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
import com.example.exchangerate.data.HistoryFetchResult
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
    val selectedCurrencies: List<Currency> = Currency.defaults,
    val selectedCurrency: Currency = Currency.USD,
    val foreignInput: String = "100",
    val krwInput: String = "100000",
    val rates: ExchangeRates? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val todayDateIso: String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE),
    val expandedHistoryCurrency: Currency? = null,
    val historyByCurrency: Map<Currency, HistoryUiState> = emptyMap(),
    val showAddCurrencySheet: Boolean = false,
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
            return selectedCurrencies.mapNotNull { currency ->
                CurrencyCalculator.krwToForeign(krwAmount, currency, currentRates)
                    ?.let { currency to it }
            }.toMap()
        }
}

class ExchangeRateViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ExchangeRateRepository(application)

    private val initialSelected = repository.getSelectedCurrencies()

    private val _uiState = MutableStateFlow(
        ExchangeRateUiState(
            selectedCurrencies = initialSelected,
            selectedCurrency = initialSelected.firstOrNull() ?: Currency.USD,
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

            if (forceRefresh) {
                _uiState.value.expandedHistoryCurrency?.let { expanded ->
                    loadHistory(expanded, forceRefresh = true)
                }
            }
        }
    }

    fun setMode(mode: ConversionMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    fun selectCurrency(currency: Currency) {
        _uiState.update { state ->
            val defaultForeign = if (currency.baseUnit >= 100) "10000" else "100"
            val updatedInput = state.foreignInput.ifEmpty { defaultForeign }
            state.copy(
                selectedCurrency = currency,
                foreignInput = updatedInput,
            )
        }
    }

    fun openAddCurrencySheet() {
        _uiState.update { it.copy(showAddCurrencySheet = true) }
    }

    fun dismissAddCurrencySheet() {
        _uiState.update { it.copy(showAddCurrencySheet = false) }
    }

    fun toggleCurrencyInList(currency: Currency) {
        _uiState.update { state ->
            val current = state.selectedCurrencies
            val updated = if (currency in current) {
                if (current.size <= 1) return@update state
                current.filterNot { it == currency }
            } else {
                current + currency
            }
            repository.saveSelectedCurrencies(updated)

            val newSelected = if (state.selectedCurrency in updated) {
                state.selectedCurrency
            } else {
                updated.first()
            }
            val newExpanded = if (state.expandedHistoryCurrency in updated) {
                state.expandedHistoryCurrency
            } else {
                null
            }
            state.copy(
                selectedCurrencies = updated,
                selectedCurrency = newSelected,
                expandedHistoryCurrency = newExpanded,
            )
        }
    }

    fun resetCurrenciesToDefault() {
        val defaults = Currency.defaults
        repository.saveSelectedCurrencies(defaults)
        _uiState.update { state ->
            state.copy(
                selectedCurrencies = defaults,
                selectedCurrency = if (state.selectedCurrency in defaults) {
                    state.selectedCurrency
                } else {
                    defaults.first()
                },
                expandedHistoryCurrency = if (state.expandedHistoryCurrency in defaults) {
                    state.expandedHistoryCurrency
                } else {
                    null
                },
            )
        }
    }

    fun toggleExpandedHistory(currency: Currency) {
        val currentExpanded = _uiState.value.expandedHistoryCurrency
        if (currentExpanded == currency) {
            _uiState.update { it.copy(expandedHistoryCurrency = null) }
            return
        }

        _uiState.update { it.copy(expandedHistoryCurrency = currency) }
        val existing = _uiState.value.historyByCurrency[currency]
        val today = LocalDate.now()
        if (existing?.history == null || !existing.history.isFetchedOn(today)) {
            loadHistory(currency, forceRefresh = false)
        }
    }

    fun retryHistory(currency: Currency) {
        loadHistory(currency, forceRefresh = true)
    }

    private fun loadHistory(currency: Currency, forceRefresh: Boolean) {
        _uiState.update { state ->
            val previous = state.historyByCurrency[currency]
            state.copy(
                historyByCurrency = state.historyByCurrency + (
                    currency to HistoryUiState(
                        isLoading = true,
                        history = previous?.history,
                        errorMessage = null,
                        isUnsupported = false,
                    )
                )
            )
        }

        viewModelScope.launch {
            val newState = when (
                val result = repository.loadThreeMonthHistory(currency, forceRefresh = forceRefresh)
            ) {
                is HistoryFetchResult.Success -> HistoryUiState(
                    isLoading = false,
                    history = result.history,
                    errorMessage = null,
                    isUnsupported = false,
                )
                is HistoryFetchResult.Unsupported -> HistoryUiState(
                    isLoading = false,
                    history = null,
                    errorMessage = result.message,
                    isUnsupported = true,
                )
                is HistoryFetchResult.Error -> HistoryUiState(
                    isLoading = false,
                    history = result.fallback,
                    errorMessage = result.message,
                    isUnsupported = false,
                )
            }

            _uiState.update { state ->
                state.copy(
                    historyByCurrency = state.historyByCurrency + (currency to newState)
                )
            }
        }
    }

    fun updateForeignInput(raw: String) {
        val allowDecimals = _uiState.value.selectedCurrency.decimalDigits > 0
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
            if (currency.baseUnit >= 100) "10000" else "100"
        }
        _uiState.update {
            it.copy(
                mode = ConversionMode.FOREIGN_TO_KRW,
                selectedCurrency = currency,
                foreignInput = CurrencyCalculator.sanitizeAmountInput(
                    newForeign,
                    allowDecimals = currency.decimalDigits > 0,
                ),
            )
        }
    }
}
