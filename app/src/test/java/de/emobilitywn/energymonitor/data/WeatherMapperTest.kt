package de.emobilitywn.energymonitor.data

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherMapperTest {
    private val mapper = WeatherMapper()
    private val location = WeatherLocation("Waiblingen", 48.8269, 9.3129)

    @Test
    fun mapsNext24HoursAndWeatherValues() {
        val base = Instant.parse("2026-12-28T00:00:00Z").epochSecond
        val response = BrightSkyResponse(
            weather = (0..35).map { index ->
                BrightSkyHour(
                    timestamp = Instant.ofEpochSecond(base + index * 3_600L).toString(),
                    windSpeed = 10.0 + index,
                    sunshine = 1_800.0,
                    temperature = 5.0,
                    icon = "partly-cloudy-day",
                    precipitation = 0.0,
                    cloudCover = 50.0
                )
            }
        )
        val currentTime = base + 12 * 3_600L + 1_800L

        val snapshot = mapper.map(response, location, currentTime)

        assertEquals(24, snapshot.hours.size)
        assertEquals(base + 12 * 3_600L, snapshot.hours.first().timestampEpochSeconds)
        assertEquals(base + 35 * 3_600L, snapshot.hours.last().timestampEpochSeconds)
        assertEquals(22.0, snapshot.hours.first().windKmh, 0.0001)
        assertEquals(30.0, snapshot.hours.first().sunshineMinutes, 0.0001)
        assertEquals(5.0, snapshot.hours.first().temperatureCelsius, 0.0001)
        assertEquals(WeatherIconKind.PARTLY_SUN, snapshot.hours.first().iconKind)
        assertEquals(location, snapshot.location)
    }

    @Test
    fun mapsWeatherIconCategories() {
        assertEquals(WeatherIconKind.RAIN, mapper.mapIcon("rain", 0.0, 100.0))
        assertEquals(WeatherIconKind.RAIN, mapper.mapIcon("cloudy", 0.2, 100.0))
        assertEquals(WeatherIconKind.CLOUDY, mapper.mapIcon("cloudy", 0.0, 100.0))
        assertEquals(WeatherIconKind.PARTLY_SUN, mapper.mapIcon("partly-cloudy-day", 0.0, 50.0))
        assertEquals(WeatherIconKind.FULL_SUN, mapper.mapIcon("clear-day", 0.0, 0.0))
    }

    @Test
    fun convertsWindBetweenKmhAndKnots() {
        assertEquals(18.0, mapper.convertWind(18.0, WindUnit.KMH), 0.0001)
        assertEquals(9.7192, mapper.convertWind(18.0, WindUnit.KN), 0.0001)
    }

    @Test
    fun convertsWindToBeaufort() {
        assertEquals(5.5, mapper.convertWind(34.0, WindUnit.BF), 0.0001)
        assertEquals(6.0, mapper.convertWind(39.0, WindUnit.BF), 0.0001)
        assertEquals(9.0, mapper.convertWind(75.0, WindUnit.BF), 0.0001)
        assertEquals(12.0, mapper.convertWind(118.0, WindUnit.BF), 0.0001)
    }
}
