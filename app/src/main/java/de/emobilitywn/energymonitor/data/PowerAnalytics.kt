package de.emobilitywn.energymonitor.data

object PowerAnalytics {
    fun calculateAxisScale(points: List<PowerHistoryPoint>): PowerAxisScale? {
        if (points.isEmpty()) return null
        val rawMaximum = points.maxOf {
            maxOf(it.loadGw, it.windGw, it.solarGw)
        }.coerceAtLeast(1.0)
        val step = niceAxisStep(rawMaximum / 3.0)
        val maximum = step * 3.0
        return PowerAxisScale(
            maximum = maximum,
            step = step,
            ticks = (0..3).map { index -> index * step }
        )
    }
}
