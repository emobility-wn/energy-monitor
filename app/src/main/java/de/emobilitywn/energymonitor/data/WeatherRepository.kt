package de.emobilitywn.energymonitor.data

import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface WeatherRepository {
    suspend fun loadForecast(location: WeatherLocation): WeatherSnapshot
}

class BrightSkyWeatherRepository(
    private val client: HttpJsonClient,
    private val mapper: WeatherMapper = WeatherMapper()
) : WeatherRepository {
    override suspend fun loadForecast(location: WeatherLocation): WeatherSnapshot =
        withContext(Dispatchers.IO) {
            val today = LocalDate.now(ZoneId.of("Europe/Berlin"))
            val url = "$BASE_URL?lat=${location.latitude}&lon=${location.longitude}" +
                "&date=$today&last_date=${today.plusDays(2)}"
            val response = client.get(url, BrightSkyResponse.serializer())
            mapper.map(response, location, System.currentTimeMillis() / 1_000L)
        }

    private companion object {
        const val BASE_URL = "https://api.brightsky.dev/weather"
    }
}
