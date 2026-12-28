package de.emobilitywn.energymonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import de.emobilitywn.energymonitor.ui.EnergyMonitorApp
import de.emobilitywn.energymonitor.ui.EnergyTheme
import de.emobilitywn.energymonitor.ui.EnergyViewModel
import de.emobilitywn.energymonitor.ui.WeatherViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val systemDarkTheme = isSystemInDarkTheme()
            var themeOverride by rememberSaveable { mutableStateOf(-1) }
            val darkTheme = when (themeOverride) {
                0 -> false
                1 -> true
                else -> systemDarkTheme
            }
            EnergyTheme(darkTheme = darkTheme) {
                val viewModel: EnergyViewModel = viewModel(
                    factory = EnergyViewModel.Factory
                )
                val weatherViewModel: WeatherViewModel = viewModel()
                EnergyMonitorApp(
                    viewModel = viewModel,
                    weatherViewModel = weatherViewModel,
                    darkTheme = darkTheme,
                    onToggleTheme = { themeOverride = if (darkTheme) 0 else 1 }
                )
            }
        }
    }
}
