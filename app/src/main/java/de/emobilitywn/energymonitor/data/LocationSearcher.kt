package de.emobilitywn.energymonitor.data

import java.net.URLEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

interface LocationSearcher {
    suspend fun search(query: String): WeatherLocation
}

class NominatimLocationSearcher(
    private val client: HttpJsonClient = HttpJsonClient()
) : LocationSearcher {
    override suspend fun search(query: String): WeatherLocation {
        val cleanedQuery = query.trim()
        require(cleanedQuery.isNotEmpty()) { "Bitte gib einen Ortsnamen ein." }
        return withContext(Dispatchers.IO) {
            val results = try {
                client.get(
                    nominatimSearchUrl(cleanedQuery),
                    ListSerializer(NominatimSearchResult.serializer())
                )
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                throw IllegalStateException(
                    "Ortssuche ist derzeit nicht verfügbar. Bitte Internetverbindung prüfen."
                )
            }
            mapNominatimSearchResults(results, cleanedQuery)
                ?: throw IllegalStateException("Ort nicht gefunden. Bitte Schreibweise prüfen.")
        }
    }
}

@Serializable
internal data class NominatimSearchResult(
    val lat: String? = null,
    val lon: String? = null
)

internal fun nominatimSearchUrl(query: String): String {
    val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
    return "https://nominatim.openstreetmap.org/search?format=jsonv2" +
        "&q=$encodedQuery&limit=1&addressdetails=1&accept-language=de"
}

internal fun mapNominatimSearchResults(
    results: List<NominatimSearchResult>,
    query: String
): WeatherLocation? {
    val result = results.firstOrNull() ?: return null
    val latitude = result.lat?.toDoubleOrNull() ?: return null
    val longitude = result.lon?.toDoubleOrNull() ?: return null
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    return WeatherLocation(query.trim(), latitude, longitude)
}
