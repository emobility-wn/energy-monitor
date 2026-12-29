package de.emobilitywn.energymonitor.ui

internal data class WeatherScale(
    val minimum: Double,
    val maximum: Double
) {
    fun fraction(value: Double): Float {
        val range = maximum - minimum
        if (range <= 0.0) return 0f
        return ((value - minimum) / range).toFloat().coerceIn(0f, 1f)
    }

    companion object {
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
