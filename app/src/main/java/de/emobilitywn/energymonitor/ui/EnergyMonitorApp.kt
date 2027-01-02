package de.emobilitywn.energymonitor.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import de.emobilitywn.energymonitor.data.EnergySnapshot
import de.emobilitywn.energymonitor.data.FrequencySnapshot
import de.emobilitywn.energymonitor.data.MixSource
import de.emobilitywn.energymonitor.data.PriceAnalytics
import de.emobilitywn.energymonitor.data.PriceAxisScale
import de.emobilitywn.energymonitor.data.PriceDaySelection
import de.emobilitywn.energymonitor.data.PricePoint
import de.emobilitywn.energymonitor.data.PriceWindow
import de.emobilitywn.energymonitor.data.WallboxParameter
import de.emobilitywn.energymonitor.data.WeatherLocation
import de.emobilitywn.energymonitor.data.WindUnit
import de.emobilitywn.energymonitor.data.parseWallboxParameterInput
import de.emobilitywn.energymonitor.data.withFixedCosts
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

private const val PRICE_REFRESH_INTERVAL_MS = 3_600_000L

@Composable
fun EnergyMonitorApp(
    viewModel: EnergyViewModel,
    weatherViewModel: WeatherViewModel,
    wallboxParameterViewModel: WallboxParameterViewModel,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onDetectLocation: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val weatherState by weatherViewModel.uiState.collectAsStateWithLifecycle()
    val wallboxParameter by wallboxParameterViewModel.parameter.collectAsStateWithLifecycle()
    var showParameterDialog by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastPriceRefresh = System.currentTimeMillis()
            viewModel.refreshPrices()
            while (true) {
                delay(60_000)
                val now = System.currentTimeMillis()
                val forcePrices = now - lastPriceRefresh >= PRICE_REFRESH_INTERVAL_MS
                viewModel.refresh(forcePrices = forcePrices)
                if (forcePrices) {
                    lastPriceRefresh = now
                }
            }
        }
    }
    LaunchedEffect(weatherViewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            weatherViewModel.refresh()
            while (true) {
                delay(900_000)
                weatherViewModel.refresh()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        MonitorHeader(
            darkTheme = darkTheme,
            isRefreshing = state.isRefreshing || weatherState.isLoading,
            onToggleTheme = onToggleTheme,
            onOpenParameters = { showParameterDialog = true },
            onRefresh = {
                viewModel.refreshPrices()
                weatherViewModel.refresh()
            }
        )
        if (state.isRefreshing || weatherState.isLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        }
        val snapshot = state.snapshot
        when {
            snapshot == null && state.isRefreshing -> LoadingContent()
            snapshot == null -> ErrorContent(
                message = state.errorMessage
                    ?: "Noch keine Energiedaten verfügbar.",
                onRetry = {
                    viewModel.refreshPrices()
                    weatherViewModel.refresh()
                }
            )
            else -> DashboardContent(
                snapshot = snapshot,
                errorMessage = state.errorMessage,
                weatherState = weatherState,
                wallboxParameter = wallboxParameter,
                onWallboxParameterChange = wallboxParameterViewModel::updateParameter,
                onWindUnitChange = weatherViewModel::setWindUnit,
                onSaveWeatherLocation = { location ->
                    weatherViewModel.updateLocation(location.name, location.latitude, location.longitude)
                },
                onRefreshWeather = weatherViewModel::refresh,
                onDetectLocation = onDetectLocation,
                detectedLocations = weatherViewModel.detectedLocations,
                onGeocodeLocation = weatherViewModel::geocodeLocation,
                onGeocodedLocationHandled = weatherViewModel::onGeocodedLocationHandled,
                onCancelGeocoding = weatherViewModel::cancelGeocoding,
                modifier = Modifier.weight(1f)
            )
        }
    }
    if (showParameterDialog) {
        WallboxParameterDialog(
            parameter = wallboxParameter,
            onDismiss = { showParameterDialog = false },
            onSave = { updatedParameter ->
                wallboxParameterViewModel.updateParameter(updatedParameter)
                showParameterDialog = false
            }
        )
    }
}

@Composable
private fun MonitorHeader(
    darkTheme: Boolean,
    isRefreshing: Boolean,
    onToggleTheme: () -> Unit,
    onOpenParameters: () -> Unit,
    onRefresh: () -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live-Energie-Monitor",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Deutschland · Stromnetz & Börsenpreis",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onOpenParameters,
                modifier = Modifier.size(40.dp)
            ) {
                Text("P")
            }
            TextButton(onClick = onToggleTheme) {
                Text(if (darkTheme) "Hell" else "Dunkel")
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Direkte JSON-Daten · kein Tracking",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = onRefresh,
                enabled = !isRefreshing
            ) {
                Text(if (isRefreshing) "Lädt …" else "Aktualisieren")
            }
        }
    }
}

@Composable
private fun LoadingContent() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(16.dp))
            Text("Live-Daten werden geladen …")
        }
    }
}

@Composable
private fun ErrorContent(
    message: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
            Button(onClick = onRetry) {
                Text("Erneut versuchen")
            }
        }
    }
}

@Composable
private fun DashboardContent(
    snapshot: EnergySnapshot,
    errorMessage: String?,
    weatherState: WeatherUiState,
    wallboxParameter: WallboxParameter,
    onWallboxParameterChange: (WallboxParameter) -> Unit,
    onWindUnitChange: (WindUnit) -> Unit,
    onSaveWeatherLocation: (WeatherLocation) -> Unit,
    onRefreshWeather: () -> Unit,
    onDetectLocation: () -> Unit,
    detectedLocations: Flow<WeatherLocation>,
    onGeocodeLocation: (String) -> Unit,
    onGeocodedLocationHandled: () -> Unit,
    onCancelGeocoding: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (errorMessage != null) {
            item {
                InlineError(errorMessage)
            }
        }
        if (snapshot.bestWindow != null) {
            item {
                BestWindowCard(
                    window = snapshot.bestWindow,
                    currentPriceCtKwh = snapshot.currentPriceCtKwh,
                    parameter = wallboxParameter,
                    onParameterChange = onWallboxParameterChange
                )
            }
        }
        item {
            WallboxOptimusCard(
                prices = snapshot.prices,
                parameter = wallboxParameter,
                onParameterChange = onWallboxParameterChange
            )
        }
        item {
            PriceCard(
                prices = snapshot.prices,
                currentPriceCtKwh = snapshot.currentPriceCtKwh,
                parameter = wallboxParameter,
                onParameterChange = onWallboxParameterChange
            )
        }
        item {
            LiveEnergyCard(snapshot)
        }
        item {
            CollapsibleSectionCard(
                title = "Was Deutschland gerade erzeugt",
                preferenceKey = "strommix",
                subtitle = "Strommix · Leistungsdaten: ${formatTimestamp(snapshot.powerUpdatedAtEpochSeconds)}"
            ) {
                if (snapshot.mix.isEmpty()) {
                    EmptyText("Keine Erzeugungsdaten verfügbar.")
                } else {
                    MixBar(snapshot.mix)
                    MixList(snapshot.mix)
                }
            }
        }
        item {
            CollapsibleSectionCard(
                title = "Verlauf der letzten 24 Stunden",
                preferenceKey = "power_verlauf",
                subtitle = "Verbrauch und Erzeugung in Gigawatt"
            ) {
                if (snapshot.powerHistory.size < 2) {
                    EmptyText("Keine Verlaufsdaten verfügbar.")
                } else {
                    PowerHistoryChart(snapshot.powerHistory)
                }
            }
        }
        item {
            WeatherCard(
                state = weatherState,
                onWindUnitChange = onWindUnitChange,
                onSaveLocation = onSaveWeatherLocation,
                onRefresh = onRefreshWeather,
                onDetectLocation = onDetectLocation,
                detectedLocations = detectedLocations,
                onGeocodeLocation = onGeocodeLocation,
                onGeocodedLocationHandled = onGeocodedLocationHandled,
                onCancelGeocoding = onCancelGeocoding
            )
        }
        item {
            FrequencyCard(snapshot.frequency)
        }
        item {
            SourceCard(snapshot)
        }
    }
}

@Composable
private fun PriceCard(
    prices: List<PricePoint>,
    currentPriceCtKwh: Double?,
    parameter: WallboxParameter,
    onParameterChange: (WallboxParameter) -> Unit
) {
    val fixedCostCtPerKwh = parameter.fixedCostCtPerKwh()
    val priceMode = if (fixedCostCtPerKwh > 0.0) "brutto" else "netto"
    val displayPrices = remember(prices, parameter) {
        prices.map { point ->
            point.withFixedCosts(parameter)
        }
    }
    val displayCurrentPrice = currentPriceCtKwh?.let { parameter.plusFixedCosts(it) }
    var hourly by rememberSaveable { mutableStateOf(false) }
    var selectedDay by rememberSaveable { mutableStateOf(PriceDaySelection.TODAY) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentTimeEpochSeconds by remember {
        mutableLongStateOf(System.currentTimeMillis() / 1_000L)
    }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                currentTimeEpochSeconds = System.currentTimeMillis() / 1_000L
                delay(30_000)
            }
        }
    }

    val tomorrowAvailable = PriceAnalytics.hasCompleteTomorrow(
        prices = prices,
        currentTimeEpochSeconds = currentTimeEpochSeconds
    )
    LaunchedEffect(tomorrowAvailable, selectedDay) {
        if (!tomorrowAvailable && selectedDay == PriceDaySelection.TWO_DAYS) {
            selectedDay = PriceDaySelection.TODAY
        }
    }

    val intervalSeconds = if (hourly) 3_600L else 900L
    val resolutionPrices = if (hourly) {
        PriceAnalytics.aggregateByHour(displayPrices)
    } else {
        displayPrices
    }
    val range = PriceAnalytics.selectPriceRange(
        selection = selectedDay,
        currentTimeEpochSeconds = currentTimeEpochSeconds
    )
    val currentDayRange = PriceAnalytics.selectPriceRange(
        selection = PriceDaySelection.TODAY,
        currentTimeEpochSeconds = currentTimeEpochSeconds
    )
    val currentDayAverage = PriceAnalytics.averageBetween(
        prices = displayPrices,
        startEpochSeconds = currentDayRange.startEpochSeconds,
        endEpochSeconds = currentDayRange.endEpochSeconds
    )
    val visibleRawPrices = displayPrices.filter {
        it.timestampEpochSeconds >= range.startEpochSeconds &&
            it.timestampEpochSeconds < range.endEpochSeconds
    }
    val displayedPrices = if (hourly) {
        PriceAnalytics.aggregateByHour(visibleRawPrices)
    } else {
        visibleRawPrices
    }
    val scale = PriceAnalytics.calculatePriceAxisScale(visibleRawPrices)
        ?: PriceAnalytics.calculatePriceAxisScale(displayPrices)
    val currentIndex = PriceAnalytics.findCurrentPriceIndex(
        prices = resolutionPrices,
        currentTimeEpochSeconds = currentTimeEpochSeconds,
        intervalSeconds = intervalSeconds
    )
    val currentPoint = currentIndex?.let { resolutionPrices[it] }
    val gaugePrice = currentPoint?.ctKwh ?: displayCurrentPrice
    val gaugeStart = currentPoint?.timestampEpochSeconds ?: (
        currentTimeEpochSeconds - Math.floorMod(currentTimeEpochSeconds, intervalSeconds)
        )
    val gaugeEnd = gaugeStart + intervalSeconds

    CollapsibleSectionCard(
        title = "Börsenstrompreis",
        preferenceKey = "boersenstrompreis",
        subtitle = "Day-Ahead DE/LU · ct/kWh $priceMode",
        action = {
            WallboxPowerButton(
                enabled = parameter.enabled,
                onToggle = {
                    onParameterChange(parameter.copy(enabled = !parameter.enabled))
                }
            )
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            FilterChip(
                selected = !hourly,
                onClick = { hourly = false },
                label = { Text("15 Min") }
            )
            FilterChip(
                selected = hourly,
                onClick = { hourly = true },
                label = { Text("60 Min") }
            )
        }
        if (scale != null) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CurrentPriceGauge(
                    priceCtKwh = gaugePrice,
                    startEpochSeconds = gaugeStart,
                    endEpochSeconds = gaugeEnd,
                    scale = scale
                )
            }
        }
        Text(
            text = if (currentDayAverage == null) {
                "Durchschnitt: – Cent · $priceMode"
            } else {
                "Durchschnitt: ${formatDecimal(currentDayAverage, 0)} Cent · $priceMode"
            },
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        when {
            selectedDay == PriceDaySelection.TOMORROW && !tomorrowAvailable -> {
                TomorrowPriceUnavailableMessage()
            }
            displayedPrices.isEmpty() || scale == null -> {
                EmptyText("Keine Preisdaten für diesen Zeitraum verfügbar.")
            }
            else -> {
                PriceStepChart(
                    prices = displayedPrices,
                    range = range,
                    scale = scale,
                    currentTimeEpochSeconds = currentTimeEpochSeconds,
                    intervalSeconds = intervalSeconds
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PriceDaySelection.entries
                .filter { selection ->
                    selection != PriceDaySelection.TWO_DAYS || tomorrowAvailable
                }
                .forEach { selection ->
                    FilterChip(
                        selected = selection == selectedDay,
                        onClick = { selectedDay = selection },
                        modifier = Modifier.weight(1f),
                        label = {
                            Text(
                                when (selection) {
                                    PriceDaySelection.TODAY -> "Heute"
                                    PriceDaySelection.TOMORROW -> "Morgen"
                                    PriceDaySelection.TWO_DAYS -> "2 Tage"
                                }
                            )
                        }
                    )
                }
        }
    }
}

@Composable
private fun TomorrowPriceUnavailableMessage() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "⚡😊",
            fontSize = 40.sp,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Die Daten für Morgen sind zwischen 13 und 15 Uhr verfügbar.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CurrentPriceGauge(
    priceCtKwh: Double?,
    startEpochSeconds: Long,
    endEpochSeconds: Long,
    scale: PriceAxisScale,
    modifier: Modifier = Modifier
) {
    val indicatorColor = if (priceCtKwh != null) {
        priceColor(priceCtKwh, scale)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val progress = if (priceCtKwh != null) {
        ((priceCtKwh - scale.minimum) /
            (scale.maximum - scale.minimum)).coerceIn(0.0, 1.0).toFloat()
    } else {
        0f
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = modifier.size(140.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 12.dp.toPx()
            val arcTopLeft = Offset(strokeWidth / 2, strokeWidth / 2)
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (progress > 0f) {
                drawArc(
                    color = indicatorColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (priceCtKwh == null) {
                    "– Cent"
                } else {
                    "${formatDecimal(priceCtKwh, 0)} Cent"
                },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${formatTime(startEpochSeconds)}–${formatTime(endEpochSeconds)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FrequencyCard(frequency: FrequencySnapshot?) {
    CollapsibleSectionCard(
        title = "Netzfrequenz",
        preferenceKey = "netzfrequenz",
        subtitle = "Kontinentaleuropäisches Verbundnetz · Sollwert 50,000 Hz"
    ) {
        if (frequency == null) {
            EmptyText("Frequenzdaten sind derzeit nicht verfügbar.")
            return@CollapsibleSectionCard
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = formatDecimal(frequency.hz, 3),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = " Hz",
                modifier = Modifier.padding(bottom = 6.dp),
                style = MaterialTheme.typography.titleMedium
            )
        }
        val deviation = abs(frequency.hz - 50.0)
        val status = when {
            frequency.isStale -> "Messwert ist verzögert"
            deviation <= 0.01 -> "Nahe am Sollwert"
            deviation <= 0.2 -> "Im normalen Regelbereich"
            else -> "Starke Abweichung vom Sollwert"
        }
        Text(
            text = status,
            color = if (deviation > 0.2 && !frequency.isStale) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            style = MaterialTheme.typography.bodySmall
        )
        FrequencyGauge(frequency.hz, frequency.isStale)
        if (frequency.recent.size >= 2) {
            FrequencyHistoryChart(frequency.recent)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SmallFact(
                label = "Primärregelleistung",
                value = "${formatDecimal(frequency.fcrMw, 0)} MW",
                modifier = Modifier.weight(1f)
            )
            SmallFact(
                label = "RoCoF (15 s)",
                value = "${formatSignedDecimal(frequency.rocofMhzPerSecond, 2)} mHz/s",
                modifier = Modifier.weight(1f)
            )
        }
        Text(
            text = "Messzeit: ${formatTimestamp(frequency.timestampEpochSeconds)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LiveEnergyCard(
    snapshot: EnergySnapshot,
    modifier: Modifier = Modifier
) {
    CollapsibleSectionCard(
        title = "Live-Energie",
        preferenceKey = "live_energie",
        subtitle = "Datenstand: ${formatTimestamp(snapshot.powerUpdatedAtEpochSeconds)}",
        modifier = modifier
    ) {
        MetricsGrid(snapshot)
    }
}

@Composable
private fun MetricsGrid(snapshot: EnergySnapshot) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                label = "Verbrauch",
                value = formatDecimal(snapshot.loadGw, 1),
                unit = "GW",
                hint = "Deutschland",
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                label = "Erneuerbare",
                value = formatDecimal(snapshot.renewableShareGenerationPct, 1),
                unit = "%",
                hint = "${formatDecimal(snapshot.renewableShareLoadPct, 1)} % am Verbrauch",
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                label = "Börsenpreis",
                value = formatDecimal(snapshot.currentPriceCtKwh, 2),
                unit = "ct/kWh",
                hint = "netto · DE/LU",
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                label = "CO₂-Intensität",
                value = formatDecimal(snapshot.co2GPerKwh, 0),
                unit = "g/kWh",
                hint = "Erzeugung inkl. Vorkette",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    unit: String,
    hint: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(text = unit, style = MaterialTheme.typography.bodySmall)
            Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BestWindowCard(
    window: PriceWindow,
    currentPriceCtKwh: Double?,
    parameter: WallboxParameter,
    onParameterChange: (WallboxParameter) -> Unit
) {
    val collapsibleState = rememberCollapsibleState("bestes_3h_fenster")
    val fixedCostCtPerKwh = parameter.fixedCostCtPerKwh()
    val displayedAverage = parameter.plusFixedCosts(window.averageCtKwh)
    val displayedCurrentPrice = currentPriceCtKwh?.let { parameter.plusFixedCosts(it) }
    val priceMode = if (fixedCostCtPerKwh > 0.0) "brutto" else "netto"
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Günstigstes 3-h-Fenster",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                if (collapsibleState.expanded) {
                    WallboxPowerButton(
                        enabled = parameter.enabled,
                        onToggle = {
                            onParameterChange(parameter.copy(enabled = !parameter.enabled))
                        }
                    )
                }
                CollapseToggle(
                    expanded = collapsibleState.expanded,
                    onToggle = collapsibleState::toggle
                )
            }
            if (collapsibleState.expanded) {
                Text(
                    text = formatPriceWindow(window),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "Ø ${formatDecimal(displayedAverage, 2)} ct/kWh · $priceMode",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = if (fixedCostCtPerKwh > 0.0) {
                        "Aktuell ${formatDecimal(displayedCurrentPrice, 2)} ct/kWh · brutto inkl. Fixkosten und MwSt."
                    } else {
                        "Aktuell ${formatDecimal(displayedCurrentPrice, 2)} ct/kWh · netto · ohne Steuern, Umlagen und Netzentgelte"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun WallboxOptimusCard(
    prices: List<PricePoint>,
    parameter: WallboxParameter,
    onParameterChange: (WallboxParameter) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentTimeEpochSeconds by remember {
        mutableLongStateOf(System.currentTimeMillis() / 1_000L)
    }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                currentTimeEpochSeconds = System.currentTimeMillis() / 1_000L
                delay(60_000)
            }
        }
    }
    val windows = remember(prices, currentTimeEpochSeconds) {
        PriceAnalytics.findBestSixHourWindows(
            prices = prices,
            currentTimeEpochSeconds = currentTimeEpochSeconds
        )
    }
    val barColors = listOf(
        Color(0xFF2E7D32),
        Color(0xFFF9A825),
        Color(0xFFEF6C00),
        Color(0xFFC62828)
    )
    val priceRanks = windows.sortedBy { it.averageCtKwh }
        .mapIndexed { index, window -> window.startEpochSeconds to index }
        .toMap()
    val fixedCostCtPerKwh = parameter.fixedCostCtPerKwh()

    CollapsibleSectionCard(
        title = "Wallbox Optimus",
        preferenceKey = "wallbox_optimus",
        subtitle = "Vier günstigste Ladefenster · je 6 Stunden · H: heute / M: morgen",
        action = {
            WallboxPowerButton(
                enabled = parameter.enabled,
                onToggle = {
                    onParameterChange(parameter.copy(enabled = !parameter.enabled))
                }
            )
        }
    ) {
        if (windows.isEmpty()) {
            EmptyText("Noch keine vollständigen 6-h-Fenster verfügbar.")
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                windows.forEach { window ->
                    val rank = priceRanks.getValue(window.startEpochSeconds)
                    val contentColor = if (rank == 1) Color.Black else Color.White
                    val displayedPrice = parameter.plusFixedCosts(window.averageCtKwh)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(barColors[rank.coerceIn(0, barColors.lastIndex)]),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Ø ${formatDecimal(displayedPrice, 1)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = contentColor
                                )
                                Text(
                                    text = "ct/kWh",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = contentColor
                                )
                                Text(
                                    text = if (fixedCostCtPerKwh > 0.0) "Gesamt" else "Börse",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = contentColor
                                )
                            }
                        }
                        Text(
                            text = window.dayLabel?.let {
                                "$it ${formatHour(window.startEpochSeconds)}"
                            } ?: formatHour(window.startEpochSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "– ${formatHour(window.endEpochSeconds)}",
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            if (windows.size < 4) {
                EmptyText("Für vier Balken werden noch vollständige Preisdaten benötigt.")
            }
        }
    }
}

@Composable
private fun WallboxPowerButton(
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconColor = if (enabled) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val backgroundColor = if (enabled) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(backgroundColor)
            .clickable(
                onClick = onToggle,
                onClickLabel = if (enabled) {
                    "Fixkosten ausschalten"
                } else {
                    "Fixkosten einschalten"
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val strokeWidth = 2.4.dp.toPx()
            val inset = strokeWidth * 1.2f
            drawArc(
                color = iconColor,
                startAngle = -45f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - 2 * inset, size.height - 2 * inset),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawLine(
                color = iconColor,
                start = Offset(size.width / 2, size.height * 0.12f),
                end = Offset(size.width / 2, size.height * 0.52f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun WallboxParameterDialog(
    parameter: WallboxParameter,
    onDismiss: () -> Unit,
    onSave: (WallboxParameter) -> Unit
) {
    var monthlyCost by remember(parameter) {
        mutableStateOf(parameterInput(parameter.monthlyCostEur))
    }
    var meteringFee by remember(parameter) {
        mutableStateOf(parameterInput(parameter.meteringFeeEurPerKwh))
    }
    var gridFee by remember(parameter) {
        mutableStateOf(parameterInput(parameter.gridFeeEurPerKwh))
    }
    var vatPercent by remember(parameter) {
        mutableStateOf(parameterInput(parameter.vatPercent, blankIfZero = false))
    }
    var monthlyConsumption by remember(parameter) {
        mutableStateOf(parameterInput(parameter.monthlyConsumptionKwh))
    }
    var error by remember(parameter) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eigener Stromtarif") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WallboxParameterField(
                    value = monthlyCost,
                    onValueChange = { monthlyCost = it },
                    label = "Kosten pro Monat in €:"
                )
                WallboxParameterField(
                    value = meteringFee,
                    onValueChange = { meteringFee = it },
                    label = "Messstellengebühr in €/kWh:"
                )
                WallboxParameterField(
                    value = gridFee,
                    onValueChange = { gridFee = it },
                    label = "Netznutzungsgebühr in €/kWh:"
                )
                WallboxParameterField(
                    value = vatPercent,
                    onValueChange = { vatPercent = it },
                    label = "MwSt in %:"
                )
                WallboxParameterField(
                    value = monthlyConsumption,
                    onValueChange = { monthlyConsumption = it },
                    label = "Voraussichtlicher Verbrauch pro Monat in kWh:"
                )
                Text(
                    text = "Netto = Monatskosten ÷ Verbrauch + Gebühren. Brutto = Netto + MwSt-Betrag; Diagramm = Brutto × 100 in ct/kWh.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    try {
                        val updatedParameter = WallboxParameter(
                            monthlyCostEur = parseWallboxParameterInput(monthlyCost),
                            meteringFeeEurPerKwh = parseWallboxParameterInput(meteringFee),
                            gridFeeEurPerKwh = parseWallboxParameterInput(gridFee),
                            vatPercent = parseWallboxParameterInput(vatPercent),
                            monthlyConsumptionKwh = parseWallboxParameterInput(monthlyConsumption),
                            enabled = parameter.enabled
                        )
                        val hasCosts = listOf(
                            updatedParameter.monthlyCostEur,
                            updatedParameter.meteringFeeEurPerKwh,
                            updatedParameter.gridFeeEurPerKwh
                        ).any { it > 0.0 }
                        if (hasCosts && updatedParameter.monthlyConsumptionKwh <= 0.0) {
                            error = "Bitte Verbrauch pro Monat größer 0 eingeben."
                        } else {
                            error = null
                            onSave(updatedParameter)
                        }
                    } catch (exception: IllegalArgumentException) {
                        error = exception.message ?: "Bitte Eingaben prüfen."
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

@Composable
private fun WallboxParameterField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun parameterInput(value: Double, blankIfZero: Boolean = true): String {
    if (blankIfZero && value == 0.0) return ""
    return String.format(Locale.GERMANY, "%.4f", value)
        .trimEnd('0')
        .trimEnd(',')
}

@Composable
private fun MixList(mix: List<MixSource>) {
    val total = mix.sumOf { it.powerGw }
    BoxWithConstraints {
        val columns = if (maxWidth >= 600.dp) 4 else 2
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            mix.chunked(columns).forEach { rowSources ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    rowSources.forEach { source ->
                        MixListItem(
                            source = source,
                            total = total,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowSources.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MixListItem(
    source: MixSource,
    total: Double,
    modifier: Modifier = Modifier
) {
    val percentage = if (total > 0.0) source.powerGw / total * 100.0 else 0.0
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(EnergySourceColors.forSource(source.key))
        )
        Column {
            Text(
                text = "${source.label} ${formatDecimal(percentage, 0)} %",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "${formatDecimal(source.powerGw, 1)} GW",
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SmallFact(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SourceCard(snapshot: EnergySnapshot) {
    val uriHandler = LocalUriHandler.current
    CollapsibleSectionCard(
        title = "Daten & Hinweise",
        preferenceKey = "daten_hinweise"
    ) {
        Text(
            text = "Fachquelle: ${snapshot.sourceNote}",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            text = "Author: build with Vibe / Horst E. / e-mobility@email.de",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            text = "Bereitstellung über die dokumentierte JSON-Schnittstelle von stromnetz-live.de. Erzeugung und Verbrauch können gegenüber Echtzeit verzögert sein.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Historische Day-Ahead-Preise: Energy-Charts/Fraunhofer ISE, Datenbasis BNetzA SMARD, CC BY 4.0.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Wettervorhersage: Datenbasis Deutscher Wetterdienst (DWD) über Bright Sky; DWD-Nutzungsbedingungen. Wetterort und Koordinaten werden lokal gespeichert.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Ortssuche und Ortsnamensauflösung: Android-Geocoder, sonst Nominatim. Daten © OpenStreetMap-Mitwirkende, ODbL 1.0. Der eingegebene Ortsname bzw. die Koordinaten werden zur Abfrage an den jeweiligen Dienst übertragen.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (snapshot.isPowerStale) {
            Text(
                text = "Die Leistungsdaten sind von der Quelle als verzögert markiert.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        Row {
            TextButton(onClick = { uriHandler.openUri("https://stromnetz-live.de/?theme=hell") }) {
                Text("Stromnetz Live")
            }
            TextButton(onClick = { uriHandler.openUri("https://www.smard.de") }) {
                Text("SMARD")
            }
            TextButton(onClick = { uriHandler.openUri("https://energy-charts.info") }) {
                Text("Energy-Charts")
            }
        }
        Text(
            text = "Aktualisierung alle 60 Sekunden im Vordergrund · zuletzt ${formatTimestamp(snapshot.updatedAtEpochSeconds)} · Standort nur auf ausdrücklichen Wunsch · keine Analyse-Dienste",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (action != null) {
                    action()
                }
            }
            content()
        }
    }
}

@Composable
private fun InlineError(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun EmptyText(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
