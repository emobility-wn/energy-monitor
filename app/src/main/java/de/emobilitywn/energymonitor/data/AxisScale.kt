package de.emobilitywn.energymonitor.data

import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

internal fun niceAxisStep(rawStep: Double): Double {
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
