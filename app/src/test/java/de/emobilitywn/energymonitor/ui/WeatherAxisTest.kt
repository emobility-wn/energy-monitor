package de.emobilitywn.energymonitor.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherAxisTest {
    @Test
    fun windScalePlacesMinimumAtBottomAndMaximumAtTop() {
        val scale = WeatherScale.of(9.3, 15.0)

        assertEquals(0f, scale.fraction(9.3), 0.0001f)
        assertEquals(1f, scale.fraction(15.0), 0.0001f)
        assertEquals(0.5f, scale.fraction(12.15), 0.0001f)
    }

    @Test
    fun sunScaleRemainsZeroBasedAndIncludesHighValues() {
        val scale = WeatherScale.dynamic(listOf(0.0, 30.0, 60.0), minimumMaximum = 9.0)

        assertEquals(0.0, scale.minimum, 0.0001)
        assertEquals(60.0, scale.maximum, 0.0001)
        assertEquals(20.0, scale.step, 0.0001)
        assertEquals(listOf(0.0, 20.0, 40.0, 60.0), scale.ticks)
        assertEquals(0f, scale.fraction(0.0), 0.0001f)
        assertEquals(0.5f, scale.fraction(30.0), 0.0001f)
        assertEquals(1f, scale.fraction(60.0), 0.0001f)
    }

    @Test
    fun sunScaleUsesNineMinuteMaximumForLowOrMissingValues() {
        val lowScale = WeatherScale.dynamic(listOf(0.0, 2.0, 5.0), minimumMaximum = 9.0)
        val emptyScale = WeatherScale.dynamic(emptyList(), minimumMaximum = 9.0)

        assertEquals(9.0, lowScale.maximum, 0.0001)
        assertEquals(9.0, emptyScale.maximum, 0.0001)
        assertEquals(3.0, lowScale.step, 0.0001)
        assertEquals(listOf(0.0, 3.0, 6.0, 9.0), lowScale.ticks)
        assertEquals(listOf(0.0, 3.0, 6.0, 9.0), emptyScale.ticks)
        assertEquals(0.5f, lowScale.fraction(4.5), 0.0001f)
    }

    @Test
    fun sunScaleRoundsMaximumUpToMultipleOfThree() {
        val scale = WeatherScale.dynamic(listOf(0.0, 17.0, 32.0), minimumMaximum = 9.0)

        assertEquals(33.0, scale.maximum, 0.0001)
        assertEquals(11.0, scale.step, 0.0001)
        assertEquals(listOf(0.0, 11.0, 22.0, 33.0), scale.ticks)
        assertTrue(scale.ticks.all { it % 1.0 == 0.0 })
        assertEquals(1f, scale.fraction(33.0), 0.0001f)
    }

    @Test
    fun constantWindValuesGetUsableScale() {
        val scale = WeatherScale.of(9.3, 9.3)

        assertTrue(scale.maximum > scale.minimum)
        assertEquals(0.5f, scale.fraction(9.3), 0.0001f)
    }

    @Test
    fun horizontalAxisUsesThreeLabelsWithoutZeroAnd24Hours() {
        assertEquals(
            listOf("06:00", "12:00", "18:00"),
            dynamicChartTimeLabels.map { it.text }
        )
        assertEquals(listOf(0.25f, 0.5f, 0.75f), dynamicChartTimeLabels.map { it.fraction })
        assertTrue(dynamicChartTimeLabels.none { it.text == "0" })
        assertTrue(dynamicChartTimeLabels.none { it.text == "24:00" })
    }
}
