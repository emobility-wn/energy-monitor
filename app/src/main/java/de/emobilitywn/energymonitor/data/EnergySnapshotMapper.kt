package de.emobilitywn.energymonitor.data

import java.time.Instant
import java.time.format.DateTimeParseException

class EnergySnapshotMapper {
    fun map(
        live: LiveResponse,
        frequency: FrequencyResponse?,
        historicalPrices: List<PricePoint> = emptyList()
    ): EnergySnapshot {
        val power = live.power
        val priceSeries = live.price?.let { price ->
            price.series48h.ifEmpty { price.series }
        } ?: emptyList()
        val livePrices = priceSeries.mapNotNull { point ->
            point.ct?.let {
                PricePoint(
                    timestampEpochSeconds = point.t,
                    ctKwh = it
                )
            }
        }
        val prices = (historicalPrices.associateBy { it.timestampEpochSeconds } +
            livePrices.associateBy { it.timestampEpochSeconds })
            .values
            .sortedBy { it.timestampEpochSeconds }

        val apiWindow = live.price?.bestWindow3h?.let { window ->
            val start = window.startUnix
            val end = window.endUnix
            if (start == null || end == null) {
                null
            } else {
                val average = window.averageCtKwh
                    ?: PriceAnalytics.averageBetween(prices, start, end)
                average?.let {
                    PriceWindow(
                        startEpochSeconds = start,
                        endEpochSeconds = end,
                        averageCtKwh = it,
                        dayLabel = window.dayLabel
                    )
                }
            }
        }

        return EnergySnapshot(
            frequency = mapFrequency(frequency),
            loadGw = power?.loadGw,
            generationGw = power?.generationGw,
            renewableShareGenerationPct = power?.renewableShareGenerationPct,
            renewableShareLoadPct = power?.renewableShareLoadPct,
            co2GPerKwh = power?.co2GPerKwh,
            currentPriceCtKwh = live.price?.currentCtKwh,
            mix = mapMix(power),
            powerHistory = mapPowerHistory(power?.series24h),
            prices = prices,
            bestWindow = apiWindow ?: PriceAnalytics.findBestThreeHourWindow(livePrices),
            updatedAtEpochSeconds = parseInstant(live.updatedIso),
            powerUpdatedAtEpochSeconds = power?.timestampUnix,
            sourceNote = power?.source ?: "Stromnetz Live",
            isPowerStale = power?.stale ?: true
        )
    }

    fun mapEnergyChartsPrices(response: EnergyChartsPriceResponse): List<PricePoint> {
        return response.unixSeconds.indices.mapNotNull { index ->
            val price = response.price.getOrNull(index) ?: return@mapNotNull null
            PricePoint(
                timestampEpochSeconds = response.unixSeconds[index],
                ctKwh = price / 10.0
            )
        }.sortedBy { it.timestampEpochSeconds }
    }

    private fun mapFrequency(response: FrequencyResponse?): FrequencySnapshot? {
        val frequency = response?.freq ?: return null
        val hz = frequency.hz ?: return null
        val timestamp = frequency.ts ?: return null
        return FrequencySnapshot(
            hz = hz,
            timestampEpochSeconds = timestamp,
            isStale = frequency.stale,
            recent = frequency.recent.mapNotNull { point ->
                point.hz?.let {
                    FrequencyPoint(
                        timestampEpochSeconds = point.t,
                        hz = it
                    )
                }
            },
            fcrMw = response.gridPhysics?.fcr?.activatedMw,
            rocofMhzPerSecond = response.gridPhysics?.rocof?.mhzPerSecond
        )
    }

    private fun mapMix(power: PowerResponse?): List<MixSource> {
        if (power == null) return emptyList()
        val values = power.mixGw

        fun value(key: String): Double = values[key]?.coerceAtLeast(0.0) ?: 0.0

        val wind = if (values["wind"] != null) {
            value("wind")
        } else {
            value("wind_onshore") + value("wind_offshore")
        }
        val sources = listOf(
            MixSource("wind", "Wind", wind),
            MixSource("solar", "Solar", value("solar")),
            MixSource("biomasse", "Biomasse", value("biomasse")),
            MixSource("wasser", "Wasser", value("wasser")),
            MixSource("braunkohle", "Braunkohle", value("braunkohle")),
            MixSource("gas", "Gas", value("gas")),
            MixSource("steinkohle", "Steinkohle", value("steinkohle"))
        )
        val knownGeneration = sources.sumOf { it.powerGw }
        val generation = power.generationGw
        val other = if (generation != null && generation >= knownGeneration) {
            generation - knownGeneration
        } else {
            value("sonstige")
        }
        return sources + MixSource("sonstige", "Sonstige", other.coerceAtLeast(0.0))
    }

    private fun mapPowerHistory(series: PowerSeriesResponse?): List<PowerHistoryPoint> {
        if (series == null) return emptyList()
        return series.unixSeconds.indices.mapNotNull { index ->
            val load = series.loadGw.getOrNull(index)
            val wind = series.windGw.getOrNull(index)
            val solar = series.solarGw.getOrNull(index)
            if (load == null || wind == null || solar == null) {
                null
            } else {
                PowerHistoryPoint(
                    timestampEpochSeconds = series.unixSeconds[index],
                    loadGw = load,
                    windGw = wind,
                    solarGw = solar
                )
            }
        }
    }

    private fun parseInstant(value: String?): Long? {
        if (value == null) return null
        return try {
            Instant.parse(value).epochSecond
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
