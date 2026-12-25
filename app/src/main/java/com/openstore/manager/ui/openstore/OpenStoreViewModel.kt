package com.openstore.manager.ui.openstore

import android.content.Context
import android.content.pm.PackageManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openstore.manager.data.catalog.FossCatalog
import com.openstore.manager.data.local.PreferencesRepository
import com.openstore.manager.data.remote.GitHubReleaseRepository
import com.openstore.manager.data.shizuku.ShizukuManager
import com.openstore.manager.data.shizuku.ShizukuStatus
import com.openstore.manager.domain.model.FossAppEntry
import com.openstore.manager.domain.model.FossCategory
import com.openstore.manager.domain.model.ReleaseInfo
import com.openstore.manager.domain.model.ReplacedPackageRecord
import com.openstore.manager.domain.usecase.ReplaceAppPipelineUseCase
import com.openstore.manager.domain.usecase.ReplacePipelineState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OpenStoreAppCardState(
    val entry: FossAppEntry,
    val releaseInfo: ReleaseInfo? = null,
    val releaseError: String? = null,
    val isLoadingRelease: Boolean = false,
    val isFossInstalled: Boolean = false,
    val detectedStockPackage: String? = null,
    val replacedRecord: ReplacedPackageRecord? = null
)

data class OpenStoreUiState(
    val selectedCategory: FossCategory = FossCategory.DIALER,
    val searchQuery: String = "",
    val apps: List<OpenStoreAppCardState> = emptyList(),
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NotRunning,
    val activePipeline: ReplacePipelineState? = null,
    val bannerMessage: String? = null
)

class OpenStoreViewModel(
    private val context: Context,
    private val gitHubRepo: GitHubReleaseRepository,
    private val shizukuManager: ShizukuManager,
    private val preferencesRepository: PreferencesRepository,
    private val replaceUseCase: ReplaceAppPipelineUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OpenStoreUiState(shizukuStatus = shizukuManager.status.value)
    )
    val uiState: StateFlow<OpenStoreUiState> = _uiState.asStateFlow()

    private val releaseCache = mutableMapOf<String, ReleaseInfo>()
    private val releaseErrors = mutableMapOf<String, String>()
    private val loadingIds = mutableSetOf<String>()
    private var latestReplacedRecords: List<ReplacedPackageRecord> = emptyList()
    private var pipelineJob: Job? = null

    init {
        viewModelScope.launch {
            shizukuManager.status.collect { status ->
                _uiState.update { it.copy(shizukuStatus = status) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                latestReplacedRecords = prefs.replacedPackages
                rebuildAppList()
            }
        }
        selectCategory(FossCategory.DIALER)
    }

    fun selectCategory(category: FossCategory) {
        _uiState.update { it.copy(selectedCategory = category, bannerMessage = null) }
        rebuildAppList()
        fetchReleasesForVisibleApps(forceRefresh = false)
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        rebuildAppList()
    }

    fun refreshVisibleReleases() {
        fetchReleasesForVisibleApps(forceRefresh = true)
    }

    fun startReplacePipeline(
        card: OpenStoreAppCardState,
        bypassVirusTotalWarning: Boolean = false
    ) {
        pipelineJob?.cancel()
        pipelineJob = viewModelScope.launch {
            replaceUseCase.execute(
                app = card.entry,
                releaseOverride = card.releaseInfo,
                detectedStockPackage = card.detectedStockPackage,
                bypassVirusTotalWarning = bypassVirusTotalWarning
            ).collect { state ->
                _uiState.update { it.copy(activePipeline = state) }
                if (state.isFinished) {
                    rebuildAppList()
                }
            }
        }
    }

    fun dismissPipeline() {
        pipelineJob?.cancel()
        _uiState.update { it.copy(activePipeline = null) }
        rebuildAppList()
    }

    fun restoreStockPackage(record: ReplacedPackageRecord) {
        viewModelScope.launch {
            val res = shizukuManager.restoreStockPackage(record.stockPackageName)
            if (res.isSuccess) {
                preferencesRepository.removeReplacedPackageRecord(record.stockPackageName)
                _uiState.update { it.copy(bannerMessage = "Restored ${record.stockPackageName} for user 0.") }
                rebuildAppList()
            } else {
                _uiState.update { it.copy(bannerMessage = "Restore failed: ${res.summary}") }
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    fun requestShizukuPermission() {
        shizukuManager.requestPermission()
    }

    fun refreshShizuku() {
        shizukuManager.refreshStatus()
    }

    private fun fetchReleasesForVisibleApps(forceRefresh: Boolean) {
        val visible = filteredEntries()
        for (entry in visible) {
            if (!forceRefresh && releaseCache.containsKey(entry.id)) continue
            if (!loadingIds.add(entry.id)) continue
            rebuildAppList()
            viewModelScope.launch {
                val res = gitHubRepo.fetchLatestRelease(entry, forceRefresh = forceRefresh)
                loadingIds.remove(entry.id)
                res.onSuccess { info ->
                    releaseCache[entry.id] = info
                    releaseErrors.remove(entry.id)
                }.onFailure { err ->
                    releaseErrors[entry.id] = err.message ?: "Offline"
                }
                rebuildAppList()
            }
        }
    }

    private fun filteredEntries(): List<FossAppEntry> {
        val query = _uiState.value.searchQuery.trim()
        return if (query.isNotEmpty()) {
            FossCatalog.APPS.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.repoSlug.contains(query, ignoreCase = true) ||
                    it.shortDescription.contains(query, ignoreCase = true) ||
                    it.category.displayName.contains(query, ignoreCase = true)
            }
        } else {
            FossCatalog.byCategory(_uiState.value.selectedCategory)
        }
    }

    private fun rebuildAppList() {
        val entries = filteredEntries()
        val cards = entries.map { entry ->
            val installed = isPackageEnabled(entry.packageName)
            val detectedStock = entry.stockEquivalents.firstOrNull { isPackageEnabled(it) }
            val replacedRec = latestReplacedRecords.firstOrNull {
                it.replacementPackageName == entry.packageName ||
                    it.stockPackageName in entry.stockEquivalents
            }
            OpenStoreAppCardState(
                entry = entry,
                releaseInfo = releaseCache[entry.id],
                releaseError = releaseErrors[entry.id],
                isLoadingRelease = entry.id in loadingIds,
                isFossInstalled = installed,
                detectedStockPackage = detectedStock,
                replacedRecord = replacedRec
            )
        }
        _uiState.update { it.copy(apps = cards) }
    }

    private fun isPackageEnabled(packageName: String): Boolean {
        return runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, PackageManager.MATCH_SYSTEM_ONLY or 0)
            info.enabled
        }.getOrElse {
            runCatching {
                context.packageManager.getApplicationInfo(packageName, 0).enabled
            }.getOrDefault(false)
        }
    }

    class Factory(
        private val context: Context,
        private val gitHubRepo: GitHubReleaseRepository,
        private val shizukuManager: ShizukuManager,
        private val preferencesRepository: PreferencesRepository,
        private val replaceUseCase: ReplaceAppPipelineUseCase
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OpenStoreViewModel(
                context = context,
                gitHubRepo = gitHubRepo,
                shizukuManager = shizukuManager,
                preferencesRepository = preferencesRepository,
                replaceUseCase = replaceUseCase
            ) as T
        }
    }
}
