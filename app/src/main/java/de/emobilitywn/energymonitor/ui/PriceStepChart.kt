package de.emobilitywn.energymonitor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.emobilitywn.energymonitor.data.PriceAnalytics
import de.emobilitywn.energymonitor.data.PriceAxisScale
import de.emobilitywn.energymonitor.data.PricePoint
import de.emobilitywn.energymonitor.data.PriceRange
import kotlin.math.abs
import kotlin.math.min

private val PriceChartHeight = 220.dp
private val PriceAxisWidth = 42.dp
private val PriceChartPadding = 8.dp

@Composable
fun PriceStepChart(
    prices: List<PricePoint>,
    range: PriceRange,
    scale: PriceAxisScale,
    currentTimeEpochSeconds: Long,
    intervalSeconds: Long,
    modifier: Modifier = Modifier
) {
    if (prices.isEmpty()) return
    require(intervalSeconds > 0)

    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceColor = MaterialTheme.colorScheme.surface
    val currentIndex = PriceAnalytics.findCurrentPriceIndex(
        prices = prices,
        currentTimeEpochSeconds = currentTimeEpochSeconds,
        intervalSeconds = intervalSeconds
    )
    Column(modifier = modifier) {
        if (range.dividerEpochSeconds != null) {
            PriceDayLabels(range)
        }
        Text(
            text = "Cent",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            PriceYAxis(scale)
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(PriceChartHeight)
                    .semantics {
                        contentDescription = "Börsenstrompreis als Stufenfläche in Cent pro Kilowattstunde"
                    }
            ) {
                val duration = (range.endEpochSeconds - range.startEpochSeconds).coerceAtLeast(1L)
                fun x(timestamp: Long): Float {
                    val clamped = timestamp.coerceIn(range.startEpochSeconds, range.endEpochSeconds)
                    return (clamped - range.startEpochSeconds).toFloat() /
                        duration.toFloat() * size.width
                }

                fun y(value: Double): Float {
                    val fraction = ((scale.maximum - value) /
                        (scale.maximum - scale.minimum)).toFloat()
                    return PriceChartPadding.toPx() + fraction *
                        (size.height - 2 * PriceChartPadding.toPx())
                }

                val zeroY = y(0.0).coerceIn(0f, size.height)
                prices.forEach { point ->
                    val startX = x(point.timestampEpochSeconds)
                    val endX = x(point.timestampEpochSeconds + intervalSeconds)
                    val valueY = y(point.ctKwh)
                    val color = priceColor(point.ctKwh, scale)
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(color.copy(alpha = 0.32f), color.copy(alpha = 0.03f))
                        ),
                        topLeft = Offset(startX, min(valueY, zeroY)),
                        size = Size(
                            (endX - startX).coerceAtLeast(0f),
                            abs(zeroY - valueY)
                        )
                    )
                }

                scale.ticks.forEach { tick ->
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y(tick)),
                        end = Offset(size.width, y(tick)),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                if (range.dividerEpochSeconds != null) {
                    val dividerX = x(range.dividerEpochSeconds)
                    drawLine(
                        color = gridColor,
                        start = Offset(dividerX, 0f),
                        end = Offset(dividerX, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                prices.forEachIndexed { index, point ->
                    val pointEnd = point.timestampEpochSeconds + intervalSeconds
                    val startX = x(point.timestampEpochSeconds)
                    val endX = x(pointEnd)
                    val valueY = y(point.ctKwh)
                    val color = priceColor(point.ctKwh, scale)
                    drawLine(
                        color = color,
                        start = Offset(startX, valueY),
                        end = Offset(endX, valueY),
                        strokeWidth = 2.dp.toPx()
                    )
                    if (index < prices.lastIndex &&
                        prices[index + 1].timestampEpochSeconds == pointEnd
                    ) {
                        drawLine(
                            color = color,
                            start = Offset(endX, valueY),
                            end = Offset(endX, y(prices[index + 1].ctKwh)),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }

                if (currentIndex != null) {
                    val point = prices[currentIndex]
                    val markerX = x(currentTimeEpochSeconds)
                    val markerY = y(point.ctKwh)
                    val color = priceColor(point.ctKwh, scale)
                    drawLine(
                        color = color.copy(alpha = 0.55f),
                        start = Offset(markerX, markerY),
                        end = Offset(markerX, size.height),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    drawCircle(
                        color = color.copy(alpha = 0.22f),
                        radius = 12.dp.toPx(),
                        center = Offset(markerX, markerY)
                    )
                    drawCircle(
                        color = color,
                        radius = 7.dp.toPx(),
                        center = Offset(markerX, markerY)
                    )
                    drawCircle(
                        color = surfaceColor,
                        radius = 2.5.dp.toPx(),
                        center = Offset(markerX, markerY)
                    )
                }
            }
        }
        PriceTimeAxis(range)
    }
}

@Composable
private fun PriceYAxis(scale: PriceAxisScale) {
    Box(
        modifier = Modifier
            .width(PriceAxisWidth)
            .height(PriceChartHeight)
    ) {
        scale.ticks.forEach { tick ->
            val fraction = ((scale.maximum - tick) /
                (scale.maximum - scale.minimum)).toFloat()
            val y = PriceChartPadding +
                (PriceChartHeight - PriceChartPadding * 2) * fraction - 8.dp
            Text(
                text = formatDecimal(tick, if (scale.step < 1.0) 1 else 0),
                modifier = Modifier
                    .offset(y = y.coerceIn(0.dp, PriceChartHeight - 16.dp))
                    .width(PriceAxisWidth - 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Right
            )
        }
    }
}

@Composable
private fun PriceDayLabels(range: PriceRange) {
    val divider = range.dividerEpochSeconds ?: return
    val labels = listOf(
        ChartLabel(
            timestamp = (range.startEpochSeconds + divider) / 2,
            fraction = 0.25f,
            text = ""
        ),
        ChartLabel(
            timestamp = (divider + range.endEpochSeconds) / 2,
            fraction = 0.75f,
            text = ""
        )
    )
    Row(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.width(PriceAxisWidth))
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(20.dp)
        ) {
            labels.forEach { label ->
                Text(
                    text = formatPriceAxisDay(label.timestamp),
                    modifier = Modifier.centeredLabel(maxWidth, label.fraction),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun PriceTimeAxis(range: PriceRange) {
    val divider = range.dividerEpochSeconds
    val labels = if (divider != null) {
        listOf(
            ChartLabel((range.startEpochSeconds + divider) / 2, 0.25f),
            ChartLabel(divider, 0.5f),
            ChartLabel((divider + range.endEpochSeconds) / 2, 0.75f)
        )
    } else {
        val duration = range.endEpochSeconds - range.startEpochSeconds
        listOf(
            ChartLabel(range.startEpochSeconds + duration / 4, 0.25f),
            ChartLabel(range.startEpochSeconds + duration / 2, 0.5f),
            ChartLabel(range.startEpochSeconds + duration * 3 / 4, 0.75f)
        )
    }.map { label ->
        label.copy(text = formatTime(label.timestamp))
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.width(PriceAxisWidth))
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
        ) {
            labels.forEach { label ->
                Text(
                    text = label.text,
                    modifier = Modifier.centeredLabel(maxWidth, label.fraction),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private data class ChartLabel(
    val timestamp: Long,
    val fraction: Float,
    val text: String = ""
)

private fun Modifier.centeredLabel(width: Dp, fraction: Float): Modifier {
    val labelWidth = 64.dp
    val x = (width * fraction - labelWidth / 2).coerceIn(0.dp, width - labelWidth)
    return this
        .offset(x = x)
        .width(labelWidth)
}

internal fun priceColor(value: Double, scale: PriceAxisScale): Color {
    val fraction = ((value - scale.minimum) /
        (scale.maximum - scale.minimum)).coerceIn(0.0, 1.0).toFloat()
    val low = Color(0xFF2DD4BF)
    val middle = Color(0xFFEAB308)
    val high = Color(0xFFF97316)
    return if (fraction <= 0.5f) {
        lerp(low, middle, fraction * 2)
    } else {
        lerp(middle, high, (fraction - 0.5f) * 2)
    }
}
