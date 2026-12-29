package de.emobilitywn.energymonitor.data

import org.junit.Assert.assertEquals
import org.junit.Test

class LocationDetectorTest {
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
}
