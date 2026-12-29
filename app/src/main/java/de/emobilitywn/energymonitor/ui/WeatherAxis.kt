package de.emobilitywn.energymonitor.ui

import de.emobilitywn.energymonitor.data.niceAxisStep

internal data class WeatherScale(
    val minimum: Double,
    val maximum: Double,
    val step: Double = maximum - minimum,
    val ticks: List<Double> = emptyList()
) {
    fun fraction(value: Double): Float {
        val range = maximum - minimum
        if (range <= 0.0) return 0f
        return ((value - minimum) / range).toFloat().coerceIn(0f, 1f)
    }

    companion object {
        fun dynamic(values: List<Double>, minimumMaximum: Double): WeatherScale {
            val minimum = minimumMaximum.coerceAtLeast(0.1)
            val rawMaximum = values.maxOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val maximum = if (rawMaximum <= minimum) {
                minimum
            } else {
                maxOf(minimum, niceAxisStep(rawMaximum / 3.0) * 3.0)
            }
            val step = maximum / 3.0
            return WeatherScale(
                minimum = 0.0,
                maximum = maximum,
                step = step,
                ticks = (0..3).map { index -> index * step }
            )
        }

        fun of(minimum: Double, maximum: Double): WeatherScale {
            val safeMinimum = minimum.coerceAtLeast(0.0)
            if (maximum > safeMinimum) {
                return WeatherScale(safeMinimum, maximum)
            }
            val padding = maxOf(0.5, safeMinimum * 0.05)
            return WeatherScale(
                (safeMinimum - padding).coerceAtLeast(0.0),
                safeMinimum + padding
            )
        }
    }
}
