package de.emobilitywn.energymonitor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.emobilitywn.energymonitor.data.FrequencyPoint
import de.emobilitywn.energymonitor.data.MixSource
import de.emobilitywn.energymonitor.data.PowerHistoryPoint
import de.emobilitywn.energymonitor.data.PriceAnalytics
import de.emobilitywn.energymonitor.data.PricePoint
import de.emobilitywn.energymonitor.data.PriceWindow
import kotlin.math.abs
import kotlin.math.max

@Composable
fun FrequencyGauge(
    hz: Double,
    isStale: Boolean,
    modifier: Modifier = Modifier
) {
    val markerColor = if (isStale) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.primary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val surfaceColor = MaterialTheme.colorScheme.surface
    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .semantics {
                    contentDescription = "Netzfrequenz ${formatDecimal(hz, 3)} Hertz auf einer Skala von 49,8 bis 50,2 Hertz"
                }
        ) {
            val centerY = size.height / 2f
            val horizontalPadding = 8.dp.toPx()
            val lineWidth = size.width - 2 * horizontalPadding
            drawLine(
                color = trackColor,
                start = Offset(horizontalPadding, centerY),
                end = Offset(size.width - horizontalPadding, centerY),
                strokeWidth = 8.dp.toPx()
            )
            val normalStart = horizontalPadding + lineWidth * 0.45f
            val normalEnd = horizontalPadding + lineWidth * 0.55f
            drawLine(
                color = markerColor.copy(alpha = 0.35f),
                start = Offset(normalStart, centerY),
                end = Offset(normalEnd, centerY),
                strokeWidth = 8.dp.toPx()
            )
            val fraction = ((hz - 49.8) / 0.4).toFloat().coerceIn(0f, 1f)
            val markerX = horizontalPadding + lineWidth * fraction
            drawCircle(
                color = markerColor,
                radius = 7.dp.toPx(),
                center = Offset(markerX, centerY)
            )
            drawCircle(
                color = surfaceColor,
                radius = 2.5.dp.toPx(),
                center = Offset(markerX, centerY)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("49,8", style = MaterialTheme.typography.labelSmall)
            Text("50,0 Hz", style = MaterialTheme.typography.labelSmall)
            Text("50,2", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun FrequencyHistoryChart(
    points: List<FrequencyPoint>,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(110.dp)
            .semantics { contentDescription = "Verlauf der Netzfrequenz der letzten Minuten" }
    ) {
        if (points.size < 2) return@Canvas
        val values = points.map { it.hz.toFloat() }
        var minimum = minOf(49.95f, values.min())
        var maximum = maxOf(50.05f, values.max())
        if (maximum - minimum < 0.02f) {
            minimum -= 0.01f
            maximum += 0.01f
        }
        val range = maximum - minimum
        val verticalPadding = 8.dp.toPx()
        fun y(value: Float): Float = verticalPadding +
            (maximum - value) / range * (size.height - 2 * verticalPadding)

        drawLine(
            color = gridColor,
            start = Offset(0f, y(50f)),
            end = Offset(size.width, y(50f)),
            strokeWidth = 1.dp.toPx()
        )
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = index / (values.size - 1).toFloat() * size.width
            if (index == 0) path.moveTo(x, y(value)) else path.lineTo(x, y(value))
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx())
        )
    }
}

@Composable
fun PriceHistoryChart(
    prices: List<PricePoint>,
    bestWindow: PriceWindow?,
    currentTimeEpochSeconds: Long,
    modifier: Modifier = Modifier,
    intervalSeconds: Long = 900
) {
    if (prices.isEmpty()) return
    require(intervalSeconds > 0)

    val regularColor = MaterialTheme.colorScheme.secondary
    val bestColor = MaterialTheme.colorScheme.primary
    val negativeColor = EnergySourceColors.negativePrice
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val currentBarColor = Color.White
    val currentBorderColor = MaterialTheme.colorScheme.onSurface
    val currentIndex = PriceAnalytics.findCurrentPriceIndex(
        prices = prices,
        currentTimeEpochSeconds = currentTimeEpochSeconds,
        intervalSeconds = intervalSeconds
    )
    val resolutionDescription = if (intervalSeconds == 3_600L) {
        "Stundenmittel"
    } else {
        "Viertelstundenbalken"
    }
    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .semantics {
                    contentDescription = "Börsenstrompreise für heute und morgen in Cent pro Kilowattstunde als $resolutionDescription"
                }
        ) {
            val values = prices.map { it.ctKwh.toFloat() }
            var minimum = minOf(0f, values.min())
            var maximum = maxOf(0f, values.max())
            if (maximum == minimum) {
                minimum -= 0.5f
                maximum += 0.5f
            }
            val range = maximum - minimum
            val verticalPadding = 8.dp.toPx()
            fun y(value: Float): Float = verticalPadding +
                (maximum - value) / range * (size.height - 2 * verticalPadding)

            val chartStart = prices.first().timestampEpochSeconds
            val chartEnd = prices.last().timestampEpochSeconds + intervalSeconds
            val duration = (chartEnd - chartStart).coerceAtLeast(intervalSeconds)
            fun x(timestamp: Long): Float {
                val clamped = timestamp.coerceIn(chartStart, chartEnd)
                return (clamped - chartStart).toFloat() / duration.toFloat() * size.width
            }

            if (bestWindow != null) {
                val left = x(bestWindow.startEpochSeconds)
                val right = x(bestWindow.endEpochSeconds)
                if (right > left) {
                    drawRect(
                        color = bestColor.copy(alpha = 0.14f),
                        topLeft = Offset(left, 0f),
                        size = Size(right - left, size.height)
                    )
                }
            }

            listOf(minimum, 0f, maximum).distinct().forEach { value ->
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y(value)),
                    end = Offset(size.width, y(value)),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val zeroY = y(0f)
            prices.forEachIndexed { index, point ->
                val valueY = y(point.ctKwh.toFloat())
                val pointEnd = point.timestampEpochSeconds + intervalSeconds
                val inBestWindow = bestWindow != null &&
                    point.timestampEpochSeconds < bestWindow.endEpochSeconds &&
                    pointEnd > bestWindow.startEpochSeconds
                val isCurrent = index == currentIndex
                val color = when {
                    isCurrent -> currentBarColor
                    inBestWindow -> bestColor
                    point.ctKwh < 0.0 -> negativeColor
                    else -> regularColor
                }
                val slotStart = x(point.timestampEpochSeconds)
                val slotEnd = x(pointEnd)
                val slotWidth = slotEnd - slotStart
                val barWidth = slotWidth * 0.72f
                val barTopLeft = Offset(
                    slotStart + (slotWidth - barWidth) / 2f,
                    minOf(valueY, zeroY)
                )
                val barSize = Size(barWidth, max(abs(valueY - zeroY), 1f))
                drawRect(
                    color = color,
                    topLeft = barTopLeft,
                    size = barSize
                )
                if (isCurrent) {
                    drawRect(
                        color = currentBorderColor,
                        topLeft = barTopLeft,
                        size = barSize,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }
        if (bestWindow != null) {
            Text(
                text = "Hintergrund: günstigstes 3-h-Fenster",
                style = MaterialTheme.typography.labelSmall,
                color = bestColor
            )
        }
        if (currentIndex != null) {
            Text(
                text = "Weiß: aktueller Wert · ${formatTime(currentTimeEpochSeconds)} Uhr",
                style = MaterialTheme.typography.labelSmall,
                color = currentBorderColor,
                fontWeight = FontWeight.Bold
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val axisIndices = listOf(
                0,
                prices.size / 4,
                prices.size / 2,
                prices.size * 3 / 4,
                prices.lastIndex
            ).distinct()
            axisIndices.forEach { index ->
                val timestamp = prices[index].timestampEpochSeconds
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatPriceAxisDay(timestamp),
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        text = formatTime(timestamp),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Min ${formatDecimal(prices.minOfOrNull { it.ctKwh }, 2)} ct/kWh",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Max ${formatDecimal(prices.maxOfOrNull { it.ctKwh }, 2)} ct/kWh",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PowerHistoryChart(
    points: List<PowerHistoryPoint>,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .semantics {
                    contentDescription = "24-Stunden-Verlauf von Verbrauch, Windenergie und Solarenergie in Gigawatt"
                }
        ) {
            if (points.size < 2) return@Canvas
            val maximum = maxOf(
                points.maxOf { it.loadGw },
                points.maxOf { it.windGw },
                points.maxOf { it.solarGw }
            ).toFloat().coerceAtLeast(1f) * 1.05f
            val verticalPadding = 8.dp.toPx()
            fun y(value: Double): Float = verticalPadding +
                (maximum - value.toFloat()) / maximum * (size.height - 2 * verticalPadding)

            repeat(4) { index ->
                val yPosition = verticalPadding +
                    index / 3f * (size.height - 2 * verticalPadding)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, yPosition),
                    end = Offset(size.width, yPosition),
                    strokeWidth = 1.dp.toPx()
                )
            }

            fun drawSeries(values: List<Double>, color: Color) {
                val path = Path()
                values.forEachIndexed { index, value ->
                    val x = index / (values.size - 1).toFloat() * size.width
                    if (index == 0) path.moveTo(x, y(value)) else path.lineTo(x, y(value))
                }
                drawPath(path, color, style = Stroke(width = 2.dp.toPx()))
            }

            drawSeries(points.map { it.loadGw }, EnergySourceColors.load)
            drawSeries(points.map { it.windGw }, EnergySourceColors.wind)
            drawSeries(points.map { it.solarGw }, EnergySourceColors.solar)
        }
        val latest = points.lastOrNull()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ChartLegendItem(
                color = EnergySourceColors.load,
                label = "Verbrauch",
                value = latest?.let { "${formatDecimal(it.loadGw, 1)} GW" }
            )
            ChartLegendItem(
                color = EnergySourceColors.wind,
                label = "Wind",
                value = latest?.let { "${formatDecimal(it.windGw, 1)} GW" }
            )
            ChartLegendItem(
                color = EnergySourceColors.solar,
                label = "Solar",
                value = latest?.let { "${formatDecimal(it.solarGw, 1)} GW" }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("0 GW", style = MaterialTheme.typography.labelSmall)
            Text(
                "max ${formatDecimal(points.maxOfOrNull { maxOf(it.loadGw, it.windGw, it.solarGw) }, 1)} GW",
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
fun MixBar(
    mix: List<MixSource>,
    modifier: Modifier = Modifier
) {
    val total = mix.sumOf { it.powerGw }
    if (total <= 0.0) return
    val visibleSources = mix.filter { it.powerGw / total * 100.0 >= 0.4 }
    val visibleTotal = visibleSources.sumOf { it.powerGw }
    if (visibleTotal <= 0.0) return
    val description = visibleSources.joinToString {
        "${it.label} ${formatDecimal(it.powerGw / total * 100.0, 0)} Prozent"
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .semantics { contentDescription = description }
    ) {
        visibleSources.forEach { source ->
            Box(
                modifier = Modifier
                    .weight((source.powerGw / visibleTotal).toFloat())
                    .fillMaxHeight()
                    .background(EnergySourceColors.forSource(source.key))
            )
        }
    }
}

@Composable
fun ChartLegendItem(
    color: Color,
    label: String,
    value: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
