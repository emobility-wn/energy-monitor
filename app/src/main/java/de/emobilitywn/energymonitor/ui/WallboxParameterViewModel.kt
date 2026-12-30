package de.emobilitywn.energymonitor.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import de.emobilitywn.energymonitor.data.WallboxParameter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class WallboxParameterViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = application.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )
    private val mutableParameter = MutableStateFlow(readParameter())
    val parameter: StateFlow<WallboxParameter> = mutableParameter.asStateFlow()

    fun updateParameter(parameter: WallboxParameter) {
        require(
            listOf(
                parameter.monthlyCostEur,
                parameter.meteringFeeEurPerKwh,
                parameter.gridFeeEurPerKwh,
                parameter.vatPercent,
                parameter.monthlyConsumptionKwh
            ).all { it.isFinite() && it >= 0.0 }
        ) { "Parameter müssen gültige, nichtnegative Zahlen sein." }
        preferences.edit()
            .putFloat(KEY_MONTHLY_COST, parameter.monthlyCostEur.toFloat())
            .putFloat(KEY_METERING_FEE, parameter.meteringFeeEurPerKwh.toFloat())
            .putFloat(KEY_GRID_FEE, parameter.gridFeeEurPerKwh.toFloat())
            .putFloat(KEY_VAT_PERCENT, parameter.vatPercent.toFloat())
            .putFloat(KEY_MONTHLY_CONSUMPTION, parameter.monthlyConsumptionKwh.toFloat())
            .putBoolean(KEY_ENABLED, parameter.enabled)
            .apply()
        mutableParameter.value = parameter
    }

    private fun readParameter() = WallboxParameter(
        monthlyCostEur = preferences.getFloat(KEY_MONTHLY_COST, 0.0f).toDouble(),
        meteringFeeEurPerKwh = preferences.getFloat(KEY_METERING_FEE, 0.0f).toDouble(),
        gridFeeEurPerKwh = preferences.getFloat(KEY_GRID_FEE, 0.0f).toDouble(),
        vatPercent = preferences.getFloat(
            KEY_VAT_PERCENT,
            WallboxParameter.DEFAULT_VAT_PERCENT.toFloat()
        ).toDouble(),
        monthlyConsumptionKwh = preferences.getFloat(KEY_MONTHLY_CONSUMPTION, 0.0f).toDouble(),
        enabled = preferences.getBoolean(KEY_ENABLED, true)
    )

    companion object {
        private const val PREFERENCES_NAME = "wallbox_parameters"
        private const val KEY_MONTHLY_COST = "monthly_cost_eur"
        private const val KEY_METERING_FEE = "metering_fee_eur_per_kwh"
        private const val KEY_GRID_FEE = "grid_fee_eur_per_kwh"
        private const val KEY_VAT_PERCENT = "vat_percent"
        private const val KEY_MONTHLY_CONSUMPTION = "monthly_consumption_kwh"
        private const val KEY_ENABLED = "enabled"
    }
}
