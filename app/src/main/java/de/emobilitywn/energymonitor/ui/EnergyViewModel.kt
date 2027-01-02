package de.emobilitywn.energymonitor.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.emobilitywn.energymonitor.data.EnergyDataException
import de.emobilitywn.energymonitor.data.EnergyRepository
import de.emobilitywn.energymonitor.data.EnergySnapshot
import de.emobilitywn.energymonitor.data.EnergySnapshotMapper
import de.emobilitywn.energymonitor.data.HttpJsonClient
import de.emobilitywn.energymonitor.data.StromnetzLiveRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EnergyUiState(
    val snapshot: EnergySnapshot? = null,
    val isRefreshing: Boolean = false,
    val hasLoaded: Boolean = false,
    val errorMessage: String? = null
)

class EnergyViewModel(
    private val repository: EnergyRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow(EnergyUiState(isRefreshing = true))
    val uiState: StateFlow<EnergyUiState> = mutableState.asStateFlow()
    private var refreshJob: Job? = null
    private var pendingPriceRefresh = false

    fun refresh(forcePrices: Boolean = false) {
        val shouldForcePrices = forcePrices || pendingPriceRefresh
        if (refreshJob?.isActive == true) {
            if (forcePrices) {
                pendingPriceRefresh = true
            }
            return
        }
        pendingPriceRefresh = false
        refreshJob = viewModelScope.launch {
            mutableState.update {
                it.copy(isRefreshing = true, errorMessage = null)
            }
            try {
                val snapshot = repository.loadSnapshot(shouldForcePrices)
                mutableState.update {
                    it.copy(
                        snapshot = snapshot,
                        isRefreshing = false,
                        hasLoaded = true,
                        errorMessage = null
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableState.update {
                    it.copy(
                        isRefreshing = false,
                        hasLoaded = true,
                        errorMessage = (error as? EnergyDataException)?.message
                            ?: "Unerwarteter Fehler beim Laden der Energiedaten."
                    )
                }
            }
        }
    }

    fun refreshPrices() {
        refresh(forcePrices = true)
    }

    companion object {
        val Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repository = StromnetzLiveRepository(
                    client = HttpJsonClient(),
                    mapper = EnergySnapshotMapper()
                )
                return EnergyViewModel(repository) as T
            }
        }
    }
}
