package com.openstore.manager.ui.settings

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openstore.manager.data.local.AppPreferences
import com.openstore.manager.data.local.PreferencesRepository
import com.openstore.manager.data.local.SecretKeyStorage
import com.openstore.manager.data.remote.VirusTotalRepository
import com.openstore.manager.data.shizuku.ShizukuManager
import com.openstore.manager.data.shizuku.ShizukuStatus
import com.openstore.manager.domain.model.DebloatVerdict
import com.openstore.manager.domain.model.GeminiModelOption
import com.openstore.manager.domain.model.ReplacedPackageRecord
import com.openstore.manager.domain.model.ThemeMode
import com.openstore.manager.domain.usecase.AnalyzePackageSafetyUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val preferences: AppPreferences = AppPreferences(),
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NotRunning,
    val virusTotalKeyInput: String = "",
    val geminiKeyInput: String = "",
    val vtTestStatus: String? = null,
    val vtTestIsError: Boolean = false,
    val isTestingVtKey: Boolean = false,
    val geminiSavedNotice: String? = null,
    val restoreStatusMessage: String? = null,
    val showAiAdvisorSheet: Boolean = false,
    val installedSystemPackages: List<String> = emptyList(),
    val aiPackageQuery: String = "",
    val isAnalyzingPackage: Boolean = false,
    val aiVerdict: DebloatVerdict? = null,
    val aiError: String? = null
)

class SettingsViewModel(
    private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val secretKeyStorage: SecretKeyStorage,
    private val virusTotalRepo: VirusTotalRepository,
    private val shizukuManager: ShizukuManager,
    private val analyzePackageSafetyUseCase: AnalyzePackageSafetyUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsUiState(shizukuStatus = shizukuManager.status.value)
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
        viewModelScope.launch {
            shizukuManager.status.collect { status ->
                _uiState.update { it.copy(shizukuStatus = status) }
            }
        }
        viewModelScope.launch {
            val vtKey = secretKeyStorage.getVirusTotalApiKey()
            val geminiKey = secretKeyStorage.getGeminiApiKey()
            _uiState.update {
                it.copy(
                    virusTotalKeyInput = vtKey,
                    geminiKeyInput = geminiKey
                )
            }
        }
    }

    fun updateVirusTotalKeyInput(value: String) {
        _uiState.update { it.copy(virusTotalKeyInput = value, vtTestStatus = null) }
    }

    fun saveVirusTotalKey() {
        viewModelScope.launch {
            secretKeyStorage.setVirusTotalApiKey(_uiState.value.virusTotalKeyInput)
            _uiState.update {
                it.copy(
                    vtTestStatus = "Saved encrypted in Android Keystore.",
                    vtTestIsError = false
                )
            }
        }
    }

    fun testVirusTotalKey() {
        viewModelScope.launch {
            val key = _uiState.value.virusTotalKeyInput.trim()
            secretKeyStorage.setVirusTotalApiKey(key)
            _uiState.update { it.copy(isTestingVtKey = true, vtTestStatus = null) }
            val result = virusTotalRepo.testApiKey(key)
            result.onSuccess { msg ->
                _uiState.update {
                    it.copy(isTestingVtKey = false, vtTestStatus = msg, vtTestIsError = false)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isTestingVtKey = false,
                        vtTestStatus = err.message ?: "Key validation failed.",
                        vtTestIsError = true
                    )
                }
            }
        }
    }

    fun updateGeminiKeyInput(value: String) {
        _uiState.update { it.copy(geminiKeyInput = value, geminiSavedNotice = null) }
    }

    fun saveGeminiKey() {
        viewModelScope.launch {
            secretKeyStorage.setGeminiApiKey(_uiState.value.geminiKeyInput)
            _uiState.update { it.copy(geminiSavedNotice = "Gemini key encrypted in Android Keystore.") }
        }
    }

    fun selectGeminiModel(model: GeminiModelOption) {
        viewModelScope.launch {
            preferencesRepository.setGeminiModel(model)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setDisableInsteadOfUninstall(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDisableInsteadOfUninstall(enabled) }
    }

    fun setAutoScanVirusTotal(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoScanVirusTotal(enabled) }
    }

    fun refreshShizuku() = shizukuManager.refreshStatus()
    fun requestShizukuPermission() = shizukuManager.requestPermission()

    fun restoreBackupPackage(record: ReplacedPackageRecord) {
        viewModelScope.launch {
            val res = shizukuManager.restoreStockPackage(record.stockPackageName)
            if (res.isSuccess) {
                preferencesRepository.removeReplacedPackageRecord(record.stockPackageName)
                _uiState.update {
                    it.copy(restoreStatusMessage = "Restored ${record.stockPackageName} for user 0.")
                }
            } else {
                _uiState.update {
                    it.copy(restoreStatusMessage = "Restore failed: ${res.summary}")
                }
            }
        }
    }

    fun openAiAdvisor() {
        _uiState.update { it.copy(showAiAdvisorSheet = true, aiError = null) }
        loadSystemPackagesForAdvisor()
    }

    fun closeAiAdvisor() {
        _uiState.update { it.copy(showAiAdvisorSheet = false) }
    }

    fun updateAiPackageQuery(pkg: String) {
        _uiState.update { it.copy(aiPackageQuery = pkg, aiError = null) }
    }

    fun analyzePackage(packageName: String = _uiState.value.aiPackageQuery) {
        val target = packageName.trim()
        _uiState.update {
            it.copy(
                aiPackageQuery = target,
                isAnalyzingPackage = true,
                aiVerdict = null,
                aiError = null
            )
        }
        viewModelScope.launch {
            secretKeyStorage.setGeminiApiKey(_uiState.value.geminiKeyInput)
            val result = analyzePackageSafetyUseCase(target)
            result.onSuccess { verdict ->
                _uiState.update {
                    it.copy(isAnalyzingPackage = false, aiVerdict = verdict, aiError = null)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isAnalyzingPackage = false,
                        aiVerdict = null,
                        aiError = err.message ?: "Analysis failed."
                    )
                }
            }
        }
    }

    private fun loadSystemPackagesForAdvisor() {
        viewModelScope.launch {
            val pkgs = withContext(Dispatchers.IO) {
                runCatching {
                    context.packageManager.getInstalledApplications(0)
                        .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0 }
                        .map { it.packageName }
                        .sorted()
                        .take(40)
                }.getOrDefault(emptyList())
            }
            _uiState.update { it.copy(installedSystemPackages = pkgs) }
        }
    }

    class Factory(
        private val context: Context,
        private val preferencesRepository: PreferencesRepository,
        private val secretKeyStorage: SecretKeyStorage,
        private val virusTotalRepo: VirusTotalRepository,
        private val shizukuManager: ShizukuManager,
        private val analyzePackageSafetyUseCase: AnalyzePackageSafetyUseCase
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                context = context,
                preferencesRepository = preferencesRepository,
                secretKeyStorage = secretKeyStorage,
                virusTotalRepo = virusTotalRepo,
                shizukuManager = shizukuManager,
                analyzePackageSafetyUseCase = analyzePackageSafetyUseCase
            ) as T
        }
    }
}
