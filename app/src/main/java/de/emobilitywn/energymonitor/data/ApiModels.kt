package de.emobilitywn.energymonitor.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LiveResponse(
    @SerialName("updated_iso") val updatedIso: String? = null,
    val power: PowerResponse? = null,
    val price: PriceResponse? = null
)

@Serializable
data class PowerResponse(
    @SerialName("timestamp_unix") val timestampUnix: Long? = null,
    @SerialName("load_gw") val loadGw: Double? = null,
    @SerialName("generation_gw") val generationGw: Double? = null,
    @SerialName("renewable_share_gen_pct") val renewableShareGenerationPct: Double? = null,
    @SerialName("renewable_share_load_pct") val renewableShareLoadPct: Double? = null,
    @SerialName("co2_g_kwh") val co2GPerKwh: Double? = null,
    @SerialName("mix_gw") val mixGw: Map<String, Double?> = emptyMap(),
    @SerialName("series_24h") val series24h: PowerSeriesResponse? = null,
    val source: String? = null,
    val stale: Boolean = false
)

@Serializable
data class PowerSeriesResponse(
    @SerialName("unix_seconds") val unixSeconds: List<Long> = emptyList(),
    @SerialName("wind_gw") val windGw: List<Double?> = emptyList(),
    @SerialName("solar_gw") val solarGw: List<Double?> = emptyList(),
    @SerialName("load_gw") val loadGw: List<Double?> = emptyList()
)

@Serializable
data class PriceResponse(
    @SerialName("current_ct_kwh") val currentCtKwh: Double? = null,
    @SerialName("best_window_3h") val bestWindow3h: PriceWindowResponse? = null,
    val series: List<PricePointResponse> = emptyList(),
    @SerialName("series_48h") val series48h: List<PricePointResponse> = emptyList()
)

@Serializable
data class PricePointResponse(
    val t: Long,
    val ct: Double? = null
)

@Serializable
data class PriceWindowResponse(
    @SerialName("start_unix") val startUnix: Long? = null,
    @SerialName("end_unix") val endUnix: Long? = null,
    @SerialName("avg_ct_kwh") val averageCtKwh: Double? = null,
    @SerialName("day_label") val dayLabel: String? = null
)

@Serializable
data class EnergyChartsPriceResponse(
    @SerialName("unix_seconds") val unixSeconds: List<Long> = emptyList(),
    val price: List<Double?> = emptyList(),
    val unit: String? = null,
    @SerialName("license_info") val licenseInfo: String? = null
)

@Serializable
data class FrequencyResponse(
    val freq: FrequencyDataResponse? = null,
    @SerialName("grid_physics") val gridPhysics: GridPhysicsResponse? = null
)

@Serializable
data class FrequencyDataResponse(
    val hz: Double? = null,
    val ts: Long? = null,
    val stale: Boolean = false,
    val recent: List<FrequencyPointResponse> = emptyList()
)

@Serializable
data class FrequencyPointResponse(
    val t: Long,
    val hz: Double? = null
)

@Serializable
data class GridPhysicsResponse(
    val fcr: FcrResponse? = null,
    val rocof: RocofResponse? = null
)

@Serializable
data class FcrResponse(
    @SerialName("activated_mw") val activatedMw: Double? = null
)

@Serializable
data class RocofResponse(
    @SerialName("mhz_per_s") val mhzPerSecond: Double? = null
)
