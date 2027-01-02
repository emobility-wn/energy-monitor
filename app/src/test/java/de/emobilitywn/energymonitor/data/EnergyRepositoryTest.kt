package de.emobilitywn.energymonitor.data

import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.DeserializationStrategy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EnergyRepositoryTest {
    @Test
    fun regularRefreshUsesCachedPricesUntilForce() = runBlocking {
        val client = FakeJsonClient(
            liveResponse = liveResponse(1.0),
            historicalResponse = historicalResponse(2_000L, 2.0)
        )
        val repository: EnergyRepository = StromnetzLiveRepository(
            client = client,
            mapper = EnergySnapshotMapper(),
            currentDate = { LocalDate.of(2027, 1, 2) }
        )

        val first = repository.loadSnapshot()
        assertEquals(1.0, first.currentPriceCtKwh!!, 0.0001)

        client.liveResponse = liveResponse(3.0, 3_000L)
        val cached = repository.loadSnapshot()
        assertEquals(1.0, cached.currentPriceCtKwh!!, 0.0001)
        assertEquals(1, client.historicalRequests)

        val forced = repository.loadSnapshot(forcePrices = true)
        assertEquals(3.0, forced.currentPriceCtKwh!!, 0.0001)
        assertEquals(2, client.historicalRequests)
    }

    @Test
    fun dateChangeRefreshesPricesWithoutForce() = runBlocking {
        var today = LocalDate.of(2027, 1, 2)
        val client = FakeJsonClient(
            liveResponse = liveResponse(1.0),
            historicalResponse = historicalResponse(2_000L, 2.0)
        )
        val repository: EnergyRepository = StromnetzLiveRepository(
            client = client,
            mapper = EnergySnapshotMapper(),
            currentDate = { today }
        )

        repository.loadSnapshot()
        client.liveResponse = liveResponse(4.0, 4_000L)
        today = LocalDate.of(2027, 1, 3)

        val refreshed = repository.loadSnapshot()

        assertEquals(4.0, refreshed.currentPriceCtKwh!!, 0.0001)
        assertEquals(2, client.historicalRequests)
    }

    @Test
    fun failedForcedHistoricalRefreshKeepsCachedPrices() = runBlocking {
        val client = FakeJsonClient(
            liveResponse = liveResponse(1.0),
            historicalResponse = historicalResponse(2_000L, 2.0)
        )
        val repository: EnergyRepository = StromnetzLiveRepository(
            client = client,
            mapper = EnergySnapshotMapper(),
            currentDate = { LocalDate.of(2027, 1, 2) }
        )
        repository.loadSnapshot()

        client.historicalFailure = true
        client.liveResponse = liveResponse(3.0, 3_000L)
        val forced = repository.loadSnapshot(forcePrices = true)

        assertEquals(3.0, forced.currentPriceCtKwh!!, 0.0001)
        assertTrue(forced.prices.any { it.timestampEpochSeconds == 2_000L && it.ctKwh == 2.0 })
    }

    @Test
    fun emptyLivePriceResponseDoesNotReplaceCachedPrices() = runBlocking {
        val client = FakeJsonClient(
            liveResponse = liveResponse(1.0),
            historicalResponse = historicalResponse(2_000L, 2.0)
        )
        val repository: EnergyRepository = StromnetzLiveRepository(
            client = client,
            mapper = EnergySnapshotMapper(),
            currentDate = { LocalDate.of(2027, 1, 2) }
        )
        repository.loadSnapshot()

        client.liveResponse = liveResponse(null, 3_000L)
        val forced = repository.loadSnapshot(forcePrices = true)

        assertEquals(1.0, forced.currentPriceCtKwh!!, 0.0001)
        assertTrue(forced.prices.isNotEmpty())
    }

    private fun liveResponse(price: Double?, timestamp: Long = 1_000L): LiveResponse {
        val priceResponse = if (price == null) {
            PriceResponse()
        } else {
            PriceResponse(
                currentCtKwh = price,
                series = listOf(PricePointResponse(t = timestamp, ct = price))
            )
        }
        return LiveResponse(
            updatedIso = "2027-01-02T00:00:00Z",
            power = PowerResponse(timestampUnix = timestamp),
            price = priceResponse
        )
    }

    private fun historicalResponse(timestamp: Long, ctKwh: Double): EnergyChartsPriceResponse =
        EnergyChartsPriceResponse(
            unixSeconds = listOf(timestamp),
            price = listOf(ctKwh * 10.0)
        )

    private class FakeJsonClient(
        var liveResponse: LiveResponse,
        var historicalResponse: EnergyChartsPriceResponse,
        var historicalFailure: Boolean = false
    ) : JsonClient {
        var liveRequests = 0
            private set
        var historicalRequests = 0
            private set

        @Suppress("UNCHECKED_CAST")
        override fun <T> get(url: String, deserializer: DeserializationStrategy<T>): T {
            val result: Any = when {
                url.startsWith("https://stromnetz-live.de/api/live") -> {
                    liveRequests++
                    liveResponse
                }
                url.startsWith("https://stromnetz-live.de/api/freq") -> FrequencyResponse()
                url.startsWith("https://api.energy-charts.info/price") -> {
                    historicalRequests++
                    if (historicalFailure) throw IOException("test")
                    historicalResponse
                }
                else -> throw IllegalArgumentException(url)
            }
            return result as T
        }
    }
}
