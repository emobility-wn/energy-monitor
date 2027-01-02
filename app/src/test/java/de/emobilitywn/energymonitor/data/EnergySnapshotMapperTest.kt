package de.emobilitywn.energymonitor.data

import java.time.Instant
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnergySnapshotMapperTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val mapper = EnergySnapshotMapper()

    @Test
    fun mapsLivePowerPriceAndFrequencyData() {
        val updated = "2026-12-26T09:23:19+00:00"
        val live = json.decodeFromString(
            LiveResponse.serializer(),
            """
            {
              "updated_iso": "$updated",
              "power": {
                "timestamp_unix": 1798272900,
                "load_gw": 46.24,
                "generation_gw": 39.2,
                "renewable_share_gen_pct": 72.6,
                "renewable_share_load_pct": 61.5,
                "co2_g_kwh": 211,
                "mix_gw": {
                  "wind": 20.567,
                  "wind_onshore": 13.389,
                  "solar": 1.416,
                  "gas": 3.896,
                  "atom_de": 0.0
                },
                "series_24h": {
                  "unix_seconds": [1798272000, 1798272900],
                  "wind_gw": [20.1, 20.567],
                  "solar_gw": [1.2, 1.416],
                  "load_gw": [46.0, 46.24]
                },
                "source": "BNetzA SMARD",
                "stale": false
              },
              "price": {
                "current_ct_kwh": 9.36,
                "best_window_3h": {
                  "start_unix": 1798315200,
                  "end_unix": 1798326000,
                  "avg_ct_kwh": 2.54,
                  "day_label": "Heute"
                },
                "series": [
                  {"t": 1798315200, "ct": 4.9},
                  {"t": 1798316100, "ct": 4.0}
                ]
              }
            }
            """.trimIndent()
        )
        val frequency = json.decodeFromString(
            FrequencyResponse.serializer(),
            """
            {
              "freq": {
                "hz": 49.977,
                "ts": 1798277025,
                "stale": false,
                "recent": [
                  {"t": 1798277022, "hz": 49.972},
                  {"t": 1798277025, "hz": 49.977}
                ]
              },
              "grid_physics": {
                "fcr": {"activated_mw": 345.0},
                "rocof": {"mhz_per_s": 0.238}
              }
            }
            """.trimIndent()
        )

        val snapshot = mapper.map(live, frequency)

        assertEquals(Instant.parse(updated).epochSecond, snapshot.updatedAtEpochSeconds)
        assertEquals(46.24, snapshot.loadGw!!, 0.0001)
        assertEquals(39.2, snapshot.generationGw!!, 0.0001)
        assertEquals(9.36, snapshot.currentPriceCtKwh!!, 0.0001)
        assertEquals(
            listOf("wind", "solar", "biomasse", "wasser", "braunkohle", "gas", "steinkohle", "sonstige"),
            snapshot.mix.map { it.key }
        )
        assertEquals(13.321, snapshot.mix.last().powerGw, 0.0001)
        assertEquals("Wasser", snapshot.mix[3].label)
        assertEquals(2, snapshot.powerHistory.size)
        assertEquals(2, snapshot.prices.size)
        assertEquals("Heute", snapshot.bestWindow?.dayLabel)
        assertEquals(2.54, snapshot.bestWindow?.averageCtKwh!!, 0.0001)
        assertFalse(snapshot.isPowerStale)
        assertEquals(49.977, snapshot.frequency?.hz!!, 0.0001)
        assertEquals(345.0, snapshot.frequency?.fcrMw!!, 0.0001)
        assertEquals(0.238, snapshot.frequency?.rocofMhzPerSecond!!, 0.0001)
        assertEquals(2, snapshot.frequency?.recent?.size)
    }

    @Test
    fun keepsPartialDataWhenOptionalSectionsAreMissing() {
        val live = json.decodeFromString(
            LiveResponse.serializer(),
            """
            {
              "updated_iso": "ungueltig",
              "power": {
                "load_gw": 42.0,
                "mix_gw": {"solar": 2.5},
                "stale": true
              },
              "price": {
                "series": [{"t": 1000, "ct": null}]
              }
            }
            """.trimIndent()
        )

        val snapshot = mapper.map(live, null)

        assertNull(snapshot.updatedAtEpochSeconds)
        assertNull(snapshot.frequency)
        assertNull(snapshot.currentPriceCtKwh)
        assertNull(snapshot.bestWindow)
        assertTrue(snapshot.prices.isEmpty())
        assertTrue(snapshot.powerHistory.isEmpty())
        assertEquals(8, snapshot.mix.size)
        assertEquals(2.5, snapshot.mix.single { it.key == "solar" }.powerGw, 0.0001)
        assertTrue(snapshot.isPowerStale)
    }

    @Test
    fun calculatesAverageWhenApiWindowHasNoAverage() {
        val live = json.decodeFromString(
            LiveResponse.serializer(),
            """
            {
              "price": {
                "best_window_3h": {
                  "start_unix": 0,
                  "end_unix": 1800
                },
                "series": [
                  {"t": 0, "ct": 2.0},
                  {"t": 900, "ct": 4.0},
                  {"t": 1800, "ct": 100.0}
                ]
              }
            }
            """.trimIndent()
        )

        val snapshot = mapper.map(live, null)

        assertEquals(3.0, snapshot.bestWindow?.averageCtKwh!!, 0.0001)
    }

    @Test
    fun prefers48HourPricesForTodayAndTomorrow() {
        val live = json.decodeFromString(
            LiveResponse.serializer(),
            """
            {
              "price": {
                "series": [{"t": 1000, "ct": 1.0}],
                "series_48h": [
                  {"t": 1000, "ct": 1.0},
                  {"t": 90000, "ct": 2.0}
                ]
              }
            }
            """.trimIndent()
        )

        val snapshot = mapper.map(live, null)

        assertEquals(2, snapshot.prices.size)
        assertEquals(90_000L, snapshot.prices.last().timestampEpochSeconds)
        assertEquals(2.0, snapshot.prices.last().ctKwh, 0.0001)
    }

    @Test
    fun mapsEnergyChartsPricesToCtKwh() {
        val response = EnergyChartsPriceResponse(
            unixSeconds = listOf(0L, 900L, 1_800L),
            price = listOf(12.3, null, 5.0),
            unit = "EUR / MWh"
        )

        val prices = mapper.mapEnergyChartsPrices(response)

        assertEquals(2, prices.size)
        assertEquals(1.23, prices.first().ctKwh, 0.0001)
        assertEquals(1_800L, prices.last().timestampEpochSeconds)
        assertEquals(0.5, prices.last().ctKwh, 0.0001)
    }

    @Test
    fun mergesHistoricalPricesAndPrefersLiveValues() {
        val live = json.decodeFromString(
            LiveResponse.serializer(),
            """
            {
              "price": {
                "series_48h": [
                  {"t": 900, "ct": 9.0},
                  {"t": 1800, "ct": 3.0}
                ]
              }
            }
            """.trimIndent()
        )
        val historical = listOf(
            PricePoint(0L, 1.0),
            PricePoint(900L, 2.0)
        )

        val snapshot = mapper.map(live, null, historical)

        assertEquals(3, snapshot.prices.size)
        assertEquals(1.0, snapshot.prices[0].ctKwh, 0.0001)
        assertEquals(9.0, snapshot.prices[1].ctKwh, 0.0001)
        assertEquals(3.0, snapshot.prices[2].ctKwh, 0.0001)
    }
}
