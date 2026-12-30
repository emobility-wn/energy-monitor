package de.emobilitywn.energymonitor.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WallboxParameterTest {
    @Test
    fun calculatesNetAndGrossPricePerKwh() {
        val parameter = WallboxParameter(
            monthlyCostEur = 10.0,
            meteringFeeEurPerKwh = 0.05,
            gridFeeEurPerKwh = 0.03,
            vatPercent = 19.0,
            monthlyConsumptionKwh = 250.0
        )

        assertEquals(0.12, parameter.netPriceEurPerKwh(), 0.0001)
        assertEquals(0.1428, parameter.grossPriceEurPerKwh(), 0.0001)
        assertEquals(14.28, parameter.fixedCostCtPerKwh(), 0.0001)
        assertEquals(19.28, parameter.plusFixedCosts(5.0), 0.0001)
    }

    @Test
    fun appliesSameNetGrossLogicToWindowAndCurrentPrice() {
        val parameter = WallboxParameter(
            monthlyCostEur = 10.0,
            meteringFeeEurPerKwh = 0.05,
            gridFeeEurPerKwh = 0.03,
            vatPercent = 19.0,
            monthlyConsumptionKwh = 250.0
        )
        val bestWindow = PriceWindow(
            startEpochSeconds = 0L,
            endEpochSeconds = 10_800L,
            averageCtKwh = 5.0,
            dayLabel = null
        )

        assertEquals(19.28, parameter.plusFixedCosts(bestWindow.averageCtKwh), 0.0001)
        assertEquals(21.28, parameter.plusFixedCosts(7.0), 0.0001)

        val disabled = parameter.copy(enabled = false)
        assertEquals(5.0, disabled.plusFixedCosts(bestWindow.averageCtKwh), 0.0)
        assertEquals(7.0, disabled.plusFixedCosts(7.0), 0.0)
    }

    @Test
    fun appliesSurchargeToEveryChartPoint() {
        val parameter = WallboxParameter(
            monthlyCostEur = 10.0,
            meteringFeeEurPerKwh = 0.05,
            gridFeeEurPerKwh = 0.03,
            vatPercent = 19.0,
            monthlyConsumptionKwh = 250.0
        )
        val points = listOf(
            PricePoint(timestampEpochSeconds = 0L, ctKwh = 5.0),
            PricePoint(timestampEpochSeconds = 900L, ctKwh = -2.0)
        )

        val grossPoints = points.map { it.withFixedCosts(parameter) }
        val netPoints = points.map { it.withFixedCosts(parameter.copy(enabled = false)) }

        assertEquals(19.28, grossPoints[0].ctKwh, 0.0001)
        assertEquals(12.28, grossPoints[1].ctKwh, 0.0001)
        assertEquals(5.0, netPoints[0].ctKwh, 0.0)
        assertEquals(-2.0, netPoints[1].ctKwh, 0.0)
        assertEquals(points.map { it.timestampEpochSeconds }, grossPoints.map { it.timestampEpochSeconds })
    }

    @Test
    fun defaultsToNineteenPercentVatWithoutSurcharge() {
        val parameter = WallboxParameter()

        assertEquals(19.0, parameter.vatPercent, 0.0)
        assertEquals(0.0, parameter.fixedCostCtPerKwh(), 0.0)
        assertTrue(parameter.enabled)
    }

    @Test
    fun disabledParameterRetainsValuesButRemovesSurcharge() {
        val enabled = WallboxParameter(
            monthlyCostEur = 10.0,
            meteringFeeEurPerKwh = 0.05,
            gridFeeEurPerKwh = 0.03,
            vatPercent = 19.0,
            monthlyConsumptionKwh = 250.0
        )
        val disabled = enabled.copy(enabled = false)

        assertEquals(0.0, disabled.fixedCostCtPerKwh(), 0.0)
        assertEquals(5.0, disabled.plusFixedCosts(5.0), 0.0)
        assertEquals(enabled.monthlyCostEur, disabled.monthlyCostEur, 0.0)
        assertEquals(enabled.monthlyConsumptionKwh, disabled.monthlyConsumptionKwh, 0.0)
        assertEquals(14.28, disabled.copy(enabled = true).fixedCostCtPerKwh(), 0.0001)
    }

    @Test
    fun returnsZeroWithoutConsumptionOrCosts() {
        val withoutConsumption = WallboxParameter(
            monthlyCostEur = 10.0,
            meteringFeeEurPerKwh = 0.05,
            gridFeeEurPerKwh = 0.03,
            monthlyConsumptionKwh = 0.0
        )
        val withoutCosts = WallboxParameter(monthlyConsumptionKwh = 250.0)

        assertEquals(0.0, withoutConsumption.fixedCostCtPerKwh(), 0.0)
        assertEquals(0.0, withoutCosts.fixedCostCtPerKwh(), 0.0)
    }

    @Test
    fun parsesGermanDecimalsAndBlankInputs() {
        assertEquals(0.25, parseWallboxParameterInput(" 0,25 "), 0.0001)
        assertEquals(19.0, parseWallboxParameterInput("19"), 0.0001)
        assertEquals(1_000.0, parseWallboxParameterInput("1000"), 0.0001)
        assertEquals(0.0, parseWallboxParameterInput(" "), 0.0)
    }

    @Test
    fun rejectsInvalidNegativeAndNonFiniteInputs() {
        assertThrows(IllegalArgumentException::class.java) {
            parseWallboxParameterInput("abc")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parseWallboxParameterInput("-1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parseWallboxParameterInput("NaN")
        }
    }
}
