package de.emobilitywn.energymonitor.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationDetectorTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun prefersLocalityForDetectedLocationName() {
        assertEquals(
            "Waiblingen",
            locationName("Waiblingen", "Rems-Murr-Kreis", "Baden-Württemberg", "Bahnhof")
        )
    }

    @Test
    fun usesRegionalFallbacksForDetectedLocationName() {
        assertEquals(
            "Rems-Murr-Kreis",
            locationName(null, "Rems-Murr-Kreis", "Baden-Württemberg", null)
        )
    }

    @Test
    fun usesGenericNameWhenAddressIsUnavailable() {
        assertEquals("Aktueller Standort", locationName(null, " ", null, null))
    }

    @Test
    fun mapsNominatimTownFromReverseGeocodingResponse() {
        val response = json.decodeFromString(
            NominatimReverseResponse.serializer(),
            """
            {
              "licence": "Data © OpenStreetMap contributors, ODbL 1.0",
              "name": "Waiblingen",
              "address": {
                "town": "Waiblingen",
                "county": "Rems-Murr-Kreis",
                "state": "Baden-Württemberg",
                "country": "Deutschland"
              }
            }
            """.trimIndent()
        )

        assertEquals("Waiblingen", mapNominatimResponse(response))
    }

    @Test
    fun prefersNominatimLocalityOverRegion() {
        val response = NominatimReverseResponse(
            address = NominatimAddress(
                village = "Neustadt",
                county = "Rems-Murr-Kreis",
                state = "Baden-Württemberg"
            )
        )

        assertEquals("Neustadt", mapNominatimResponse(response))
    }

    @Test
    fun usesNominatimNameWhenAddressIsUnavailable() {
        val response = NominatimReverseResponse(name = " Waiblingen ")

        assertEquals("Waiblingen", mapNominatimResponse(response))
        assertNull(mapNominatimResponse(NominatimReverseResponse(name = " ")))
    }

    @Test
    fun buildsGermanNominatimReverseRequest() {
        val url = nominatimReverseUrl(48.8269, 9.3129)

        assertTrue(url.startsWith("https://nominatim.openstreetmap.org/reverse?"))
        assertTrue(url.contains("lat=48.8269&lon=9.3129"))
        assertTrue(url.contains("accept-language=de"))
    }
}
