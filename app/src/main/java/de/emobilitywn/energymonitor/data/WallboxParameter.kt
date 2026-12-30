package de.emobilitywn.energymonitor.data

data class WallboxParameter(
    val monthlyCostEur: Double = 0.0,
    val meteringFeeEurPerKwh: Double = 0.0,
    val gridFeeEurPerKwh: Double = 0.0,
    val vatPercent: Double = DEFAULT_VAT_PERCENT,
    val monthlyConsumptionKwh: Double = 0.0,
    val enabled: Boolean = true
) {
    fun netPriceEurPerKwh(): Double {
        if (monthlyConsumptionKwh <= 0.0) return 0.0
        return monthlyCostEur / monthlyConsumptionKwh +
            meteringFeeEurPerKwh +
            gridFeeEurPerKwh
    }

    fun grossPriceEurPerKwh(): Double {
        val netPrice = netPriceEurPerKwh()
        val vatAmount = netPrice * vatPercent / 100.0
        return netPrice + vatAmount
    }

    fun fixedCostCtPerKwh(): Double {
        if (!enabled) return 0.0
        return grossPriceEurPerKwh() * 100.0
    }

    fun plusFixedCosts(bookPriceCtKwh: Double): Double =
        bookPriceCtKwh + fixedCostCtPerKwh()

    companion object {
        const val DEFAULT_VAT_PERCENT = 19.0
    }
}

fun PricePoint.withFixedCosts(parameter: WallboxParameter): PricePoint =
    copy(ctKwh = parameter.plusFixedCosts(ctKwh))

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
