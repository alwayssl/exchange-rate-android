package com.example.exchangerate.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.exchangerate.data.Currency
import com.example.exchangerate.data.CurrencyCalculator
import com.example.exchangerate.data.HistoricalRatePoint
import com.example.exchangerate.data.RateHistory
import java.util.Locale
import kotlin.math.roundToInt

data class HistoryUiState(
    val isLoading: Boolean = false,
    val history: RateHistory? = null,
    val errorMessage: String? = null,
    val isUnsupported: Boolean = false,
)

private val UpRedLight = Color(0xFFC62828)
private val DownBlueLight = Color(0xFF1565C0)

@Composable
fun ExpandedHistoryPanel(
    currency: Currency,
    historyState: HistoryUiState,
    canRemove: Boolean,
    onRetry: () -> Unit,
    onCalculateClick: () -> Unit,
    onRemoveClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.65f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when {
            historyState.isLoading && historyState.history == null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = "최근 3개월 환율 변동을 불러오는 중...",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            historyState.isUnsupported -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = historyState.errorMessage
                            ?: "이 통화는 최근 3개월 그래프 데이터가 제공되지 않습니다.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            historyState.history != null -> {
                val history = historyState.history
                if (historyState.errorMessage != null) {
                    Text(
                        text = historyState.errorMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                ThreeMonthChartContent(history = history)
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = historyState.errorMessage ?: "3개월 환율 데이터를 불러오지 못했습니다.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = onRetry) {
                        Text(text = "다시 시도")
                    }
                }
            }
        }

        // Quick actions row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onCalculateClick,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Calculate,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "${currency.unitName} 계산기로 열기",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                )
            }

            if (canRemove) {
                TextButton(
                    onClick = onRemoveClick,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = "목록에서 제거",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThreeMonthChartContent(history: RateHistory) {
    val points = history.points
    if (points.size < 2) {
        Text(
            text = "표시할 변동 데이터가 충분하지 않습니다.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    var selectedIndex by remember(history) { mutableStateOf<Int?>(null) }
    val change = history.changeAmount ?: 0.0
    val changePct = history.changePercent ?: 0.0
    val isUp = change >= 0.0
    val trendColor = when {
        kotlin.math.abs(changePct) < 0.005 -> MaterialTheme.colorScheme.primary
        isUp -> UpRedLight
        else -> DownBlueLight
    }

    val minVal = history.minRate ?: points.minOf { it.rate }
    val maxVal = history.maxRate ?: points.maxOf { it.rate }
    val avgVal = history.avgRate ?: points.map { it.rate }.average()

    val activePoint: HistoricalRatePoint? = selectedIndex?.let { points.getOrNull(it) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Header row with title + 3-month change pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "최근 3개월 추이 (${history.currency.baseUnitLabel} 기준)",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${shortDateLabel(history.startDate)} ~ ${shortDateLabel(history.endDate)}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontSize = 11.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = trendColor.copy(alpha = 0.12f),
            ) {
                val sign = if (change > 0) "+" else ""
                Text(
                    text = "$sign${String.format(Locale.KOREA, "%.2f", change)}원 ($sign${String.format(Locale.KOREA, "%.2f", changePct)}%)",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        fontSize = 11.5.sp,
                    ),
                    color = trendColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // Interactive hover/selection info pill
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (activePoint != null) {
                    Text(
                        text = shortDateLabel(activePoint.date, includeYear = true),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = CurrencyCalculator.formatUnitRate(activePoint.rate),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            fontSize = 13.sp,
                        ),
                        color = trendColor,
                    )
                } else {
                    Text(
                        text = "그래프를 터치하거나 드래그하면 날짜별 환율을 볼 수 있어요",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Min / Avg / Max summary chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatChip(label = "최저", value = CurrencyCalculator.formatUnitRate(minVal), modifier = Modifier.weight(1f))
            StatChip(label = "평균", value = CurrencyCalculator.formatUnitRate(avgVal), modifier = Modifier.weight(1f))
            StatChip(label = "최고", value = CurrencyCalculator.formatUnitRate(maxVal), modifier = Modifier.weight(1f))
        }

        // Canvas Line Chart
        val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        val dotBgColor = MaterialTheme.colorScheme.surface

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .background(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                )
                .padding(horizontal = 12.dp, vertical = 14.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            selectedIndex = offsetToIndex(offset.x, size.width.toFloat(), points.size)
                        }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { changeEvent, _ ->
                                changeEvent.consume()
                                selectedIndex = offsetToIndex(
                                    changeEvent.position.x,
                                    size.width.toFloat(),
                                    points.size,
                                )
                            },
                            onDragEnd = { },
                        )
                    },
            ) {
                val w = size.width
                val h = size.height
                val topPad = 8f
                val bottomPad = 8f
                val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)
                val range = (maxVal - minVal).takeIf { it > 0.0001 } ?: 1.0

                fun xAt(i: Int): Float = (i.toFloat() / (points.size - 1).coerceAtLeast(1)) * w
                fun yAt(v: Double): Float = topPad + ((maxVal - v) / range).toFloat() * usableH

                // Dashed horizontal grid lines (top, mid, bottom)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                listOf(topPad, topPad + usableH / 2f, topPad + usableH).forEach { y ->
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.2f,
                        pathEffect = dashEffect,
                    )
                }

                // Line & filled area paths
                val linePath = Path()
                val fillPath = Path()
                points.forEachIndexed { idx, pt ->
                    val x = xAt(idx)
                    val y = yAt(pt.rate)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(xAt(points.lastIndex), h)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            trendColor.copy(alpha = 0.24f),
                            trendColor.copy(alpha = 0.01f),
                        ),
                        startY = 0f,
                        endY = h,
                    ),
                )

                drawPath(
                    path = linePath,
                    color = trendColor,
                    style = Stroke(
                        width = 4.5f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // Selected crosshair or latest point dot
                val focusIdx = selectedIndex ?: points.lastIndex
                val fx = xAt(focusIdx)
                val fy = yAt(points[focusIdx].rate)

                if (selectedIndex != null) {
                    drawLine(
                        color = trendColor.copy(alpha = 0.45f),
                        start = Offset(fx, 0f),
                        end = Offset(fx, h),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                    )
                }

                drawCircle(
                    color = dotBgColor,
                    radius = 8f,
                    center = Offset(fx, fy),
                )
                drawCircle(
                    color = trendColor,
                    radius = 5.5f,
                    center = Offset(fx, fy),
                )
            }
        }

        // X-axis date labels
        val midPoint = points[points.size / 2]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = shortDateLabel(points.first().date),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontSize = 11.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = shortDateLabel(midPoint.date),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontSize = 11.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = shortDateLabel(points.last().date),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontSize = 11.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = "출처: ${history.sourceName}",
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun StatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    fontSize = 12.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

private fun offsetToIndex(x: Float, width: Float, count: Int): Int {
    if (count <= 1 || width <= 0f) return 0
    val ratio = (x / width).coerceIn(0f, 1f)
    return (ratio * (count - 1)).roundToInt().coerceIn(0, count - 1)
}

private fun shortDateLabel(isoDate: String, includeYear: Boolean = false): String {
    val parts = isoDate.split("-")
    if (parts.size != 3) return isoDate
    val y = parts[0]
    val m = parts[1].toIntOrNull() ?: return isoDate
    val d = parts[2].toIntOrNull() ?: return isoDate
    return if (includeYear) "$y.$m.$d" else "$m/$d"
}
