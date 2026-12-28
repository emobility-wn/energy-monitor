package de.emobilitywn.energymonitor.ui

import de.emobilitywn.energymonitor.data.PriceWindow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val berlinZone: ZoneId = ZoneId.of("Europe/Berlin")
private val timeFormatter: DateTimeFormatter = DateTimeFormatter
    .ofPattern("HH:mm", Locale.GERMANY)
    .withZone(berlinZone)
private val hourFormatter: DateTimeFormatter = DateTimeFormatter
    .ofPattern("HH 'Uhr'", Locale.GERMANY)
    .withZone(berlinZone)
private val timestampFormatter: DateTimeFormatter = DateTimeFormatter
    .ofPattern("dd.MM., HH:mm 'Uhr'", Locale.GERMANY)
    .withZone(berlinZone)
private val dayFormatter: DateTimeFormatter = DateTimeFormatter
    .ofPattern("EEE, dd.MM.", Locale.GERMANY)
    .withZone(berlinZone)

fun formatDecimal(value: Double?, digits: Int = 1): String {
    if (value == null) return "–"
    return String.format(Locale.GERMANY, "%,.${digits}f", value)
}

fun formatSignedDecimal(value: Double?, digits: Int = 1): String {
    if (value == null) return "–"
    return String.format(Locale.GERMANY, "%+,.${digits}f", value)
}

fun formatTime(epochSeconds: Long): String =
    timeFormatter.format(Instant.ofEpochSecond(epochSeconds))

fun formatHour(epochSeconds: Long): String =
    hourFormatter.format(Instant.ofEpochSecond(epochSeconds))

fun formatTimestamp(epochSeconds: Long?): String {
    if (epochSeconds == null) return "Zeitpunkt unbekannt"
    return timestampFormatter.format(Instant.ofEpochSecond(epochSeconds))
}

fun formatPriceAxisDay(epochSeconds: Long): String {
    val today = LocalDate.now(berlinZone)
    val date = Instant.ofEpochSecond(epochSeconds).atZone(berlinZone).toLocalDate()
    return when (date) {
        today -> "HEUTE"
        today.minusDays(1) -> "GESTERN"
        today.plusDays(1) -> "MORGEN"
        else -> dayFormatter.format(Instant.ofEpochSecond(epochSeconds)).uppercase(Locale.GERMANY)
    }
}

fun formatPriceWindow(window: PriceWindow): String {
    val today = LocalDate.now(berlinZone)
    val startDate = Instant.ofEpochSecond(window.startEpochSeconds).atZone(berlinZone).toLocalDate()
    val day = window.dayLabel ?: when (startDate) {
        today -> "Heute"
        today.plusDays(1) -> "Morgen"
        else -> dayFormatter.format(Instant.ofEpochSecond(window.startEpochSeconds))
    }
    return "$day · ${formatTime(window.startEpochSeconds)}–${formatTime(window.endEpochSeconds)} Uhr"
}
