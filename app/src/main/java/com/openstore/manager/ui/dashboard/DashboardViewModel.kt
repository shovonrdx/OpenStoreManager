package com.openstore.manager.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openstore.manager.data.shizuku.ShizukuManager
import com.openstore.manager.data.shizuku.ShizukuStatus
import com.openstore.manager.data.telemetry.DeviceTelemetryRepository
import com.openstore.manager.domain.model.DeviceTelemetry
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class DashboardUiState(
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NotRunning,
    val lastUpdatedEpochMs: Long = 0L
)

class DashboardViewModel(
    private val telemetryRepository: DeviceTelemetryRepository,
    private val shizukuManager: ShizukuManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DashboardUiState(shizukuStatus = shizukuManager.status.value)
    )
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            shizukuManager.status.collect { status ->
                _uiState.update { it.copy(shizukuStatus = status) }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                refreshNow()
                delay(2_500L)
            }
        }
    }

    fun refreshNow() {
        viewModelScope.launch {
            val snapshot = telemetryRepository.readTelemetry()
            _uiState.update {
                it.copy(
                    telemetry = snapshot,
                    lastUpdatedEpochMs = System.currentTimeMillis()
                )
            }
        }
    }

    fun refreshShizuku() {
        shizukuManager.refreshStatus()
    }

    fun requestShizukuPermission() {
        shizukuManager.requestPermission()
    }

    class Factory(
        private val telemetryRepository: DeviceTelemetryRepository,
        private val shizukuManager: ShizukuManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(telemetryRepository, shizukuManager) as T
        }
    }
}
