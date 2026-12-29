package de.emobilitywn.energymonitor.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

interface LocationDetector {
    suspend fun detect(): WeatherLocation
}

class AndroidLocationDetector(context: Context) : LocationDetector {
    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    override suspend fun detect(): WeatherLocation {
        val location = requestLocation()
        return withContext(Dispatchers.IO) { resolveLocationName(location) }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestLocation(): Location = suspendCancellableCoroutine { continuation ->
        val manager = locationManager
        if (!hasPermission()) {
            continuation.resumeWith(
                Result.failure(IllegalStateException("Bitte erlaube den Standortzugriff."))
            )
            return@suspendCancellableCoroutine
        }
        if (manager == null) {
            continuation.resumeWith(
                Result.failure(IllegalStateException("Der Standortdienst ist nicht verfügbar."))
            )
            return@suspendCancellableCoroutine
        }
        val providers = enabledProviders(manager)
        if (providers.isEmpty()) {
            continuation.resumeWith(
                Result.failure(IllegalStateException("Bitte aktiviere die Standortdienste."))
            )
            return@suspendCancellableCoroutine
        }

        val handler = Handler(Looper.getMainLooper())
        lateinit var timeout: Runnable
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (!continuation.isActive) return
                handler.removeCallbacks(timeout)
                stopUpdates(manager, this)
                continuation.resumeWith(Result.success(location))
            }

            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

            override fun onProviderEnabled(provider: String) = Unit

            override fun onProviderDisabled(provider: String) = Unit
        }

        fun fail(error: Exception) {
            if (!continuation.isActive) return
            handler.removeCallbacks(timeout)
            stopUpdates(manager, listener)
            continuation.resumeWith(Result.failure(error))
        }

        timeout = Runnable {
            fail(IllegalStateException("Standort konnte nicht ermittelt werden. Bitte versuche es erneut."))
        }
        continuation.invokeOnCancellation {
            handler.removeCallbacks(timeout)
            stopUpdates(manager, listener)
        }

        var registered = false
        var securityError: SecurityException? = null
        providers.forEach { provider ->
            try {
                manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                registered = true
            } catch (_: IllegalArgumentException) {
            } catch (error: SecurityException) {
                securityError = error
            }
        }
        if (!registered) {
            fail(
                securityError
                    ?: IllegalStateException("Kein Standortanbieter ist aktiviert.")
            )
            return@suspendCancellableCoroutine
        }
        handler.postDelayed(timeout, LOCATION_TIMEOUT_MS)
    }

    private fun hasPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    private fun enabledProviders(manager: LocationManager): List<String> {
        val enabled = manager.getProviders(true)
        return listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { it in enabled }
    }

    private fun stopUpdates(manager: LocationManager, listener: LocationListener) {
        runCatching { manager.removeUpdates(listener) }
    }

    @Suppress("DEPRECATION")
    private fun resolveLocationName(location: Location): WeatherLocation {
        val latitude = location.latitude
        val longitude = location.longitude
        if (!Geocoder.isPresent()) {
            return WeatherLocation(FALLBACK_LOCATION_NAME, latitude, longitude)
        }
        return try {
            val address = Geocoder(appContext, Locale.GERMAN)
                .getFromLocation(latitude, longitude, 1)
                ?.firstOrNull()
            WeatherLocation(
                name = locationName(
                    locality = address?.locality,
                    subAdminArea = address?.subAdminArea,
                    adminArea = address?.adminArea,
                    featureName = address?.featureName
                ),
                latitude = latitude,
                longitude = longitude
            )
        } catch (_: Exception) {
            WeatherLocation(FALLBACK_LOCATION_NAME, latitude, longitude)
        }
    }
}

internal fun locationName(
    locality: String?,
    subAdminArea: String?,
    adminArea: String?,
    featureName: String?
): String = listOfNotNull(locality, subAdminArea, adminArea, featureName)
    .map { it.trim() }
    .firstOrNull { it.isNotEmpty() }
    ?: FALLBACK_LOCATION_NAME

private const val FALLBACK_LOCATION_NAME = "Aktueller Standort"
private const val LOCATION_TIMEOUT_MS = 20_000L
