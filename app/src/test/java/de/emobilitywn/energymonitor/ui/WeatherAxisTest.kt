package de.emobilitywn.energymonitor.ui

import de.emobilitywn.energymonitor.data.WeatherHour
import de.emobilitywn.energymonitor.data.WeatherIconKind
import java.time.Instant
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
        val scale = WeatherScale.dynamic(listOf(0.0, 30.0, 60.0))

        assertEquals(0.0, scale.minimum, 0.0001)
        assertEquals(60.0, scale.maximum, 0.0001)
        assertEquals(20.0, scale.step, 0.0001)
        assertEquals(listOf(0.0, 20.0, 40.0, 60.0), scale.ticks)
        assertEquals(0f, scale.fraction(0.0), 0.0001f)
        assertEquals(0.5f, scale.fraction(30.0), 0.0001f)
        assertEquals(1f, scale.fraction(60.0), 0.0001f)
    }

    @Test
    fun sunScaleRoundsLowValuesWithoutFixedMinimum() {
        val lowScale = WeatherScale.dynamic(listOf(0.0, 2.0, 5.0))
        val emptyScale = WeatherScale.dynamic(emptyList())

        assertEquals(6.0, lowScale.maximum, 0.0001)
        assertEquals(3.0, emptyScale.maximum, 0.0001)
        assertEquals(2.0, lowScale.step, 0.0001)
        assertEquals(listOf(0.0, 2.0, 4.0, 6.0), lowScale.ticks)
        assertEquals(listOf(0.0, 1.0, 2.0, 3.0), emptyScale.ticks)
        assertEquals(0.5f, lowScale.fraction(3.0), 0.0001f)
    }

    @Test
    fun sunScaleRoundsMaximumUpToMultipleOfThree() {
        val scale = WeatherScale.dynamic(listOf(0.0, 17.0, 32.0))

        assertEquals(33.0, scale.maximum, 0.0001)
        assertEquals(11.0, scale.step, 0.0001)
        assertEquals(listOf(0.0, 11.0, 22.0, 33.0), scale.ticks)
        assertTrue(scale.ticks.all { it % 1.0 == 0.0 })
        assertEquals(1f, scale.fraction(33.0), 0.0001f)
    }

    @Test
    fun sunScaleKeepsExactThreeMinuteMaximumAndHandlesZero() {
        val exactScale = WeatherScale.dynamic(listOf(0.0, 3.0, 6.0))
        val zeroScale = WeatherScale.dynamic(listOf(0.0, 0.0))

        assertEquals(6.0, exactScale.maximum, 0.0001)
        assertEquals(listOf(0.0, 2.0, 4.0, 6.0), exactScale.ticks)
        assertEquals(3.0, zeroScale.maximum, 0.0001)
        assertEquals(listOf(0.0, 1.0, 2.0, 3.0), zeroScale.ticks)
    }

    @Test
    fun constantWindValuesGetUsableScale() {
        val scale = WeatherScale.of(9.3, 9.3)

        assertTrue(scale.maximum > scale.minimum)
        assertEquals(0.5f, scale.fraction(9.3), 0.0001f)
    }

    @Test
    fun weatherTimeLabelsStartAtFirstDeliveredHour() {
        val base = Instant.parse("2026-01-15T12:00:00Z").epochSecond
        val hours = (0..23).map { index ->
            WeatherHour(
                timestampEpochSeconds = base + index * 3_600L,
                windKmh = 0.0,
                sunshineMinutes = 0.0,
                temperatureCelsius = 0.0,
                iconKind = WeatherIconKind.FULL_SUN
            )
        }

        val labels = weatherChartTimeLabels(hours)

        assertEquals(listOf("13:00", "19:00", "01:00", "07:00"), labels.map { it.text })
        val barInset = (1f - WeatherBarWidthFraction) / 2f
        assertEquals(
            listOf(0, 6, 12, 18).map { (it + barInset) / 24 },
            labels.map { it.fraction }
        )
        assertTrue(labels.all { it.leftAligned })
        assertTrue(weatherChartTimeLabels(emptyList()).isEmpty())
    }

    @Test
    fun horizontalAxisUsesThreeLabelsWithoutZeroAnd24Hours() {
        assertEquals(
            listOf("06:00", "12:00", "18:00"),
            dynamicChartTimeLabels.map { it.text }
        )
        assertEquals(listOf(0.25f, 0.5f, 0.75f), dynamicChartTimeLabels.map { it.fraction })
        assertTrue(dynamicChartTimeLabels.none { it.leftAligned })
        assertTrue(dynamicChartTimeLabels.none { it.text == "0" })
        assertTrue(dynamicChartTimeLabels.none { it.text == "24:00" })
    }
}
