package com.example.exchangerate.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.exchangerate.data.Currency
import com.example.exchangerate.data.CurrencyCalculator
import com.example.exchangerate.data.ExchangeRates
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExchangeRateScreen(
    viewModel: ExchangeRateViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Automatically check for today's date exchange rate every time user returns to app
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshIfNeeded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val copyWithFeedback: (String, String) -> Unit = { text, label ->
        clipboardManager.setText(AnnotatedString(text))
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("$label 복사되었습니다")
        }
    }

    if (state.showAddCurrencySheet) {
        AddCurrencyBottomSheet(
            selectedCurrencies = state.selectedCurrencies,
            rates = state.rates,
            onToggleCurrency = { currency ->
                val wasSelected = currency in state.selectedCurrencies
                if (wasSelected && state.selectedCurrencies.size <= 1) {
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("최소 1개 이상의 통화는 남아있어야 합니다")
                    }
                } else {
                    viewModel.toggleCurrencyInList(currency)
                }
            },
            onResetDefaults = viewModel::resetCurrenciesToDefault,
            onDismiss = viewModel::dismissAddCurrencySheet,
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isLoading && state.rates != null,
            onRefresh = { viewModel.refreshRates(forceRefresh = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                HeaderSection(
                    state = state,
                    onRefreshClick = { viewModel.refreshRates(forceRefresh = true) },
                )

                RateStatusBanner(
                    state = state,
                    onRetryClick = { viewModel.refreshRates(forceRefresh = true) },
                )

                ModeSegmentedToggle(
                    selectedMode = state.mode,
                    countryCount = state.selectedCurrencies.size,
                    onModeSelected = viewModel::setMode,
                )

                if (state.rates == null && state.isLoading) {
                    InitialLoadingCard()
                } else if (state.rates == null && state.errorMessage != null) {
                    InitialErrorCard(
                        message = state.errorMessage ?: "환율 정보를 불러올 수 없습니다.",
                        onRetryClick = { viewModel.refreshRates(forceRefresh = true) },
                    )
                } else {
                    AnimatedContent(
                        targetState = state.mode,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(180)) togetherWith
                                fadeOut(animationSpec = tween(120))
                        },
                        label = "conversion_mode",
                    ) { mode ->
                        when (mode) {
                            ConversionMode.FOREIGN_TO_KRW -> {
                                ForeignToKrwSection(
                                    state = state,
                                    onSelectCurrency = viewModel::selectCurrency,
                                    onAddCurrencyClick = viewModel::openAddCurrencySheet,
                                    onInputChanged = viewModel::updateForeignInput,
                                    onClear = viewModel::clearCurrentInput,
                                    onQuickAmount = viewModel::setQuickForeignAmount,
                                    onSwapToKrw = viewModel::swapToKrwModeWithResult,
                                    onCopyResult = copyWithFeedback,
                                )
                            }

                            ConversionMode.KRW_TO_FOREIGN -> {
                                KrwToForeignSection(
                                    state = state,
                                    onInputChanged = viewModel::updateKrwInput,
                                    onClear = viewModel::clearCurrentInput,
                                    onQuickAmount = viewModel::setQuickKrwAmount,
                                    onCurrencyRowClick = viewModel::openForeignConversionFor,
                                    onAddCurrencyClick = viewModel::openAddCurrencySheet,
                                    onCopyResult = copyWithFeedback,
                                )
                            }
                        }
                    }

                    state.rates?.let { rates ->
                        TodayRatesTableCard(
                            currencies = state.selectedCurrencies,
                            rates = rates,
                            selectedCurrency = if (state.mode == ConversionMode.FOREIGN_TO_KRW) {
                                state.selectedCurrency
                            } else {
                                null
                            },
                            expandedCurrency = state.expandedHistoryCurrency,
                            historyByCurrency = state.historyByCurrency,
                            canRemoveCurrency = state.selectedCurrencies.size > 1,
                            onAddCurrencyClick = viewModel::openAddCurrencySheet,
                            onRowClick = viewModel::toggleExpandedHistory,
                            onRetryHistory = viewModel::retryHistory,
                            onOpenCalculator = { currency ->
                                viewModel.setMode(ConversionMode.FOREIGN_TO_KRW)
                                viewModel.selectCurrency(currency)
                            },
                            onRemoveCurrency = { currency ->
                                viewModel.toggleCurrencyInList(currency)
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar("${currency.koreanName}이(가) 목록에서 제거되었습니다")
                                }
                            },
                        )
                    }
                }

                DisclaimerFooter(rates = state.rates)
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun HeaderSection(
    state: ExchangeRateUiState,
    onRefreshClick: () -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "refresh_spin")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spin_angle",
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "오늘의 환율",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "v0.2",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${state.formattedTodayKorean} · 실시간 기준 환율 계산기",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            IconButton(
                onClick = onRefreshClick,
                enabled = !state.isLoading,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "오늘 환율 새로고침",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = if (state.isLoading) Modifier.rotate(rotation) else Modifier,
                )
            }
        }
    }
}

@Composable
private fun RateStatusBanner(
    state: ExchangeRateUiState,
    onRetryClick: () -> Unit,
) {
    val rates = state.rates
    val error = state.errorMessage

    val containerColor: Color
    val contentColor: Color
    val icon = when {
        error != null -> Icons.Rounded.ErrorOutline
        state.isRatesForToday -> Icons.Rounded.CheckCircle
        else -> Icons.Rounded.Schedule
    }

    val message: String = when {
        error != null -> error
        state.isLoading && rates == null -> "오늘(${state.formattedTodayKorean}) 환율을 불러오는 중입니다..."
        rates != null && state.isRatesForToday ->
            "${rates.formattedRateDateKorean()} 오늘 환율 적용됨"
        rates != null && state.isFetchedToday ->
            "${rates.formattedRateDateKorean()} 최신 고시 환율 적용됨"
        rates != null ->
            "${rates.formattedRateDateKorean()} 기준 환율 (새로고침 필요)"
        else -> "환율 정보를 확인하는 중입니다..."
    }

    when {
        error != null -> {
            containerColor = MaterialTheme.colorScheme.errorContainer
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        }
        rates != null && (state.isRatesForToday || state.isFetchedToday) -> {
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        }
        else -> {
            containerColor = MaterialTheme.colorScheme.surfaceVariant
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                modifier = Modifier.weight(1f),
            )
            if (error != null) {
                Text(
                    text = "재시도",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = contentColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onRetryClick)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            } else if (rates != null && rates.sourceUpdatedLabel.isNotBlank()) {
                Text(
                    text = rates.sourceUpdatedLabel.takeLast(5).takeIf { it.contains(":") } ?: "",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = contentColor.copy(alpha = 0.75f),
                )
            }
        }
    }
}

@Composable
private fun ModeSegmentedToggle(
    selectedMode: ConversionMode,
    countryCount: Int,
    onModeSelected: (ConversionMode) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ToggleSegment(
                label = "외화 → 한화",
                selected = selectedMode == ConversionMode.FOREIGN_TO_KRW,
                onClick = { onModeSelected(ConversionMode.FOREIGN_TO_KRW) },
                modifier = Modifier.weight(1f),
            )
            ToggleSegment(
                label = "한화 → 외화 (${countryCount}개국)",
                selected = selectedMode == ConversionMode.KRW_TO_FOREIGN,
                onClick = { onModeSelected(ConversionMode.KRW_TO_FOREIGN) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ToggleSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun ForeignToKrwSection(
    state: ExchangeRateUiState,
    onSelectCurrency: (Currency) -> Unit,
    onAddCurrencyClick: () -> Unit,
    onInputChanged: (String) -> Unit,
    onClear: () -> Unit,
    onQuickAmount: (Int) -> Unit,
    onSwapToKrw: () -> Unit,
    onCopyResult: (String, String) -> Unit,
) {
    val selected = state.selectedCurrency
    val rates = state.rates ?: return
    val convertedKrw = state.convertedKrw ?: 0.0
    val unitRate = CurrencyCalculator.krwPerDisplayUnit(selected, rates) ?: 0.0

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Horizontally scrollable currency cards + trailing "+ 추가" button
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.selectedCurrencies, key = { it.code }) { currency ->
                CurrencySelectorCard(
                    currency = currency,
                    selected = currency == selected,
                    onClick = { onSelectCurrency(currency) },
                    modifier = Modifier.width(78.dp),
                )
            }
            item(key = "add_currency") {
                AddCurrencyCard(
                    onClick = onAddCurrencyClick,
                    modifier = Modifier.width(74.dp),
                )
            }
        }

        // Input card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(text = selected.flag, fontSize = 22.sp)
                        Column {
                            Text(
                                text = selected.koreanName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = selected.code,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Text(
                        text = if (unitRate > 0.0) {
                            "${selected.baseUnitLabel} = ${CurrencyCalculator.formatUnitRate(unitRate)}"
                        } else {
                            "환율 정보 없음"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                FormattedAmountField(
                    rawSanitized = state.foreignInput,
                    prefix = selected.symbol.trimEnd(),
                    suffix = selected.unitName,
                    allowDecimal = selected.decimalDigits > 0,
                    onValueChange = onInputChanged,
                    onClear = onClear,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    selected.quickAmounts.forEach { preset ->
                        QuickPresetChip(
                            label = if (selected.decimalDigits == 0) {
                                "${CurrencyCalculator.formatKrwPlainNumber(preset.toDouble())}${selected.unitName}"
                            } else {
                                "${selected.symbol}${CurrencyCalculator.formatKrwPlainNumber(preset.toDouble())}"
                            },
                            onClick = { onQuickAmount(preset) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Swap pill button centered between input & result
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onSwapToKrw),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapVert,
                        contentDescription = "한화 기준으로 바꾸기",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "한화로 바꾸기",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Prominent Result Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(text = "🇰🇷", fontSize = 20.sp)
                        Text(
                            text = "대한민국 원 (KRW)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onCopyResult(
                                    CurrencyCalculator.formatKrw(convertedKrw),
                                    "${CurrencyCalculator.formatKrw(convertedKrw)}이(가)",
                                )
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "결과 복사",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "복사",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }

                Text(
                    text = CurrencyCalculator.formatKrw(convertedKrw),
                    style = TextStyle(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-0.8).sp,
                    ),
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.fillMaxWidth(),
                )

                val inputDisplay = if (state.foreignAmount > 0.0) {
                    CurrencyCalculator.formatForeign(state.foreignAmount, selected)
                } else {
                    CurrencyCalculator.formatForeign(0.0, selected)
                }
                Text(
                    text = "$inputDisplay 기준 · ${rates.formattedRateDateKorean()} 환율 적용",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                )
            }
        }
    }
}

@Composable
private fun KrwToForeignSection(
    state: ExchangeRateUiState,
    onInputChanged: (String) -> Unit,
    onClear: () -> Unit,
    onQuickAmount: (Long) -> Unit,
    onCurrencyRowClick: (Currency) -> Unit,
    onAddCurrencyClick: () -> Unit,
    onCopyResult: (String, String) -> Unit,
) {
    val rates = state.rates ?: return
    val convertedMap = state.convertedAllForeign
    val currencies = state.selectedCurrencies

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // KRW Input Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(text = "🇰🇷", fontSize = 22.sp)
                    Column {
                        Text(
                            text = "한화 입력 (대한민국 원)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "금액을 넣으면 ${currencies.size}개국 통화로 한 번에 계산됩니다",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                FormattedAmountField(
                    rawSanitized = state.krwInput,
                    prefix = "₩",
                    suffix = "원",
                    allowDecimal = false,
                    onValueChange = onInputChanged,
                    onClear = onClear,
                )

                val krwPresets = listOf(
                    10_000L to "1만",
                    50_000L to "5만",
                    100_000L to "10만",
                    1_000_000L to "100만",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    krwPresets.forEach { (amount, label) ->
                        QuickPresetChip(
                            label = label,
                            onClick = { onQuickAmount(amount) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // All selected currencies results card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "계산 결과",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "항목 터치 시 반대 계산",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AddCountryPillButton(onClick = onAddCurrencyClick)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                currencies.forEachIndexed { index, currency ->
                    val amount = convertedMap[currency] ?: 0.0
                    val unitRate = CurrencyCalculator.krwPerDisplayUnit(currency, rates) ?: 0.0
                    val formattedForeign = CurrencyCalculator.formatForeign(amount, currency)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCurrencyRowClick(currency) }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            ) {
                                Text(text = currency.flag, fontSize = 22.sp)
                            }
                            Column {
                                Text(
                                    text = currency.koreanName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (unitRate > 0.0) {
                                        "${currency.baseUnitLabel} = ${CurrencyCalculator.formatUnitRate(unitRate)}"
                                    } else {
                                        "환율 정보 없음"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formattedForeign,
                                    style = TextStyle(
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = currency.code,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    onCopyResult(formattedForeign, "${currency.koreanName} $formattedForeign 이(가)")
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "${currency.koreanName} 복사",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    if (index < currencies.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencySelectorCard(
    currency: Currency,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = currency.flag, fontSize = 20.sp)
            Text(
                text = currency.code,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                ),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            Text(
                text = currency.unitName,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AddCurrencyCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(27.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "국가 추가",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = "추가",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                ),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "국가",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AddCountryPillButton(
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "국가 추가",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun FormattedAmountField(
    rawSanitized: String,
    prefix: String,
    suffix: String,
    allowDecimal: Boolean,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    val display = CurrencyCalculator.formatInputWithCommas(rawSanitized)
    val fieldValue = TextFieldValue(
        text = display,
        selection = TextRange(display.length),
    )

    OutlinedTextField(
        value = fieldValue,
        onValueChange = { updated ->
            onValueChange(updated.text)
        },
        singleLine = true,
        textStyle = TextStyle(
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
            textAlign = TextAlign.End,
            color = MaterialTheme.colorScheme.onSurface,
        ),
        prefix = {
            Text(
                text = prefix,
                style = TextStyle(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.primary,
            )
        },
        suffix = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = suffix,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (rawSanitized.isNotEmpty()) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "지우기",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        },
        placeholder = {
            Text(
                text = "0",
                style = TextStyle(
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number,
        ),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
            unfocusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.4f),
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun QuickPresetChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontSize = 11.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TodayRatesTableCard(
    currencies: List<Currency>,
    rates: ExchangeRates,
    selectedCurrency: Currency?,
    expandedCurrency: Currency?,
    historyByCurrency: Map<Currency, HistoryUiState>,
    canRemoveCurrency: Boolean,
    onAddCurrencyClick: () -> Unit,
    onRowClick: (Currency) -> Unit,
    onRetryHistory: (Currency) -> Unit,
    onOpenCalculator: (Currency) -> Unit,
    onRemoveCurrency: (Currency) -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "오늘의 기준 환율",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${rates.formattedRateDateKorean()} · 국가를 눌러 3개월 그래프 보기",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontSize = 11.5.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AddCountryPillButton(onClick = onAddCurrencyClick)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            currencies.forEachIndexed { index, currency ->
                val isSelected = currency == selectedCurrency
                val isExpanded = currency == expandedCurrency
                val unitRate = CurrencyCalculator.krwPerDisplayUnit(currency, rates) ?: 0.0
                val chevronRotation by animateFloatAsState(
                    targetValue = if (isExpanded) 180f else 0f,
                    animationSpec = tween(durationMillis = 200),
                    label = "chevron_${currency.code}",
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                when {
                                    isExpanded -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.16f)
                                    else -> Color.Transparent
                                }
                            )
                            .clickable { onRowClick(currency) }
                            .padding(horizontal = 18.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(text = currency.flag, fontSize = 19.sp)
                            Column {
                                Text(
                                    text = currency.koreanName,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected || isExpanded) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${currency.code} · ${currency.baseUnitLabel}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (unitRate > 0.0) {
                                    CurrencyCalculator.formatUnitRate(unitRate)
                                } else {
                                    "-"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (isSelected || isExpanded) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (isExpanded) "그래프 접기" else "3개월 그래프 펼치기",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(chevronRotation),
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = expandVertically(animationSpec = tween(220)) + fadeIn(tween(180)),
                        exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(tween(120)),
                    ) {
                        ExpandedHistoryPanel(
                            currency = currency,
                            historyState = historyByCurrency[currency] ?: HistoryUiState(isLoading = true),
                            canRemove = canRemoveCurrency,
                            onRetry = { onRetryHistory(currency) },
                            onCalculateClick = { onOpenCalculator(currency) },
                            onRemoveClick = { onRemoveCurrency(currency) },
                        )
                    }
                }

                if (index < currencies.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCurrencyBottomSheet(
    selectedCurrencies: List<Currency>,
    rates: ExchangeRates?,
    onToggleCurrency: (Currency) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            Currency.entries
        } else {
            Currency.entries.filter { c ->
                c.koreanName.contains(q, ignoreCase = true) ||
                    c.code.contains(q, ignoreCase = true) ||
                    c.unitName.contains(q, ignoreCase = true)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "국가 · 통화 추가",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "현재 ${selectedCurrencies.size}개 선택됨 (최대 ${Currency.entries.size}개)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                TextButton(onClick = onResetDefaults) {
                    Text(text = "기본 4개국")
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = { Text(text = "국가명, 통화 코드 검색 (예: 영국, CNY, 태국)") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "검색어 지우기",
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
            ) {
                items(filtered, key = { it.code }) { currency ->
                    val isSelected = currency in selectedCurrencies
                    val unitRate = rates?.let { CurrencyCalculator.krwPerDisplayUnit(currency, it) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleCurrency(currency) }
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(text = currency.flag, fontSize = 24.sp)
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = currency.koreanName,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (!currency.supportsHistory) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                        ) {
                                            Text(
                                                text = "그래프 미지원",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontSize = 9.5.sp,
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }
                                val rateText = if (unitRate != null && unitRate > 0.0) {
                                    "${currency.code} · ${currency.baseUnitLabel} = ${CurrencyCalculator.formatUnitRate(unitRate)}"
                                } else {
                                    "${currency.code} · ${currency.baseUnitLabel}"
                                }
                                Text(
                                    text = rateText,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = if (isSelected) "선택됨" else "추가",
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(text = "완료")
            }
        }
    }
}

@Composable
private fun InitialLoadingCard() {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(
                text = "오늘 날짜 기준 환율을 가져오는 중...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InitialErrorCard(
    message: String,
    onRetryClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onRetryClick,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Text(text = "다시 시도")
            }
        }
    }
}

@Composable
private fun DisclaimerFooter(rates: ExchangeRates?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (rates != null) {
            Text(
                text = "데이터 출처: ${rates.sourceName} · 아래로 당겨 새로고침",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
            )
        }
        Text(
            text = "매매기준 참고 환율이며 실제 은행·카드사 환율과 차이가 있을 수 있습니다.",
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            textAlign = TextAlign.Center,
        )
    }
}
