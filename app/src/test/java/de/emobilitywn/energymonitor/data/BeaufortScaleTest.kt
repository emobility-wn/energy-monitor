package de.emobilitywn.energymonitor.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BeaufortScaleTest {
    @Test
    fun convertsAllBeaufortLowerBounds() {
        val expected = listOf(
            0.0 to 0,
            1.0 to 1,
            6.0 to 2,
            12.0 to 3,
            20.0 to 4,
            29.0 to 5,
            39.0 to 6,
            50.0 to 7,
            62.0 to 8,
            75.0 to 9,
            89.0 to 10,
            103.0 to 11,
            118.0 to 12
        )

        expected.forEach { (kmh, beaufort) ->
            assertEquals(beaufort, BeaufortScale.fromKmh(kmh).value)
        }
    }

    @Test
    fun handlesValuesBetweenDisplayedBoundsAndNegativeInput() {
        assertEquals(0, BeaufortScale.fromKmh(0.9).value)
        assertEquals(1, BeaufortScale.fromKmh(5.9).value)
        assertEquals(5, BeaufortScale.fromKmh(38.9).value)
        assertEquals(6, BeaufortScale.fromKmh(39.0).value)
        assertEquals(8, BeaufortScale.fromKmh(74.9).value)
        assertEquals(9, BeaufortScale.fromKmh(75.0).value)
        assertEquals(12, BeaufortScale.fromKmh(118.0).value)
        assertEquals(0, BeaufortScale.fromKmh(-1.0).value)
    }

    @Test
    fun interpolatesIntermediateBeaufortValuesFromKmh() {
        assertEquals(5.0, BeaufortScale.fractionalFromKmh(29.0), 0.0001)
        assertEquals(5, BeaufortScale.fromKmh(34.0).value)
        assertEquals(5.5, BeaufortScale.fractionalFromKmh(34.0), 0.0001)
        assertEquals(5.9, BeaufortScale.fractionalFromKmh(38.0), 0.0001)
        assertEquals(6.0, BeaufortScale.fractionalFromKmh(39.0), 0.0001)
        assertEquals(12.0, BeaufortScale.fractionalFromKmh(150.0), 0.0001)
    }

    @Test
    fun providesCompleteInfoTable() {
        assertEquals(13, BeaufortScale.levels.size)
        assertEquals("Frische Brise", BeaufortScale.levels[5].label)
        assertEquals("29–38", BeaufortScale.levels[5].kilometersPerHour)
        assertEquals("Orkan", BeaufortScale.levels[12].label)
        assertEquals("≥118", BeaufortScale.levels[12].kilometersPerHour)
    }

    @Test
    fun forecastUsesFourTotalHoursDespiteInterruption() {
        val level = BeaufortScale.dominantLevel(listOf(6.0, 6.0, 12.0, 6.0, 6.0))

        assertEquals(2, level?.value)
        assertEquals("Leichte Brise", level?.label)
    }

    @Test
    fun forecastRequiresFourTotalHours() {
        assertNull(BeaufortScale.dominantLevel(listOf(6.0, 6.0, 6.0)))
        assertNull(BeaufortScale.dominantLevel(listOf(6.0, 6.0, 12.0, 12.0)))
        assertNull(BeaufortScale.dominantLevel(emptyList()))
    }

    @Test
    fun forecastBreaksTiesByFirstOccurrence() {
        val level = BeaufortScale.dominantLevel(
            listOf(12.0, 12.0, 6.0, 6.0, 12.0, 12.0, 6.0, 6.0)
        )

        assertEquals(3, level?.value)
        assertEquals("Schwache Brise", level?.label)
    }
}
