package de.emobilitywn.energymonitor.data

import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.Locale

class WeatherMapper {
    fun map(
        response: BrightSkyResponse,
        location: WeatherLocation,
        currentTimeEpochSeconds: Long
    ): WeatherSnapshot {
        val currentHour = Math.floorDiv(currentTimeEpochSeconds, 3_600L) * 3_600L
        val hours = response.weather.mapNotNull { hour ->
            val timestamp = parseTimestamp(hour.timestamp) ?: return@mapNotNull null
            val wind = hour.windSpeed ?: return@mapNotNull null
            val temperature = hour.temperature ?: return@mapNotNull null
            WeatherHour(
                timestampEpochSeconds = timestamp,
                windKmh = wind.coerceAtLeast(0.0),
                sunshineMinutes = ((hour.sunshine ?: 0.0) / 60.0).coerceIn(0.0, 60.0),
                temperatureCelsius = temperature,
                iconKind = mapIcon(hour.icon, hour.precipitation, hour.cloudCover)
            )
        }.filter {
            it.timestampEpochSeconds >= currentHour
        }.sortedBy {
            it.timestampEpochSeconds
        }.take(24)
        return WeatherSnapshot(location, hours)
    }

    fun mapIcon(icon: String?, precipitation: Double?, cloudCover: Double?): WeatherIconKind {
        val normalized = icon?.lowercase(Locale.GERMANY).orEmpty()
        if ((precipitation != null && precipitation > 0.0) ||
            normalized.contains("rain") ||
            normalized.contains("sleet") ||
            normalized.contains("snow") ||
            normalized.contains("hail") ||
            normalized.contains("thunder")
        ) {
            return WeatherIconKind.RAIN
        }
        return when {
            normalized.contains("partly") -> WeatherIconKind.PARTLY_SUN
            normalized.contains("clear") -> WeatherIconKind.FULL_SUN
            normalized.contains("cloud") || normalized.contains("fog") -> WeatherIconKind.CLOUDY
            cloudCover != null && cloudCover < 50.0 -> WeatherIconKind.PARTLY_SUN
            else -> WeatherIconKind.CLOUDY
        }
    }

    fun convertWind(valueKmh: Double, unit: WindUnit): Double = when (unit) {
        WindUnit.KMH -> valueKmh
        WindUnit.KN -> valueKmh / 1.852
        WindUnit.BF -> BeaufortScale.fromKmh(valueKmh).value.toDouble()
    }

    private fun parseTimestamp(value: String): Long? {
        return try {
            Instant.parse(value).epochSecond
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
