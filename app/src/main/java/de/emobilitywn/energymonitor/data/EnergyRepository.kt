package de.emobilitywn.energymonitor.data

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
                    mapper.map(live.await(), frequency.await())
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
    }
}
