package de.emobilitywn.energymonitor.data

data class WallboxParameter(
    val monthlyCostEur: Double = 0.0,
    val meteringDailyCostEur: Double = 0.0,
    val gridDailyCostEur: Double = 0.0,
    val vatPercent: Double = DEFAULT_VAT_PERCENT,
    val monthlyConsumptionKwh: Double = 0.0,
    val enabled: Boolean = true
) {
    fun fixedCostCtPerKwh(): Double {
        if (!enabled || monthlyConsumptionKwh <= 0.0) return 0.0
        val monthlyNetEur = monthlyCostEur + DAYS_PER_MONTH *
            (meteringDailyCostEur + gridDailyCostEur)
        val monthlyGrossEur = monthlyNetEur * (1.0 + vatPercent / 100.0)
        return monthlyGrossEur / monthlyConsumptionKwh * 100.0
    }

    fun plusFixedCosts(bookPriceCtKwh: Double): Double =
        bookPriceCtKwh + fixedCostCtPerKwh()

    companion object {
        const val DEFAULT_VAT_PERCENT = 19.0
        private const val DAYS_PER_MONTH = 30.0
    }
}

internal fun parseWallboxParameterInput(input: String): Double {
    val cleaned = input.trim()
    if (cleaned.isEmpty()) return 0.0
    val value = cleaned.replace(',', '.').toDoubleOrNull()
        ?: throw IllegalArgumentException("Bitte gib gültige Zahlen ein.")
    require(value.isFinite() && value >= 0.0) {
        "Bitte gib gültige, nichtnegative Zahlen ein."
    }
    return value
}
