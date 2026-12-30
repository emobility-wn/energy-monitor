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
                parameter.meteringDailyCostEur,
                parameter.gridDailyCostEur,
                parameter.vatPercent,
                parameter.monthlyConsumptionKwh
            ).all { it.isFinite() && it >= 0.0 }
        ) { "Parameter müssen gültige, nichtnegative Zahlen sein." }
        preferences.edit()
            .putFloat(KEY_MONTHLY_COST, parameter.monthlyCostEur.toFloat())
            .putFloat(KEY_METERING_DAILY_COST, parameter.meteringDailyCostEur.toFloat())
            .putFloat(KEY_GRID_DAILY_COST, parameter.gridDailyCostEur.toFloat())
            .putFloat(KEY_VAT_PERCENT, parameter.vatPercent.toFloat())
            .putFloat(KEY_MONTHLY_CONSUMPTION, parameter.monthlyConsumptionKwh.toFloat())
            .putBoolean(KEY_ENABLED, parameter.enabled)
            .apply()
        mutableParameter.value = parameter
    }

    private fun readParameter() = WallboxParameter(
        monthlyCostEur = preferences.getFloat(KEY_MONTHLY_COST, 0.0f).toDouble(),
        meteringDailyCostEur = preferences.getFloat(KEY_METERING_DAILY_COST, 0.0f).toDouble(),
        gridDailyCostEur = preferences.getFloat(KEY_GRID_DAILY_COST, 0.0f).toDouble(),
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
        private const val KEY_METERING_DAILY_COST = "metering_daily_cost_eur"
        private const val KEY_GRID_DAILY_COST = "grid_daily_cost_eur"
        private const val KEY_VAT_PERCENT = "vat_percent"
        private const val KEY_MONTHLY_CONSUMPTION = "monthly_consumption_kwh"
        private const val KEY_ENABLED = "enabled"
    }
}
