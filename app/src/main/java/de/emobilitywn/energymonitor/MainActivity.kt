package de.emobilitywn.energymonitor

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import de.emobilitywn.energymonitor.ui.EnergyMonitorApp
import de.emobilitywn.energymonitor.ui.EnergyTheme
import de.emobilitywn.energymonitor.ui.EnergyViewModel
import de.emobilitywn.energymonitor.ui.WallboxParameterViewModel
import de.emobilitywn.energymonitor.ui.WeatherViewModel

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION
)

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
                val wallboxParameterViewModel: WallboxParameterViewModel = viewModel()
                val locationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { grants ->
                    if (grants.any { it.value }) {
                        weatherViewModel.detectLocation()
                    } else {
                        weatherViewModel.onLocationPermissionDenied()
                    }
                }
                EnergyMonitorApp(
                    viewModel = viewModel,
                    weatherViewModel = weatherViewModel,
                    wallboxParameterViewModel = wallboxParameterViewModel,
                    darkTheme = darkTheme,
                    onToggleTheme = { themeOverride = if (darkTheme) 0 else 1 },
                    onDetectLocation = { locationPermissionLauncher.launch(LOCATION_PERMISSIONS) }
                )
            }
        }
    }
}
