package de.emobilitywn.energymonitor.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerAnalyticsTest {
    @Test
    fun calculatesFourDynamicAxisValues() {
        val points = (0..9).map { value ->
            PowerHistoryPoint(value * 3_600L, value.toDouble(), 0.0, 0.0)
        }

        val scale = PowerAnalytics.calculateAxisScale(points)

        requireNotNull(scale)
        assertEquals(3.0, scale.step, 0.0001)
        assertEquals(9.0, scale.maximum, 0.0001)
        assertEquals(listOf(0.0, 3.0, 6.0, 9.0), scale.ticks)
    }

    @Test
    fun axisScaleIncludesEverySeriesAndUsesRoundValues() {
        val points = listOf(
            PowerHistoryPoint(0L, 42.0, 51.0, 20.0),
            PowerHistoryPoint(3_600L, 53.6, 30.0, 10.0)
        )

        val scale = PowerAnalytics.calculateAxisScale(points)

        requireNotNull(scale)
        assertEquals(listOf(0.0, 20.0, 40.0, 60.0), scale.ticks)
        assertTrue(scale.maximum >= points.maxOf { it.loadGw })
        assertTrue(scale.maximum >= points.maxOf { it.windGw })
        assertTrue(scale.maximum >= points.maxOf { it.solarGw })
    }

    @Test
    fun handlesEmptyAndZeroHistory() {
        assertNull(PowerAnalytics.calculateAxisScale(emptyList()))

        val scale = PowerAnalytics.calculateAxisScale(
            listOf(PowerHistoryPoint(0L, 0.0, 0.0, 0.0))
        )

        requireNotNull(scale)
        assertEquals(4, scale.ticks.size)
        assertEquals(0.0, scale.ticks.first(), 0.0001)
        assertTrue(scale.maximum > 0.0)
    }
}
