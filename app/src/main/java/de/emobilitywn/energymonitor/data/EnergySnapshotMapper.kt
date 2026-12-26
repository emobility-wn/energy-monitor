package de.emobilitywn.energymonitor.data

import java.time.Instant
import java.time.format.DateTimeParseException

class EnergySnapshotMapper {
    fun map(live: LiveResponse, frequency: FrequencyResponse?): EnergySnapshot {
        val power = live.power
        val prices = live.price?.series.orEmpty().mapNotNull { point ->
            point.ct?.let {
                PricePoint(
                    timestampEpochSeconds = point.t,
                    ctKwh = it
                )
            }
        }.sortedBy { it.timestampEpochSeconds }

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
            bestWindow = apiWindow ?: PriceAnalytics.findBestThreeHourWindow(prices),
            updatedAtEpochSeconds = parseInstant(live.updatedIso),
            powerUpdatedAtEpochSeconds = power?.timestampUnix,
            sourceNote = power?.source ?: "Stromnetz Live",
            isPowerStale = power?.stale ?: true
        )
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
        val values = power?.mixGw ?: return emptyList()
        return mixLabels.mapNotNull { (key, label) ->
            values[key]?.let {
                MixSource(key = key, label = label, powerGw = it)
            }
        }.filter { it.powerGw > 0.0 }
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

    private companion object {
        val mixLabels = linkedMapOf(
            "wind" to "Wind",
            "solar" to "Solar",
            "biomasse" to "Biomasse",
            "wasser" to "Wasserkraft",
            "pumpspeicher" to "Pumpspeicher",
            "gas" to "Gas",
            "braunkohle" to "Braunkohle",
            "steinkohle" to "Steinkohle",
            "atom_de" to "Kernenergie",
            "sonstige" to "Sonstige"
        )
    }
}
