package de.emobilitywn.energymonitor.ui

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {
    @Test
    fun formatsWeatherHoursWithoutMinutes() {
        val timestamp = Instant.parse("2026-12-28T12:30:00Z").epochSecond

        assertEquals("13 Uhr", formatHour(timestamp))
    }
}
