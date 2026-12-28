package de.emobilitywn.energymonitor.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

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
        prices: List<PricePoint>,
        selection: PriceDaySelection,
        currentTimeEpochSeconds: Long,
        zone: ZoneId = ZoneId.of("Europe/Berlin")
    ): PriceRange {
        val today = Instant.ofEpochSecond(currentTimeEpochSeconds).atZone(zone).toLocalDate()
        val firstDate = when (selection) {
            PriceDaySelection.TODAY -> today
            PriceDaySelection.TOMORROW -> today.plusDays(1)
            PriceDaySelection.TWO_DAYS -> if (hasCompleteDay(prices, today.plusDays(1), zone)) {
                today
            } else {
                today.minusDays(1)
            }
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
        val step = niceStep((maximumValue - minimumValue) / 4.0)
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

    private fun inferPriceInterval(prices: List<PricePoint>): Long {
        val timestamps = prices.map { it.timestampEpochSeconds }.distinct().sorted()
        return timestamps.zipWithNext()
            .map { (first, second) -> second - first }
            .filter { it > 0 }
            .minOrNull() ?: 900L
    }

    private fun niceStep(rawStep: Double): Double {
        val magnitude = 10.0.pow(floor(log10(rawStep)))
        val fraction = rawStep / magnitude
        val niceFraction = when {
            fraction <= 1.0 -> 1.0
            fraction <= 2.0 -> 2.0
            fraction <= 3.0 -> 3.0
            fraction <= 5.0 -> 5.0
            else -> 10.0
        }
        return niceFraction * magnitude
    }
}
