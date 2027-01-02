package de.emobilitywn.energymonitor.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.emobilitywn.energymonitor.data.AndroidLocationDetector
import de.emobilitywn.energymonitor.data.BrightSkyWeatherRepository
import de.emobilitywn.energymonitor.data.HttpJsonClient
import de.emobilitywn.energymonitor.data.LocationDetector
import de.emobilitywn.energymonitor.data.LocationSearcher
import de.emobilitywn.energymonitor.data.NominatimLocationSearcher
import de.emobilitywn.energymonitor.data.WeatherHour
import de.emobilitywn.energymonitor.data.WeatherLocation
import de.emobilitywn.energymonitor.data.WeatherRepository
import de.emobilitywn.energymonitor.data.WindUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WeatherUiState(
    val location: WeatherLocation,
    val hours: List<WeatherHour> = emptyList(),
    val windUnit: WindUnit = WindUnit.KMH,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val isDetectingLocation: Boolean = false,
    val isGeocodingLocation: Boolean = false,
    val geocodedLocation: WeatherLocation? = null,
    val locationError: String? = null
)

class WeatherViewModel(
    application: Application,
    private val repository: WeatherRepository,
    private val locationDetector: LocationDetector = AndroidLocationDetector(application),
    private val locationSearcher: LocationSearcher = NominatimLocationSearcher()
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application,
        BrightSkyWeatherRepository(HttpJsonClient()),
        AndroidLocationDetector(application),
        NominatimLocationSearcher()
    )

    private val preferences = application.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val mutableState = MutableStateFlow(
        WeatherUiState(
            location = readLocation(),
            windUnit = readWindUnit(),
            isLoading = true
        )
    )
    val uiState: StateFlow<WeatherUiState> = mutableState.asStateFlow()
    private val _detectedLocations = MutableSharedFlow<WeatherLocation>()
    val detectedLocations: SharedFlow<WeatherLocation> = _detectedLocations.asSharedFlow()
    private var refreshJob: Job? = null
    private var locationJob: Job? = null
    private var geocodingJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            mutableState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val snapshot = repository.loadForecast(mutableState.value.location)
                mutableState.update {
                    it.copy(
                        hours = snapshot.hours,
                        isLoading = false,
                        errorMessage = null
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Wetterdaten konnten nicht geladen werden. Bitte erneut versuchen."
                    )
                }
            }
        }
    }

    fun detectLocation() {
        if (mutableState.value.isDetectingLocation || mutableState.value.isGeocodingLocation) return
        locationJob?.cancel()
        geocodingJob?.cancel()
        locationJob = viewModelScope.launch {
            mutableState.update {
                it.copy(
                    isDetectingLocation = true,
                    isGeocodingLocation = false,
                    geocodedLocation = null,
                    locationError = null
                )
            }
            try {
                val location = locationDetector.detect()
                storeLocation(location)
                refresh()
                _detectedLocations.tryEmit(location)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableState.update {
                    it.copy(
                        isDetectingLocation = false,
                        locationError = error.message
                            ?: "Standort konnte nicht ermittelt werden. Bitte versuche es erneut."
                    )
                }
            }
        }
    }

    fun geocodeLocation(name: String) {
        if (mutableState.value.isDetectingLocation || mutableState.value.isGeocodingLocation) return
        val cleanedName = name.trim()
        if (cleanedName.isEmpty()) {
            mutableState.update {
                it.copy(geocodedLocation = null, locationError = "Bitte gib einen Ortsnamen ein.")
            }
            return
        }
        locationJob?.cancel()
        geocodingJob?.cancel()
        geocodingJob = viewModelScope.launch {
            mutableState.update {
                it.copy(
                    isDetectingLocation = false,
                    isGeocodingLocation = true,
                    geocodedLocation = null,
                    locationError = null
                )
            }
            try {
                val location = locationSearcher.search(cleanedName)
                mutableState.update {
                    it.copy(
                        isGeocodingLocation = false,
                        geocodedLocation = location,
                        locationError = null
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableState.update {
                    it.copy(
                        isGeocodingLocation = false,
                        geocodedLocation = null,
                        locationError = error.message
                            ?: "Ort konnte nicht gefunden werden. Bitte versuche es erneut."
                    )
                }
            }
        }
    }

    fun onGeocodedLocationHandled() {
        mutableState.update { it.copy(geocodedLocation = null) }
    }

    fun cancelGeocoding() {
        geocodingJob?.cancel()
        mutableState.update {
            it.copy(
                isGeocodingLocation = false,
                geocodedLocation = null,
                locationError = null
            )
        }
    }

    fun onLocationPermissionDenied() {
        locationJob?.cancel()
        mutableState.update {
            it.copy(
                isDetectingLocation = false,
                locationError = "Standortberechtigung wurde nicht erteilt."
            )
        }
    }

    fun updateLocation(name: String, latitude: Double, longitude: Double) {
        val cleanedName = name.trim()
        require(cleanedName.isNotEmpty()) { "Ortsname fehlt" }
        require(latitude in -90.0..90.0) { "Ungültiger Breitengrad" }
        require(longitude in -180.0..180.0) { "Ungültiger Längengrad" }
        locationJob?.cancel()
        geocodingJob?.cancel()
        storeLocation(WeatherLocation(cleanedName, latitude, longitude))
        refresh()
    }

    fun setWindUnit(unit: WindUnit) {
        preferences.edit().putString(KEY_WIND_UNIT, unit.name).apply()
        mutableState.update { it.copy(windUnit = unit) }
    }

    private fun storeLocation(location: WeatherLocation) {
        preferences.edit()
            .putString(KEY_NAME, location.name)
            .putFloat(KEY_LATITUDE, location.latitude.toFloat())
            .putFloat(KEY_LONGITUDE, location.longitude.toFloat())
            .apply()
        mutableState.update {
            it.copy(
                location = location,
                isDetectingLocation = false,
                isGeocodingLocation = false,
                geocodedLocation = null,
                locationError = null
            )
        }
    }

    private fun readLocation(): WeatherLocation {
        val name = preferences.getString(KEY_NAME, DEFAULT_LOCATION.name) ?: DEFAULT_LOCATION.name
        val latitude = preferences.getFloat(KEY_LATITUDE, DEFAULT_LOCATION.latitude.toFloat()).toDouble()
        val longitude = preferences.getFloat(KEY_LONGITUDE, DEFAULT_LOCATION.longitude.toFloat()).toDouble()
        if (name.isBlank() || latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
            return DEFAULT_LOCATION
        }
        return WeatherLocation(name, latitude, longitude)
    }

    private fun readWindUnit(): WindUnit {
        val stored = preferences.getString(KEY_WIND_UNIT, WindUnit.KMH.name)
        return runCatching { WindUnit.valueOf(stored ?: WindUnit.KMH.name) }
            .getOrDefault(WindUnit.KMH)
    }

    companion object {
        val DEFAULT_LOCATION = WeatherLocation("Waiblingen", 48.8269, 9.3129)
        private const val PREFERENCES_NAME = "weather_settings"
        private const val KEY_NAME = "location_name"
        private const val KEY_LATITUDE = "location_latitude"
        private const val KEY_LONGITUDE = "location_longitude"
        private const val KEY_WIND_UNIT = "wind_unit"
    }
}
