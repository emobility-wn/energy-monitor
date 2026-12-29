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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.emobilitywn.energymonitor.data.FrequencyPoint
import de.emobilitywn.energymonitor.data.MixSource
import de.emobilitywn.energymonitor.data.PowerAnalytics
import de.emobilitywn.energymonitor.data.PowerAxisScale
import de.emobilitywn.energymonitor.data.PowerHistoryPoint

private val PowerChartHeight = 220.dp
private val PowerAxisWidth = 48.dp
private val PowerChartPadding = 8.dp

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
fun PowerHistoryChart(
    points: List<PowerHistoryPoint>,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val scale = PowerAnalytics.calculateAxisScale(points) ?: return
    Column(modifier = modifier) {
        Text(
            text = "GW",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            PowerYAxis(scale)
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(PowerChartHeight)
                    .semantics {
                        contentDescription = "24-Stunden-Verlauf von Verbrauch, Windenergie und Solarenergie in Gigawatt, Skala von 0 bis ${formatDecimal(scale.maximum, 1)} Gigawatt"
                    }
            ) {
                if (points.size < 2) return@Canvas
                fun y(value: Double): Float {
                    val fraction = ((scale.maximum - value) / scale.maximum).toFloat()
                    return PowerChartPadding.toPx() + fraction *
                        (size.height - 2 * PowerChartPadding.toPx())
                }

                scale.ticks.forEach { tick ->
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y(tick)),
                        end = Offset(size.width, y(tick)),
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
        }
        DynamicChartTimeAxis(axisWidth = PowerAxisWidth)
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
            horizontalArrangement = Arrangement.End
        ) {
            Text(
                "Max. ${formatDecimal(points.maxOfOrNull { maxOf(it.loadGw, it.windGw, it.solarGw) }, 1)} GW",
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun PowerYAxis(scale: PowerAxisScale) {
    Box(
        modifier = Modifier
            .width(PowerAxisWidth)
            .height(PowerChartHeight)
    ) {
        scale.ticks.forEach { tick ->
            val fraction = ((scale.maximum - tick) / scale.maximum).toFloat()
            val y = PowerChartPadding +
                (PowerChartHeight - PowerChartPadding * 2) * fraction - 8.dp
            Text(
                text = formatDecimal(tick, if (scale.step < 1.0) 1 else 0),
                modifier = Modifier
                    .offset(y = y.coerceIn(0.dp, PowerChartHeight - 16.dp))
                    .width(PowerAxisWidth - 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Right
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
