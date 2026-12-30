package de.emobilitywn.energymonitor.data

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceAnalyticsTest {
    @Test
    fun findsLowestContinuousThreeHourWindow() {
        val base = 1_000_000L
        val prices = listOf(100.0, 100.0) + (12 downTo 1).map { it.toDouble() }
        val points = prices.mapIndexed { index, price ->
            PricePoint(base + index * 900L, price)
        }

        val window = PriceAnalytics.findBestThreeHourWindow(points)

        requireNotNull(window)
        assertEquals(base + 2 * 900L, window.startEpochSeconds)
        assertEquals(base + 14 * 900L, window.endEpochSeconds)
        assertEquals(6.5, window.averageCtKwh, 0.0001)
    }

    @Test
    fun supportsNegativePrices() {
        val points = (-1 downTo -12).mapIndexed { index, price ->
            PricePoint(index * 900L, price.toDouble())
        }

        val window = PriceAnalytics.findBestThreeHourWindow(points)

        requireNotNull(window)
        assertEquals(-6.5, window.averageCtKwh, 0.0001)
    }

    @Test
    fun rejectsWindowWithGap() {
        val points = (0 until 13).map { index ->
            val timestamp = index * 900L + if (index > 6) 900L else 0L
            PricePoint(timestamp, index.toDouble())
        }

        assertNull(PriceAnalytics.findBestThreeHourWindow(points))
    }

    @Test
    fun returnsNullWhenNotEnoughData() {
        val points = (0 until 11).map {
            PricePoint(it * 900L, it.toDouble())
        }

        assertNull(PriceAnalytics.findBestThreeHourWindow(points))
    }

    @Test
    fun aggregatesQuarterHoursIntoHourlyAverages() {
        val points = (1..8).map { value ->
            PricePoint((value - 1) * 900L, value.toDouble())
        }

        val hourly = PriceAnalytics.aggregateByHour(points)

        assertEquals(2, hourly.size)
        assertEquals(0L, hourly[0].timestampEpochSeconds)
        assertEquals(2.5, hourly[0].ctKwh, 0.0001)
        assertEquals(3_600L, hourly[1].timestampEpochSeconds)
        assertEquals(6.5, hourly[1].ctKwh, 0.0001)
    }

    @Test
    fun findsCurrentQuarterHourAndHour() {
        val quarterHours = listOf(
            PricePoint(0L, 1.0),
            PricePoint(900L, 2.0),
            PricePoint(1_800L, 3.0)
        )
        val hours = listOf(
            PricePoint(0L, 1.0),
            PricePoint(3_600L, 2.0)
        )

        assertEquals(1, PriceAnalytics.findCurrentPriceIndex(quarterHours, 900L, 900L))
        assertEquals(2, PriceAnalytics.findCurrentPriceIndex(quarterHours, 1_800L, 900L))
        assertEquals(1, PriceAnalytics.findCurrentPriceIndex(hours, 3_700L, 3_600L))
    }

    @Test
    fun returnsNullWhenCurrentTimeIsOutsidePriceSeries() {
        val prices = listOf(PricePoint(0L, 1.0))

        assertNull(PriceAnalytics.findCurrentPriceIndex(prices, 10_000L, 900L))
    }

    @Test
    fun twoDaysUsesTodayAndTomorrowEvenWhenTomorrowIsIncomplete() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 28)
        val prices = completeDay(today.minusDays(1), zone) +
            completeDay(today, zone) +
            PricePoint(today.plusDays(1).atStartOfDay(zone).toInstant().epochSecond, 1.0)
        val now = today.atTime(12, 0).atZone(zone).toInstant().epochSecond

        assertFalse(PriceAnalytics.hasCompleteTomorrow(prices, now, zone))
        val range = PriceAnalytics.selectPriceRange(
            selection = PriceDaySelection.TWO_DAYS,
            currentTimeEpochSeconds = now,
            zone = zone
        )

        assertEquals(today.atStartOfDay(zone).toInstant().epochSecond, range.startEpochSeconds)
        assertEquals(today.plusDays(2).atStartOfDay(zone).toInstant().epochSecond, range.endEpochSeconds)
        assertEquals(today.plusDays(1).atStartOfDay(zone).toInstant().epochSecond, range.dividerEpochSeconds)
    }

    @Test
    fun twoDaysUsesTodayAndTomorrowWhenTomorrowIsComplete() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 28)
        val prices = completeDay(today, zone) + completeDay(today.plusDays(1), zone)
        val now = today.atTime(12, 0).atZone(zone).toInstant().epochSecond

        assertTrue(PriceAnalytics.hasCompleteTomorrow(prices, now, zone))
        val range = PriceAnalytics.selectPriceRange(
            selection = PriceDaySelection.TWO_DAYS,
            currentTimeEpochSeconds = now,
            zone = zone
        )

        assertEquals(today.atStartOfDay(zone).toInstant().epochSecond, range.startEpochSeconds)
        assertEquals(today.plusDays(2).atStartOfDay(zone).toInstant().epochSecond, range.endEpochSeconds)
        assertEquals(today.plusDays(1).atStartOfDay(zone).toInstant().epochSecond, range.dividerEpochSeconds)
    }

    @Test
    fun calculatesDynamicAxisSteps() {
        val prices = (0..9).map { value ->
            PricePoint(value * 900L, value.toDouble())
        }

        val scale = PriceAnalytics.calculatePriceAxisScale(prices)

        requireNotNull(scale)
        assertEquals(3.0, scale.step, 0.0001)
        assertEquals(listOf(0.0, 3.0, 6.0, 9.0), scale.ticks)
    }

    @Test
    fun axisScaleIncludesNegativePrices() {
        val prices = listOf(
            PricePoint(0L, -4.0),
            PricePoint(900L, 6.0)
        )

        val scale = PriceAnalytics.calculatePriceAxisScale(prices)

        requireNotNull(scale)
        assertEquals(listOf(-6.0, -3.0, 0.0, 3.0, 6.0), scale.ticks)
    }

    @Test
    fun findsFourCheapestNonOverlappingSixHourWindows() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 28)
        val dayStart = today.atStartOfDay(zone).toInstant().epochSecond
        val prices = hourlyPrices(today, zone, days = 1)
        setBlockPrice(prices, dayStart, startHour = 0, price = 1.0)
        setBlockPrice(prices, dayStart, startHour = 6, price = 2.0)
        setBlockPrice(prices, dayStart, startHour = 12, price = 3.0)
        setBlockPrice(prices, dayStart, startHour = 18, price = 4.0)
        val now = today.atTime(0, 0).atZone(zone).toInstant().epochSecond

        val windows = PriceAnalytics.findBestSixHourWindows(prices, now, zone)

        assertEquals(
            listOf(0L, 6L, 12L, 18L).map { dayStart + it * 3_600L },
            windows.map { it.startEpochSeconds }
        )
        assertEquals(listOf(1.0, 2.0, 3.0, 4.0), windows.map { it.averageCtKwh })
    }

    @Test
    fun findsSixHourWindowAcrossMidnight() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 28)
        val dayStart = today.atStartOfDay(zone).toInstant().epochSecond
        val prices = hourlyPrices(today, zone, days = 2)
        setBlockPrice(prices, dayStart, startHour = 0, price = 2.0)
        setBlockPrice(prices, dayStart, startHour = 6, price = 3.0)
        setBlockPrice(prices, dayStart, startHour = 12, price = 4.0)
        setBlockPrice(prices, dayStart, startHour = 22, price = 1.0)
        val now = today.atTime(0, 0).atZone(zone).toInstant().epochSecond

        val windows = PriceAnalytics.findBestSixHourWindows(prices, now, zone)

        assertEquals(4, windows.size)
        assertEquals(
            listOf(0L, 6L, 12L, 22L).map { dayStart + it * 3_600L },
            windows.map { it.startEpochSeconds }
        )
        val overnight = windows.last()
        assertEquals(dayStart + 28 * 3_600L, overnight.endEpochSeconds)
        assertEquals(1.0, overnight.averageCtKwh, 0.0001)
    }

    @Test
    fun keepsOngoingWindowsUntilTheirEnd() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 28)
        val dayStart = today.atStartOfDay(zone).toInstant().epochSecond
        val prices = hourlyPrices(today, zone, days = 2)
        setBlockPrice(prices, dayStart, startHour = 0, price = 1.0)
        setBlockPrice(prices, dayStart, startHour = 6, price = 3.0)
        setBlockPrice(prices, dayStart, startHour = 7, price = 2.0)
        val now = today.atTime(12, 0).atZone(zone).toInstant().epochSecond

        val windows = PriceAnalytics.findBestSixHourWindows(prices, now, zone)

        assertTrue(windows.isNotEmpty())
        assertTrue(windows.all { it.endEpochSeconds > now })
        assertTrue(windows.any { it.startEpochSeconds == dayStart + 7 * 3_600L })
        assertTrue(windows.none { it.startEpochSeconds == dayStart })
        assertTrue(windows.none { it.endEpochSeconds <= now })
    }

    @Test
    fun labelsStartDayAsTodayOrTomorrow() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 28)
        val dayStart = today.atStartOfDay(zone).toInstant().epochSecond
        val prices = hourlyPrices(today, zone, days = 2)
        setBlockPrice(prices, dayStart, startHour = 0, price = 4.0)
        setBlockPrice(prices, dayStart, startHour = 6, price = 5.0)
        setBlockPrice(prices, dayStart, startHour = 24, price = 1.0)
        setBlockPrice(prices, dayStart, startHour = 30, price = 2.0)
        setBlockPrice(prices, dayStart, startHour = 36, price = 3.0)
        val now = today.atTime(0, 0).atZone(zone).toInstant().epochSecond

        val windows = PriceAnalytics.findBestSixHourWindows(prices, now, zone)

        assertEquals(
            listOf(0L, 24L, 30L, 36L).map { dayStart + it * 3_600L },
            windows.map { it.startEpochSeconds }
        )
        assertEquals(listOf("H:", "M:", "M:", "M:"), windows.map { it.dayLabel })
    }

    @Test
    fun selectsGlobalBestCombinationInsteadOfGreedyChoice() {
        val start = 1_000_000L
        fun candidate(startHour: Long, average: Double) = PriceWindow(
            startEpochSeconds = start + startHour * 3_600L,
            endEpochSeconds = start + (startHour + 6) * 3_600L,
            averageCtKwh = average,
            dayLabel = null
        )
        val candidates = listOf(
            candidate(startHour = 4, average = 1.0),
            candidate(startHour = 0, average = 2.0),
            candidate(startHour = 6, average = 2.0),
            candidate(startHour = 10, average = 10.0),
            candidate(startHour = 12, average = 10.0)
        )

        val selected = PriceAnalytics.selectNonOverlappingWindows(candidates, windowCount = 2)

        assertEquals(
            listOf(start, start + 6 * 3_600L),
            selected.map { it.startEpochSeconds }
        )
    }

    @Test
    fun rejectsIncompleteSixHourWindows() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 28)
        val prices = hourlyPrices(today, zone, days = 1).take(5)
        val now = today.atTime(12, 0).atZone(zone).toInstant().epochSecond

        val windows = PriceAnalytics.findBestSixHourWindows(prices, now, zone)

        assertTrue(windows.isEmpty())
    }

    private fun completeDay(day: LocalDate, zone: ZoneId): List<PricePoint> {
        val start = day.atStartOfDay(zone).toInstant().epochSecond
        val end = day.plusDays(1).atStartOfDay(zone).toInstant().epochSecond
        return generateSequence(start) { it + 900L }
            .takeWhile { it < end }
            .map { PricePoint(it, 1.0) }
            .toList()
    }

    private fun hourlyPrices(
        day: LocalDate,
        zone: ZoneId,
        days: Int
    ): MutableList<PricePoint> {
        val start = day.atStartOfDay(zone).toInstant().epochSecond
        val end = day.plusDays(days.toLong()).atStartOfDay(zone).toInstant().epochSecond
        return generateSequence(start) { it + 3_600L }
            .takeWhile { it < end }
            .map { PricePoint(it, 20.0) }
            .toMutableList()
    }

    private fun setBlockPrice(
        prices: MutableList<PricePoint>,
        dayStart: Long,
        startHour: Int,
        price: Double
    ) {
        for (hour in startHour until startHour + 6) {
            val timestamp = dayStart + hour * 3_600L
            val index = prices.indexOfFirst { it.timestampEpochSeconds == timestamp }
            prices[index] = prices[index].copy(ctKwh = price)
        }
    }

    @Test
    fun averageBetweenExcludesWindowEnd() {
        val points = listOf(
            PricePoint(0L, 2.0),
            PricePoint(900L, 4.0),
            PricePoint(1_800L, 100.0)
        )

        val average = PriceAnalytics.averageBetween(points, 0L, 1_800L)

        requireNotNull(average)
        assertEquals(3.0, average, 0.0001)
    }
}
