package de.emobilitywn.energymonitor.data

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
}
