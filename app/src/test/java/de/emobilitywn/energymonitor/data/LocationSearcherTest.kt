package de.emobilitywn.energymonitor.data

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationSearcherTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun mapsHamburgSearchResponseToCoordinates() {
        val results = json.decodeFromString(
            ListSerializer(NominatimSearchResult.serializer()),
            """
            [
              {
                "place_id": 143145853,
                "licence": "Data © OpenStreetMap contributors, ODbL 1.0",
                "lat": "53.5501721",
                "lon": "10.0013165",
                "name": "Hamburg",
                "display_name": "Hamburg, Deutschland"
              }
            ]
            """.trimIndent()
        )

        val location = mapNominatimSearchResults(results, " Hamburg ")

        assertEquals("Hamburg", location?.name)
        assertEquals(53.5501721, location?.latitude ?: 0.0, 0.0000001)
        assertEquals(10.0013165, location?.longitude ?: 0.0, 0.0000001)
    }

    @Test
    fun encodesSpacesAndUmlautsInSearchQuery() {
        assertTrue(nominatimSearchUrl(" Frankfurt am Main ").contains("q=Frankfurt+am+Main"))
        assertTrue(nominatimSearchUrl("Köln").contains("q=K%C3%B6ln"))
    }

    @Test
    fun returnsNullWhenNoSearchResultExists() {
        assertNull(mapNominatimSearchResults(emptyList(), "Unbekannt"))
    }

    @Test
    fun rejectsInvalidSearchCoordinates() {
        val results = listOf(NominatimSearchResult(lat = "91.0", lon = "10.0"))

        assertNull(mapNominatimSearchResults(results, "Ungültig"))
    }
}
