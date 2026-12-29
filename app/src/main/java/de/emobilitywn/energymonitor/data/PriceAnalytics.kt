package de.emobilitywn.energymonitor.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

object PriceAnalytics {
    fun findBestThreeHourWindow(
        prices: List<PricePoint>,
        intervalSeconds: Long = 900
    ): PriceWindow? {
        require(intervalSeconds > 0)
        val windowSize = (3 * 60 * 60 / intervalSeconds).toInt()
        if (windowSize == 0) return null

        val sorted = prices.sortedBy { it.timestampEpochSeconds }
        if (sorted.size < windowSize) return null

        var best: PriceWindow? = null
        var sum = 0.0
        for (end in sorted.indices) {
            sum += sorted[end].ctKwh
            if (end >= windowSize) {
                sum -= sorted[end - windowSize].ctKwh
            }
            if (end < windowSize - 1) continue

            val start = end - windowSize + 1
            val continuous = (start until end).all { index ->
                sorted[index + 1].timestampEpochSeconds -
                    sorted[index].timestampEpochSeconds == intervalSeconds
            }
            if (!continuous) continue

            val average = sum / windowSize
            val currentBest = best
            if (currentBest == null || average < currentBest.averageCtKwh) {
                best = PriceWindow(
                    startEpochSeconds = sorted[start].timestampEpochSeconds,
                    endEpochSeconds = sorted[end].timestampEpochSeconds + intervalSeconds,
                    averageCtKwh = average,
                    dayLabel = null
                )
            }
        }
        return best
    }

    fun findBestSixHourWindows(
        prices: List<PricePoint>,
        currentTimeEpochSeconds: Long,
        zone: ZoneId = ZoneId.of("Europe/Berlin"),
        windowCount: Int = 4
    ): List<PriceWindow> {
        require(windowCount > 0)
        val today = Instant.ofEpochSecond(currentTimeEpochSeconds).atZone(zone).toLocalDate()
        val rangeStart = today.atStartOfDay(zone).toInstant().epochSecond
        val rangeEnd = today.plusDays(2).atStartOfDay(zone).toInstant().epochSecond
        val earliestStart = currentTimeEpochSeconds - MAX_STARTED_AGO_SECONDS
        val boundedPrices = prices.filter {
            it.timestampEpochSeconds >= rangeStart && it.timestampEpochSeconds < rangeEnd
        }.sortedBy { it.timestampEpochSeconds }
        val interval = inferPriceInterval(boundedPrices)
        if (interval <= 0 || SIX_HOURS_SECONDS % interval != 0L) return emptyList()
        val pointsPerWindow = SIX_HOURS_SECONDS / interval
        if (pointsPerWindow <= 0 || pointsPerWindow > 10_000) return emptyList()

        val candidates = boundedPrices.map { it.timestampEpochSeconds }
            .distinct()
            .filter { timestamp ->
                val localTime = Instant.ofEpochSecond(timestamp).atZone(zone)
                timestamp >= rangeStart &&
                    timestamp >= earliestStart &&
                    timestamp + SIX_HOURS_SECONDS <= rangeEnd &&
                    localTime.minute == 0 &&
                    localTime.second == 0
            }
            .sorted()
            .mapNotNull { start ->
                completePriceWindow(boundedPrices, start, interval, pointsPerWindow)
            }
        return selectNonOverlappingWindows(candidates, windowCount).map { window ->
            val startDay = Instant.ofEpochSecond(window.startEpochSeconds)
                .atZone(zone)
                .toLocalDate()
            val dayLabel = when (startDay) {
                today -> "H:"
                today.plusDays(1) -> "M:"
                else -> null
            }
            window.copy(dayLabel = dayLabel)
        }
    }

    fun aggregateByHour(prices: List<PricePoint>): List<PricePoint> {
        return prices.sortedBy { it.timestampEpochSeconds }
            .groupBy { point ->
                Math.floorDiv(point.timestampEpochSeconds, 3_600L) * 3_600L
            }
            .toSortedMap()
            .map { (hourStart, hourPrices) ->
                PricePoint(
                    timestampEpochSeconds = hourStart,
                    ctKwh = hourPrices.sumOf { it.ctKwh } / hourPrices.size
                )
            }
    }

    fun selectPriceRange(
        selection: PriceDaySelection,
        currentTimeEpochSeconds: Long,
        zone: ZoneId = ZoneId.of("Europe/Berlin")
    ): PriceRange {
        val today = Instant.ofEpochSecond(currentTimeEpochSeconds).atZone(zone).toLocalDate()
        val firstDate = when (selection) {
            PriceDaySelection.TODAY -> today
            PriceDaySelection.TOMORROW -> today.plusDays(1)
            PriceDaySelection.TWO_DAYS -> today
        }
        val start = firstDate.atStartOfDay(zone).toInstant().epochSecond
        val divider = if (selection == PriceDaySelection.TWO_DAYS) {
            firstDate.plusDays(1).atStartOfDay(zone).toInstant().epochSecond
        } else {
            null
        }
        val endDate = when (selection) {
            PriceDaySelection.TWO_DAYS -> firstDate.plusDays(2)
            else -> firstDate.plusDays(1)
        }
        return PriceRange(
            startEpochSeconds = start,
            endEpochSeconds = endDate.atStartOfDay(zone).toInstant().epochSecond,
            dividerEpochSeconds = divider
        )
    }

    fun hasCompleteTomorrow(
        prices: List<PricePoint>,
        currentTimeEpochSeconds: Long,
        zone: ZoneId = ZoneId.of("Europe/Berlin")
    ): Boolean {
        val tomorrow = Instant.ofEpochSecond(currentTimeEpochSeconds)
            .atZone(zone)
            .toLocalDate()
            .plusDays(1)
        return hasCompleteDay(prices, tomorrow, zone)
    }

    fun hasCompleteDay(
        prices: List<PricePoint>,
        day: LocalDate,
        zone: ZoneId = ZoneId.of("Europe/Berlin")
    ): Boolean {
        val start = day.atStartOfDay(zone).toInstant().epochSecond
        val end = day.plusDays(1).atStartOfDay(zone).toInstant().epochSecond
        val interval = inferPriceInterval(prices)
        val expectedPoints = (end - start) / interval
        if (expectedPoints <= 0 || expectedPoints > 10_000) return false

        val timestamps = prices.filter {
            it.timestampEpochSeconds >= start && it.timestampEpochSeconds < end
        }.map { it.timestampEpochSeconds }.toSet()
        if (timestamps.size < expectedPoints) return false

        var timestamp = start
        repeat(expectedPoints.toInt()) {
            if (!timestamps.contains(timestamp)) return false
            timestamp += interval
        }
        return true
    }

    fun calculatePriceAxisScale(prices: List<PricePoint>): PriceAxisScale? {
        if (prices.isEmpty()) return null
        val rawMinimum = prices.minOf { it.ctKwh }
        val rawMaximum = prices.maxOf { it.ctKwh }
        if (abs(rawMaximum - rawMinimum) < 1e-9) {
            val minimum = rawMinimum - 0.5
            val maximum = rawMaximum + 0.5
            return PriceAxisScale(
                minimum = minimum,
                maximum = maximum,
                step = 0.5,
                ticks = listOf(minimum, rawMinimum, maximum).distinct()
            )
        }

        val minimumValue = minOf(0.0, rawMinimum)
        val maximumValue = maxOf(0.0, rawMaximum)
        val step = niceAxisStep((maximumValue - minimumValue) / 4.0)
        val minimum = floor(minimumValue / step) * step
        val maximum = ceil(maximumValue / step) * step
        val intervals = ((maximum - minimum) / step).toInt()
        val ticks = (0..intervals).map { index ->
            val value = minimum + index * step
            if (abs(value) < 1e-9) 0.0 else value
        }
        return PriceAxisScale(minimum, maximum, step, ticks)
    }

    fun findCurrentPriceIndex(
        prices: List<PricePoint>,
        currentTimeEpochSeconds: Long,
        intervalSeconds: Long
    ): Int? {
        require(intervalSeconds > 0)
        return prices.indexOfFirst { point ->
            point.timestampEpochSeconds <= currentTimeEpochSeconds &&
                currentTimeEpochSeconds < point.timestampEpochSeconds + intervalSeconds
        }.takeIf { it >= 0 }
    }

    fun averageBetween(
        prices: List<PricePoint>,
        startEpochSeconds: Long,
        endEpochSeconds: Long
    ): Double? {
        val values = prices.filter {
            it.timestampEpochSeconds >= startEpochSeconds &&
                it.timestampEpochSeconds < endEpochSeconds
        }
        if (values.isEmpty()) return null
        return values.sumOf { it.ctKwh } / values.size
    }

    private fun completePriceWindow(
        prices: List<PricePoint>,
        startEpochSeconds: Long,
        intervalSeconds: Long,
        pointsPerWindow: Long
    ): PriceWindow? {
        val endEpochSeconds = startEpochSeconds + SIX_HOURS_SECONDS
        val windowPrices = prices.filter {
            it.timestampEpochSeconds >= startEpochSeconds &&
                it.timestampEpochSeconds < endEpochSeconds
        }
        if (windowPrices.size.toLong() != pointsPerWindow) return null
        var expectedTimestamp = startEpochSeconds
        var sum = 0.0
        windowPrices.forEach { point ->
            if (point.timestampEpochSeconds != expectedTimestamp) return null
            sum += point.ctKwh
            expectedTimestamp += intervalSeconds
        }
        return PriceWindow(
            startEpochSeconds = startEpochSeconds,
            endEpochSeconds = endEpochSeconds,
            averageCtKwh = sum / windowPrices.size,
            dayLabel = null
        )
    }

    internal fun selectNonOverlappingWindows(
        candidates: List<PriceWindow>,
        windowCount: Int
    ): List<PriceWindow> {
        if (candidates.isEmpty()) return emptyList()
        val sorted = candidates.sortedBy { it.endEpochSeconds }
        val previousCounts = IntArray(sorted.size)
        sorted.indices.forEach { index ->
            var low = 0
            var high = index - 1
            var count = 0
            while (low <= high) {
                val middle = (low + high) / 2
                if (sorted[middle].endEpochSeconds <= sorted[index].startEpochSeconds) {
                    count = middle + 1
                    low = middle + 1
                } else {
                    high = middle - 1
                }
            }
            previousCounts[index] = count
        }

        val selections = Array(sorted.size + 1) {
            arrayOfNulls<WindowSelection>(windowCount + 1)
        }
        for (index in 0..sorted.size) {
            selections[index][0] = WindowSelection(0.0, emptyList())
        }
        for (index in 1..sorted.size) {
            val candidate = sorted[index - 1]
            for (count in 1..windowCount) {
                val skip = selections[index - 1][count]
                val previous = selections[previousCounts[index - 1]][count - 1]
                val take = previous?.let {
                    WindowSelection(
                        totalAverage = it.totalAverage + candidate.averageCtKwh,
                        windows = it.windows + candidate
                    )
                }
                selections[index][count] = when {
                    skip == null -> take
                    take == null -> skip
                    take.totalAverage < skip.totalAverage -> take
                    else -> skip
                }
            }
        }
        for (count in windowCount downTo 1) {
            val selection = selections[sorted.size][count]
            if (selection != null) {
                return selection.windows.sortedBy { it.startEpochSeconds }
            }
        }
        return emptyList()
    }

    private data class WindowSelection(
        val totalAverage: Double,
        val windows: List<PriceWindow>
    )

    private const val SIX_HOURS_SECONDS = 21_600L
    private const val MAX_STARTED_AGO_SECONDS = 3_600L

    private fun inferPriceInterval(prices: List<PricePoint>): Long {
        val timestamps = prices.map { it.timestampEpochSeconds }.distinct().sorted()
        return timestamps.zipWithNext()
            .map { (first, second) -> second - first }
            .filter { it > 0 }
            .minOrNull() ?: 900L
    }
}
