package com.openstore.manager.ui.netmanager

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openstore.manager.data.local.PreferencesRepository
import com.openstore.manager.data.shizuku.ShizukuManager
import com.openstore.manager.data.shizuku.ShizukuStatus
import com.openstore.manager.data.telemetry.NetworkTelemetryRepository
import com.openstore.manager.data.vpn.LocalDnsVpnService
import com.openstore.manager.data.vpn.LocalVpnState
import com.openstore.manager.domain.model.AdBlockMode
import com.openstore.manager.domain.model.DnsPreset
import com.openstore.manager.domain.model.DnsPresets
import com.openstore.manager.domain.model.NetworkTelemetry
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class NetManagerUiState(
    val telemetry: NetworkTelemetry = NetworkTelemetry(),
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NotRunning,
    val isPinging: Boolean = false,
    val isApplyingDns: Boolean = false,
    val adBlockMode: AdBlockMode = AdBlockMode.PRIVATE_DNS,
    val adBlockEnabled: Boolean = false,
    val localVpnState: LocalVpnState = LocalVpnState(),
    val statusMessage: String? = null,
    val isError: Boolean = false
)

class NetManagerViewModel(
    private val networkRepo: NetworkTelemetryRepository,
    private val shizukuManager: ShizukuManager,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        NetManagerUiState(
            shizukuStatus = shizukuManager.status.value,
            localVpnState = LocalDnsVpnService.state.value
        )
    )
    val uiState: StateFlow<NetManagerUiState> = _uiState.asStateFlow()

    private var lastPingMs: Long? = null

    init {
        viewModelScope.launch {
            shizukuManager.status.collect { status ->
                _uiState.update { it.copy(shizukuStatus = status) }
            }
        }
        viewModelScope.launch {
            LocalDnsVpnService.state.collect { vpn ->
                _uiState.update { it.copy(localVpnState = vpn) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update {
                    it.copy(
                        adBlockMode = prefs.adBlockMode,
                        adBlockEnabled = prefs.adBlockEnabled
                    )
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                val sample = networkRepo.sampleTelemetry(lastPingMs)
                val dnsMatchesAdBlock = sample.activeDnsHostname in setOf(
                    DnsPresets.ADGUARD.hostname,
                    DnsPresets.CONTROL_D_ADS.hostname
                )
                _uiState.update { state ->
                    val effectiveAdBlock = when (state.adBlockMode) {
                        AdBlockMode.PRIVATE_DNS -> dnsMatchesAdBlock || state.adBlockEnabled
                        AdBlockMode.LOCAL_VPN -> state.localVpnState.isRunning
                    }
                    state.copy(
                        telemetry = sample,
                        adBlockEnabled = effectiveAdBlock
                    )
                }
                delay(1_500L)
            }
        }
    }

    fun runPingTest() {
        if (_uiState.value.isPinging) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPinging = true, statusMessage = null, isError = false) }
            val result = networkRepo.runLatencyPing()
            result.onSuccess { ms ->
                lastPingMs = ms
                _uiState.update {
                    it.copy(
                        isPinging = false,
                        telemetry = it.telemetry.copy(lastPingMs = ms),
                        statusMessage = "TCP handshake latency to 1.1.1.1:443 = ${ms} ms",
                        isError = false
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isPinging = false,
                        statusMessage = err.message ?: "Ping failed",
                        isError = true
                    )
                }
            }
        }
    }

    fun applyDnsPreset(preset: DnsPreset) {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplyingDns = true, statusMessage = null, isError = false) }
            val res = shizukuManager.setPrivateDns(preset.mode, preset.hostname)
            if (res.isSuccess) {
                if (preset.blocksAds) {
                    preferencesRepository.setAdBlockEnabled(true)
                } else if (_uiState.value.adBlockMode == AdBlockMode.PRIVATE_DNS) {
                    preferencesRepository.setAdBlockEnabled(false)
                }
                val refreshed = networkRepo.sampleTelemetry(lastPingMs)
                _uiState.update {
                    it.copy(
                        isApplyingDns = false,
                        telemetry = refreshed,
                        statusMessage = "Private DNS switched to ${preset.name}${preset.hostname?.let { h -> " ($h)" } ?: ""}.",
                        isError = false
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isApplyingDns = false,
                        statusMessage = res.summary,
                        isError = true
                    )
                }
            }
        }
    }

    fun selectAdBlockMode(mode: AdBlockMode) {
        viewModelScope.launch {
            preferencesRepository.setAdBlockMode(mode)
        }
    }

    fun togglePrivateDnsAdBlocker(enabled: Boolean) {
        viewModelScope.launch {
            val target = if (enabled) DnsPresets.ADGUARD else DnsPresets.AUTOMATIC
            applyDnsPreset(target)
        }
    }

    fun onLocalVpnToggled(started: Boolean, message: String? = null) {
        viewModelScope.launch {
            preferencesRepository.setAdBlockEnabled(started)
            if (message != null) {
                _uiState.update { it.copy(statusMessage = message, isError = !started) }
            }
        }
    }

    fun refreshShizuku() = shizukuManager.refreshStatus()
    fun requestShizukuPermission() = shizukuManager.requestPermission()

    class Factory(
        private val networkRepo: NetworkTelemetryRepository,
        private val shizukuManager: ShizukuManager,
        private val preferencesRepository: PreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NetManagerViewModel(networkRepo, shizukuManager, preferencesRepository) as T
        }
    }
}
