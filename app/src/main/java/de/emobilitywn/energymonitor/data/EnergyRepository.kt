package de.emobilitywn.energymonitor.data

import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext

interface EnergyRepository {
    suspend fun loadSnapshot(): EnergySnapshot
}

class EnergyDataException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

class StromnetzLiveRepository(
    private val client: HttpJsonClient,
    private val mapper: EnergySnapshotMapper
) : EnergyRepository {
    private var cachedHistoricalDay: LocalDate? = null
    private var cachedHistoricalPrices: List<PricePoint> = emptyList()

    override suspend fun loadSnapshot(): EnergySnapshot {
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
                    val historicalPrices = async {
                        val yesterday = LocalDate.now(ZoneId.of("Europe/Berlin")).minusDays(1)
                        if (cachedHistoricalDay == yesterday) {
                            cachedHistoricalPrices
                        } else {
                            try {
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
                                emptyList()
                            }
                        }
                    }
                    mapper.map(live.await(), frequency.await(), historicalPrices.await())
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

    private companion object {
        const val LIVE_URL = "https://stromnetz-live.de/api/live"
        const val FREQUENCY_URL = "https://stromnetz-live.de/api/freq"
        const val HISTORICAL_PRICE_URL = "https://api.energy-charts.info/price"
    }
}
