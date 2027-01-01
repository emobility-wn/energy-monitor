package de.emobilitywn.energymonitor.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BrightSkyResponse(
    val weather: List<BrightSkyHour> = emptyList()
)

@Serializable
data class BrightSkyHour(
    val timestamp: String,
    @SerialName("wind_speed") val windSpeed: Double? = null,
    val sunshine: Double? = null,
    val temperature: Double? = null,
    val icon: String? = null,
    val precipitation: Double? = null,
    @SerialName("cloud_cover") val cloudCover: Double? = null
)

data class WeatherLocation(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

enum class WindUnit {
    KMH,
    KN,
    BF
}

enum class WeatherIconKind {
    RAIN,
    CLOUDY,
    PARTLY_SUN,
    FULL_SUN
}

data class WeatherHour(
    val timestampEpochSeconds: Long,
    val windKmh: Double,
    val sunshineMinutes: Double,
    val temperatureCelsius: Double,
    val iconKind: WeatherIconKind
)

data class WeatherSnapshot(
    val location: WeatherLocation,
    val hours: List<WeatherHour>
)
