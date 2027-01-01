package de.emobilitywn.energymonitor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.emobilitywn.energymonitor.data.BeaufortScale
import de.emobilitywn.energymonitor.data.WeatherHour
import de.emobilitywn.energymonitor.data.WeatherIconKind
import de.emobilitywn.energymonitor.data.WeatherLocation
import de.emobilitywn.energymonitor.data.WeatherMapper
import de.emobilitywn.energymonitor.data.WindUnit
import kotlinx.coroutines.flow.Flow
import kotlin.math.cos
import kotlin.math.sin

private val WeatherChartHeight = 160.dp
internal const val WeatherBarWidthFraction = 0.65f

@Composable
fun WeatherCard(
    state: WeatherUiState,
    onWindUnitChange: (WindUnit) -> Unit,
    onSaveLocation: (WeatherLocation) -> Unit,
    onRefresh: () -> Unit,
    onDetectLocation: () -> Unit,
    detectedLocations: Flow<WeatherLocation>,
    onGeocodeLocation: (String) -> Unit,
    onGeocodedLocationHandled: () -> Unit,
    onCancelGeocoding: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showLocationDialog by remember { mutableStateOf(false) }
    CollapsibleSectionCard(
        title = "Wetterlage",
        preferenceKey = "wetterlage",
        subtitle = "24-Stunden-Vorhersage · DWD / Bright Sky",
        modifier = modifier
    ) {
        val forecast = BeaufortScale.dominantLevel(state.hours.map { it.windKmh })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Ort: ${state.location.name}",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall
            )
            TextButton(onClick = { showLocationDialog = true }) {
                Text("ändern")
            }
        }
        if (forecast != null) {
            Text(
                text = "Heute gibt es ${forecast.label}",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                softWrap = true
            )
        }
        if (state.isLoading && state.hours.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        if (state.errorMessage != null) {
            Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
            TextButton(onClick = onRefresh) {
                Text("Erneut versuchen")
            }
        }
        if (state.hours.isNotEmpty()) {
            WindChart(state, onWindUnitChange)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SunChart(state.hours)
        } else if (!state.isLoading && state.errorMessage == null) {
            Text(
                text = "Keine Wetterdaten verfügbar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (showLocationDialog) {
        WeatherLocationDialog(
            state = state,
            detectedLocations = detectedLocations,
            onDetectLocation = onDetectLocation,
            onGeocodeLocation = onGeocodeLocation,
            onGeocodedLocationHandled = onGeocodedLocationHandled,
            onLocationDetected = { showLocationDialog = false },
            onDismiss = {
                onCancelGeocoding()
                showLocationDialog = false
            },
            onSave = {
                onSaveLocation(it)
                showLocationDialog = false
            }
        )
    }
}

@Composable
private fun WindChart(
    state: WeatherUiState,
    onWindUnitChange: (WindUnit) -> Unit
) {
    val mapper = remember { WeatherMapper() }
    val values = state.hours.map { mapper.convertWind(it.windKmh, state.windUnit) }
    val minimum = values.minOrNull() ?: 0.0
    val maximum = values.maxOrNull() ?: 0.0
    val average = if (values.isEmpty()) 0.0 else values.average()
    val unit = when (state.windUnit) {
        WindUnit.KN -> "kn"
        WindUnit.KMH -> "km/h"
        WindUnit.BF -> "bf"
    }
    val scale = WeatherScale.of(minimum, maximum)
    val ticks = listOf(
        WeatherTick(minimum, "min "),
        WeatherTick(average, "Ø "),
        WeatherTick(maximum, "max ")
    )
    val defaultBarColor = MaterialTheme.colorScheme.primary
    val orangeBarColor = Color(0xFFEF6C00)
    val redBarColor = Color(0xFFC62828)
    var showInfo by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Wind",
                modifier = Modifier.align(Alignment.CenterStart),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            WindInfoButton(
                onClick = { showInfo = true },
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.weight(1f))
            FilterChip(
                selected = state.windUnit == WindUnit.KN,
                onClick = { onWindUnitChange(WindUnit.KN) },
                label = { Text("kn") }
            )
            Spacer(modifier = Modifier.width(4.dp))
            FilterChip(
                selected = state.windUnit == WindUnit.KMH,
                onClick = { onWindUnitChange(WindUnit.KMH) },
                label = { Text("km/h") }
            )
            Spacer(modifier = Modifier.width(4.dp))
            FilterChip(
                selected = state.windUnit == WindUnit.BF,
                onClick = { onWindUnitChange(WindUnit.BF) },
                label = { Text("bf") }
            )
        }
        WeatherBars(
            hours = state.hours,
            values = values,
            scale = scale,
            ticks = ticks,
            unit = unit,
            barColor = defaultBarColor,
            valueDigits = if (state.windUnit == WindUnit.BF) 0 else 1,
            barColorForValue = { value ->
                when {
                    state.windUnit == WindUnit.BF && value >= 9.0 -> redBarColor
                    state.windUnit == WindUnit.BF && value >= 6.0 -> orangeBarColor
                    else -> defaultBarColor
                }
            }
        )
    }
    if (showInfo) {
        WindInfoDialog(onDismiss = { showInfo = false })
    }
}

@Composable
private fun WindInfoButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bulbColor = Color(0xFFF2B90C)
    Box(
        modifier = modifier
            .size(40.dp)
            .semantics { contentDescription = "Beaufort-Tabelle öffnen" }
            .clickable(
                onClick = onClick,
                onClickLabel = "Beaufort-Tabelle öffnen"
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(28.dp)) {
            val bulbCenter = Offset(size.width * 0.5f, size.height * 0.38f)
            drawCircle(
                color = bulbColor.copy(alpha = 0.18f),
                radius = minOf(size.width, size.height) * 0.48f,
                center = Offset(size.width * 0.5f, size.height * 0.5f)
            )
            repeat(8) { index ->
                val angle = index * Math.PI / 4.0
                val inner = size.width * 0.28f
                val outer = size.width * 0.34f
                drawLine(
                    color = bulbColor,
                    start = Offset(
                        bulbCenter.x + cos(angle).toFloat() * inner,
                        bulbCenter.y + sin(angle).toFloat() * inner
                    ),
                    end = Offset(
                        bulbCenter.x + cos(angle).toFloat() * outer,
                        bulbCenter.y + sin(angle).toFloat() * outer
                    ),
                    strokeWidth = 1.6.dp.toPx()
                )
            }
            drawCircle(
                color = bulbColor,
                radius = size.width * 0.20f,
                center = bulbCenter
            )
            drawRoundRect(
                color = bulbColor,
                topLeft = Offset(size.width * 0.40f, size.height * 0.54f),
                size = Size(size.width * 0.20f, size.height * 0.18f),
                cornerRadius = CornerRadius(size.width * 0.04f)
            )
        }
    }
}

@Composable
private fun WindInfoDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Beaufort-Skala") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "Windstärke in 10 m Höhe über freiem Gelände",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    softWrap = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        BeaufortTableRow(
                            bft = "Bft",
                            description = "Bezeichnung",
                            metersPerSecond = "m/s",
                            kilometersPerHour = "km/h",
                            knots = "kn",
                            bold = true
                        )
                        BeaufortScale.levels.forEach { level ->
                            BeaufortTableRow(
                                bft = level.value.toString(),
                                description = level.label,
                                metersPerSecond = level.metersPerSecond,
                                kilometersPerHour = level.kilometersPerHour,
                                knots = level.knots
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("X")
            }
        }
    )
}

@Composable
private fun BeaufortTableRow(
    bft: String,
    description: String,
    metersPerSecond: String,
    kilometersPerHour: String,
    knots: String,
    bold: Boolean = false
) {
    val fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(verticalAlignment = Alignment.CenterVertically) {
        BeaufortTableCell(bft, 32.dp, fontWeight)
        BeaufortTableCell(description, 112.dp, fontWeight)
        BeaufortTableCell(metersPerSecond, 64.dp, fontWeight)
        BeaufortTableCell(kilometersPerHour, 64.dp, fontWeight)
        BeaufortTableCell(knots, 56.dp, fontWeight)
    }
}

@Composable
private fun BeaufortTableCell(
    text: String,
    width: Dp,
    fontWeight: FontWeight
) {
    Text(
        text = text,
        modifier = Modifier.width(width),
        fontSize = 10.sp,
        fontWeight = fontWeight,
        maxLines = 2,
        softWrap = true
    )
}

@Composable
private fun SunChart(hours: List<WeatherHour>) {
    val values = hours.map { it.sunshineMinutes }
    val scale = WeatherScale.dynamic(values)
    val ticks = scale.ticks.map { WeatherTick(it) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Sonne · Sonnenschein in min/h",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        WeatherBars(
            hours = hours,
            values = values,
            scale = scale,
            ticks = ticks,
            unit = "min",
            barColor = Color(0xFFF2B90C),
            showIcons = true,
            showTemperature = true,
            unitAboveMaximum = true
        )
    }
}

@Composable
private fun WeatherBars(
    hours: List<WeatherHour>,
    values: List<Double>,
    scale: WeatherScale,
    ticks: List<WeatherTick>,
    unit: String,
    barColor: Color,
    modifier: Modifier = Modifier,
    showIcons: Boolean = false,
    showTemperature: Boolean = false,
    unitAboveMaximum: Boolean = false,
    valueDigits: Int = 1,
    barColorForValue: (Double) -> Color = { barColor }
) {
    Column(modifier = modifier) {
        if (showIcons) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Spacer(modifier = Modifier.width(64.dp))
                Row(modifier = Modifier.weight(1f)) {
                    hours.forEachIndexed { index, hour ->
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            if (index % 3 == 0) {
                                WeatherIcon(hour.iconKind, modifier = Modifier.size(42.dp))
                            }
                        }
                    }
                }
            }
        }
        if (unitAboveMaximum) {
            Text(
                text = unit,
                modifier = Modifier.width(64.dp),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Right
            )
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            WeatherYAxis(ticks, scale, unit, unitAboveMaximum, valueDigits)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(WeatherChartHeight)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    ticks.forEach { tick ->
                        val fraction = scale.fraction(tick.value)
                        val y = size.height * (1f - fraction)
                        drawLine(
                            color = Color.Gray.copy(alpha = 0.35f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxSize()) {
                    values.forEach { value ->
                        val fraction = scale.fraction(value)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            if (fraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(WeatherBarWidthFraction)
                                        .fillMaxHeight(fraction)
                                        .background(barColorForValue(value))
                                )
                            }
                        }
                    }
                }
            }
        }
        if (showTemperature) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.width(64.dp))
                Row(modifier = Modifier.weight(1f)) {
                    hours.forEachIndexed { index, hour ->
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            if (index % 3 == 0) {
                                Text(
                                    text = "${formatDecimal(hour.temperatureCelsius, 0)}°",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
        DynamicChartTimeAxis(
            axisWidth = 64.dp,
            labels = weatherChartTimeLabels(hours)
        )
    }
}

@Composable
private fun WeatherYAxis(
    ticks: List<WeatherTick>,
    scale: WeatherScale,
    unit: String,
    unitAboveMaximum: Boolean = false,
    valueDigits: Int = 1
) {
    Box(
        modifier = Modifier
            .width(64.dp)
            .height(WeatherChartHeight)
    ) {
        ticks.forEach { tick ->
            val fraction = scale.fraction(tick.value)
            val y = WeatherChartHeight * (1f - fraction) - 8.dp
            Text(
                text = if (unitAboveMaximum) {
                    formatDecimal(tick.value, 0)
                } else {
                    "${tick.prefix}${formatDecimal(tick.value, valueDigits)} $unit"
                },
                modifier = Modifier
                    .offset(y = y.coerceIn(0.dp, WeatherChartHeight - 14.dp))
                    .width(62.dp),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WeatherIcon(
    kind: WeatherIconKind,
    modifier: Modifier = Modifier
) {
    val cloudColor = MaterialTheme.colorScheme.onSurfaceVariant
    val sunColor = Color(0xFFF2B90C)
    val rainColor = Color(0xFF38BDF8)
    Canvas(modifier = modifier) {
        fun cloud(dx: Float = 0f, dy: Float = 0f, color: Color = cloudColor) {
            val width = size.width
            val height = size.height
            drawRoundRect(
                color = color,
                topLeft = Offset(width * 0.12f + dx, height * 0.48f + dy),
                size = Size(width * 0.78f, height * 0.30f),
                cornerRadius = CornerRadius(height * 0.15f)
            )
            drawCircle(color, width * 0.17f, Offset(width * 0.34f + dx, height * 0.43f + dy))
            drawCircle(color, width * 0.22f, Offset(width * 0.57f + dx, height * 0.36f + dy))
            drawCircle(color, width * 0.14f, Offset(width * 0.76f + dx, height * 0.46f + dy))
        }

        fun sun(center: Offset, radius: Float) {
            drawCircle(sunColor, radius, center)
            repeat(8) { index ->
                val angle = index * Math.PI / 4.0
                val inner = radius * 1.35f
                val outer = radius * 1.75f
                drawLine(
                    color = sunColor,
                    start = Offset(
                        center.x + cos(angle).toFloat() * inner,
                        center.y + sin(angle).toFloat() * inner
                    ),
                    end = Offset(
                        center.x + cos(angle).toFloat() * outer,
                        center.y + sin(angle).toFloat() * outer
                    ),
                    strokeWidth = 1.2.dp.toPx()
                )
            }
        }

        when (kind) {
            WeatherIconKind.FULL_SUN -> sun(
                Offset(size.width / 2, size.height / 2),
                size.width * 0.18f
            )
            WeatherIconKind.PARTLY_SUN -> {
                sun(Offset(size.width * 0.35f, size.height * 0.32f), size.width * 0.14f)
                cloud(dx = size.width * 0.12f, dy = size.height * 0.18f)
            }
            WeatherIconKind.CLOUDY -> cloud()
            WeatherIconKind.RAIN -> {
                cloud(dy = -size.height * 0.08f)
                repeat(3) { index ->
                    val x = size.width * (0.30f + index * 0.20f)
                    drawLine(
                        color = rainColor,
                        start = Offset(x, size.height * 0.78f),
                        end = Offset(x - size.width * 0.06f, size.height * 0.98f),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherLocationDialog(
    state: WeatherUiState,
    detectedLocations: Flow<WeatherLocation>,
    onDetectLocation: () -> Unit,
    onGeocodeLocation: (String) -> Unit,
    onGeocodedLocationHandled: () -> Unit,
    onLocationDetected: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (WeatherLocation) -> Unit
) {
    val current = state.location
    val geocodedLocation = state.geocodedLocation
    var name by remember(current) { mutableStateOf(current.name) }
    var latitude by remember(current) { mutableStateOf(current.latitude.toString()) }
    var longitude by remember(current) { mutableStateOf(current.longitude.toString()) }
    var error by remember(current) { mutableStateOf<String?>(null) }
    LaunchedEffect(detectedLocations) {
        detectedLocations.collect { onLocationDetected() }
    }
    LaunchedEffect(geocodedLocation) {
        if (geocodedLocation != null) {
            name = geocodedLocation.name
            latitude = geocodedLocation.latitude.toString()
            longitude = geocodedLocation.longitude.toString()
            error = null
            onGeocodedLocationHandled()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Wetterort ändern") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Ortsname") },
                    singleLine = true
                )
                Button(
                    onClick = {
                        error = null
                        onGeocodeLocation(name)
                    },
                    enabled = !state.isGeocodingLocation && !state.isDetectingLocation,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (state.isGeocodingLocation) {
                            "Koordinaten werden ermittelt …"
                        } else {
                            "Koordinaten ermitteln"
                        }
                    )
                }
                OutlinedTextField(
                    value = latitude,
                    onValueChange = { latitude = it },
                    label = { Text("Breitengrad") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = longitude,
                    onValueChange = { longitude = it },
                    label = { Text("Längengrad") },
                    singleLine = true
                )
                Button(
                    onClick = {
                        error = null
                        onDetectLocation()
                    },
                    enabled = !state.isDetectingLocation && !state.isGeocodingLocation,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (state.isDetectingLocation) {
                            "Standort wird ermittelt …"
                        } else {
                            "Standort ermitteln"
                        }
                    )
                }
                val displayedError = error ?: state.locationError
                if (displayedError != null) {
                    Text(
                        text = displayedError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val latitudeValue = latitude.toDoubleOrNull()
                    val longitudeValue = longitude.toDoubleOrNull()
                    if (name.isBlank() || latitudeValue == null || longitudeValue == null ||
                        latitudeValue !in -90.0..90.0 || longitudeValue !in -180.0..180.0
                    ) {
                        error = "Bitte gültigen Ortsnamen und Koordinaten eingeben."
                    } else {
                        onSave(WeatherLocation(name.trim(), latitudeValue, longitudeValue))
                    }
                }
            ) {
                Text("Speichern")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

private data class WeatherTick(
    val value: Double,
    val prefix: String = ""
)
