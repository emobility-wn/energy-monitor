package de.emobilitywn.energymonitor.ui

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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.emobilitywn.energymonitor.data.WeatherHour

internal data class DynamicChartTimeLabel(
    val text: String,
    val fraction: Float,
    val leftAligned: Boolean = false
)

internal val dynamicChartTimeLabels = listOf(
    DynamicChartTimeLabel("06:00", 0.25f),
    DynamicChartTimeLabel("12:00", 0.5f),
    DynamicChartTimeLabel("18:00", 0.75f)
)

internal fun weatherChartTimeLabels(hours: List<WeatherHour>): List<DynamicChartTimeLabel> {
    if (hours.isEmpty()) return emptyList()
    val barInset = (1f - WeatherBarWidthFraction) / 2f
    return listOf(0, 6, 12, 18)
        .filter { it < hours.size }
        .map { index ->
            DynamicChartTimeLabel(
                text = formatTime(hours[index].timestampEpochSeconds),
                fraction = (index + barInset) / hours.size,
                leftAligned = true
            )
        }
}

@Composable
internal fun DynamicChartTimeAxis(
    axisWidth: Dp,
    modifier: Modifier = Modifier,
    labelWidth: Dp = 48.dp,
    labels: List<DynamicChartTimeLabel> = dynamicChartTimeLabels
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.width(axisWidth))
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .height(20.dp)
            ) {
                val maximumOffset = (maxWidth - labelWidth).coerceAtLeast(0.dp)
                labels.forEach { label ->
                    val x = (if (label.leftAligned) {
                        maxWidth * label.fraction
                    } else {
                        maxWidth * label.fraction - labelWidth / 2
                    }).coerceIn(0.dp, maximumOffset)
                    Text(
                        text = label.text,
                        modifier = Modifier
                            .offset(x = x)
                            .width(labelWidth),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = if (label.leftAligned) TextAlign.Start else TextAlign.Center
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.width(axisWidth))
            Text(
                text = "Uhrzeit",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
