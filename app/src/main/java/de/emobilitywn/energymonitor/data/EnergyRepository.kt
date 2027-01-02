package de.emobilitywn.energymonitor.data

import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext

interface EnergyRepository {
    suspend fun loadSnapshot(forcePrices: Boolean = false): EnergySnapshot
}

class EnergyDataException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

class StromnetzLiveRepository(
    private val client: JsonClient,
    private val mapper: EnergySnapshotMapper,
    private val currentDate: () -> LocalDate = { LocalDate.now(ZoneId.of("Europe/Berlin")) }
) : EnergyRepository {
    private var cachedHistoricalDay: LocalDate? = null
    private var cachedHistoricalPrices: List<PricePoint> = emptyList()
    private var cachedPriceResponse: PriceResponse? = null
    private var cachedPriceDay: LocalDate? = null

    suspend fun loadSnapshot(): EnergySnapshot = loadSnapshot(forcePrices = false)

    override suspend fun loadSnapshot(forcePrices: Boolean): EnergySnapshot {
        try {
            return withContext(Dispatchers.IO) {
                supervisorScope {
                    val live = async {
                        client.get(LIVE_URL, LiveResponse.serializer())
                    }
                    val frequency = async {
                        try {
                            client.get(FREQUENCY_URL, FrequencyResponse.serializer())
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            null
                        }
                    }
                    val today = currentDate()
                    val shouldRefreshPrices = forcePrices ||
                        cachedPriceResponse == null ||
                        cachedPriceDay != today
                    val historicalPrices = async {
                        if (shouldRefreshPrices) {
                            loadHistoricalPrices(today, forcePrices)
                        } else {
                            cachedHistoricalPrices
                        }
                    }
                    val liveResponse = live.await()
                    if (shouldRefreshPrices && liveResponse.price?.hasPricePoints() == true) {
                        cachedPriceResponse = liveResponse.price
                        cachedPriceDay = today
                    }
                    mapper.map(
                        liveResponse.copy(price = cachedPriceResponse),
                        frequency.await(),
                        historicalPrices.await()
                    )
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw EnergyDataException(
                "Energiedaten konnten nicht geladen werden. Prüfe deine Internetverbindung und versuche es erneut.",
                error
            )
        }
    }

    private suspend fun loadHistoricalPrices(
        today: LocalDate,
        force: Boolean
    ): List<PricePoint> {
        val yesterday = today.minusDays(1)
        if (!force && cachedHistoricalDay == yesterday) {
            return cachedHistoricalPrices
        }
        return try {
            val response = client.get(
                "$HISTORICAL_PRICE_URL?bzn=DE-LU&start=$yesterday&end=$yesterday",
                EnergyChartsPriceResponse.serializer()
            )
            val prices = mapper.mapEnergyChartsPrices(response)
            cachedHistoricalPrices = prices
            cachedHistoricalDay = yesterday
            prices
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            if (cachedHistoricalDay == yesterday) cachedHistoricalPrices else emptyList()
        }
    }

    private fun PriceResponse.hasPricePoints(): Boolean =
        series48h.isNotEmpty() || series.isNotEmpty()

    private companion object {
        const val LIVE_URL = "https://stromnetz-live.de/api/live"
        const val FREQUENCY_URL = "https://stromnetz-live.de/api/freq"
        const val HISTORICAL_PRICE_URL = "https://api.energy-charts.info/price"
    }
}
