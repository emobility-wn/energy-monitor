package de.emobilitywn.energymonitor.data

data class EnergySnapshot(
    val frequency: FrequencySnapshot?,
    val loadGw: Double?,
    val generationGw: Double?,
    val renewableShareGenerationPct: Double?,
    val renewableShareLoadPct: Double?,
    val co2GPerKwh: Double?,
    val currentPriceCtKwh: Double?,
    val mix: List<MixSource>,
    val powerHistory: List<PowerHistoryPoint>,
    val prices: List<PricePoint>,
    val bestWindow: PriceWindow?,
    val updatedAtEpochSeconds: Long?,
    val powerUpdatedAtEpochSeconds: Long?,
    val sourceNote: String,
    val isPowerStale: Boolean
)

data class FrequencySnapshot(
    val hz: Double,
    val timestampEpochSeconds: Long,
    val isStale: Boolean,
    val recent: List<FrequencyPoint>,
    val fcrMw: Double?,
    val rocofMhzPerSecond: Double?
)

data class FrequencyPoint(
    val timestampEpochSeconds: Long,
    val hz: Double
)

data class MixSource(
    val key: String,
    val label: String,
    val powerGw: Double
)

data class PowerHistoryPoint(
    val timestampEpochSeconds: Long,
    val loadGw: Double,
    val windGw: Double,
    val solarGw: Double
)

data class PowerAxisScale(
    val maximum: Double,
    val step: Double,
    val ticks: List<Double>
)

data class PricePoint(
    val timestampEpochSeconds: Long,
    val ctKwh: Double
)

data class PriceWindow(
    val startEpochSeconds: Long,
    val endEpochSeconds: Long,
    val averageCtKwh: Double,
    val dayLabel: String?
)

enum class PriceDaySelection {
    TODAY,
    TOMORROW,
    TWO_DAYS
}

data class PriceRange(
    val startEpochSeconds: Long,
    val endEpochSeconds: Long,
    val dividerEpochSeconds: Long? = null
)

data class PriceAxisScale(
    val minimum: Double,
    val maximum: Double,
    val step: Double,
    val ticks: List<Double>
)
