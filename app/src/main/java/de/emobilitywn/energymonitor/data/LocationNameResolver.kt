package de.emobilitywn.energymonitor.data

import android.content.Context
import android.location.Geocoder
import java.util.Locale
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

interface LocationNameResolver {
    fun resolve(latitude: Double, longitude: Double): String?
}

internal class AndroidLocationNameResolver(
    context: Context,
    private val client: HttpJsonClient = HttpJsonClient()
) : LocationNameResolver {
    private val appContext = context.applicationContext

    override fun resolve(latitude: Double, longitude: Double): String? {
        androidLocationName(latitude, longitude)?.let { return it }
        return nominatimLocationName(latitude, longitude)
    }

    @Suppress("DEPRECATION")
    private fun androidLocationName(latitude: Double, longitude: Double): String? {
        if (!Geocoder.isPresent()) return null
        return try {
            val address = Geocoder(appContext, Locale.GERMAN)
                .getFromLocation(latitude, longitude, 1)
                ?.firstOrNull()
            locationNameOrNull(
                locality = address?.locality,
                subAdminArea = address?.subAdminArea,
                adminArea = address?.adminArea,
                featureName = address?.featureName
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun nominatimLocationName(latitude: Double, longitude: Double): String? {
        return try {
            val response = client.get(
                nominatimReverseUrl(latitude, longitude),
                NominatimReverseResponse.serializer()
            )
            mapNominatimResponse(response)
        } catch (_: Exception) {
            null
        }
    }
}

@Serializable
internal data class NominatimReverseResponse(
    val address: NominatimAddress? = null,
    val name: String? = null
)

@Serializable
internal data class NominatimAddress(
    val city: String? = null,
    val town: String? = null,
    val village: String? = null,
    val municipality: String? = null,
    val hamlet: String? = null,
    val suburb: String? = null,
    @SerialName("city_district") val cityDistrict: String? = null,
    val county: String? = null,
    val state: String? = null
)

internal fun nominatimReverseUrl(latitude: Double, longitude: Double): String =
    "https://nominatim.openstreetmap.org/reverse?format=jsonv2" +
        "&lat=$latitude&lon=$longitude&zoom=10&addressdetails=1&accept-language=de"

internal fun mapNominatimResponse(response: NominatimReverseResponse): String? =
    response.address?.let(::mapNominatimLocationName)
        ?: response.name?.trim()?.ifEmpty { null }

private fun mapNominatimLocationName(address: NominatimAddress): String? {
    val locality = listOfNotNull(
        address.city,
        address.town,
        address.village,
        address.municipality,
        address.hamlet,
        address.suburb,
        address.cityDistrict
    ).map { it.trim() }.firstOrNull { it.isNotEmpty() }
    return locationNameOrNull(
        locality = locality,
        subAdminArea = address.county,
        adminArea = address.state,
        featureName = null
    )
}
