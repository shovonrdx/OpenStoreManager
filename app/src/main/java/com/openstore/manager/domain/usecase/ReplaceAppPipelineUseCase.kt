package com.openstore.manager.domain.usecase

import android.content.Context
import android.content.pm.PackageManager
import com.openstore.manager.core.safety.BootloopGuard
import com.openstore.manager.data.local.PreferencesRepository
import com.openstore.manager.data.local.SecretKeyStorage
import com.openstore.manager.data.remote.GitHubReleaseRepository
import com.openstore.manager.data.remote.VirusTotalRepository
import com.openstore.manager.data.shizuku.ShizukuManager
import com.openstore.manager.domain.model.FossAppEntry
import com.openstore.manager.domain.model.ReleaseInfo
import com.openstore.manager.domain.model.ReplacedPackageRecord
import com.openstore.manager.domain.model.VirusTotalReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.io.File

enum class StepStatus {
    PENDING,
    RUNNING,
    SUCCESS,
    WARNING,
    SKIPPED,
    FAILED
}

data class PipelineStep(
    val number: Int,
    val title: String,
    val status: StepStatus = StepStatus.PENDING,
    val detail: String = ""
)

data class ReplacePipelineState(
    val app: FossAppEntry,
    val detectedStockPackage: String?,
    val steps: List<PipelineStep>,
    val downloadProgress: Float = 0f,
    val computedSha256: String? = null,
    val virusTotalReport: VirusTotalReport? = null,
    val downloadedApkFile: File? = null,
    val roleToPromptManually: String? = null,
    val requiresManualInstallFallback: Boolean = false,
    val blockedByVirusTotalThreat: Boolean = false,
    val isFinished: Boolean = false,
    val isSuccess: Boolean = false,
    val finalMessage: String = ""
)

/**
 * Orchestrates the safe 6-step One-Click FOSS Replacement pipeline:
 * 1. Download latest APK from official GitHub Releases + compute/verify SHA-256
 * 2. VirusTotal v3 scan (when API key configured & auto-scan enabled) — blocks on threats
 * 3. Silent install via Shizuku (`pm install -r -S <bytes>`)
 * 4. Verify replacement installed + grant runtime/special permissions via Shizuku
 * 5. Set default role handler (`cmd role add-role-holder` + RoleManager fallback)
 * 6. Safely disable/uninstall stock OEM package for --user 0 (guarded by BootloopGuard)
 */
class ReplaceAppPipelineUseCase(
    private val context: Context,
    private val gitHubRepo: GitHubReleaseRepository,
    private val virusTotalRepo: VirusTotalRepository,
    private val shizukuManager: ShizukuManager,
    private val preferencesRepository: PreferencesRepository,
    private val secretKeyStorage: SecretKeyStorage
) {
    fun execute(
        app: FossAppEntry,
        releaseOverride: ReleaseInfo? = null,
        detectedStockPackage: String?,
        bypassVirusTotalWarning: Boolean = false
    ): Flow<ReplacePipelineState> = flow {
        val steps = mutableListOf(
            PipelineStep(1, "Download official GitHub Release APK"),
            PipelineStep(2, "VirusTotal v3 SHA-256 security scan"),
            PipelineStep(3, "Silent install via Shizuku (UID 2000)"),
            PipelineStep(4, "Verify install & grant runtime permissions"),
            PipelineStep(5, "Assign default Android role"),
            PipelineStep(6, "Safely disable/remove stock OEM app (--user 0)")
        )

        var state = ReplacePipelineState(
            app = app,
            detectedStockPackage = detectedStockPackage,
            steps = steps.toList()
        )

        fun updateStep(index: Int, status: StepStatus, detail: String): ReplacePipelineState {
            steps[index] = steps[index].copy(status = status, detail = detail)
            state = state.copy(steps = steps.toList())
            return state
        }

        val prefs = preferencesRepository.preferences.first()

        // --- STEP 1: Fetch release & download APK ---
        emit(updateStep(0, StepStatus.RUNNING, "Resolving latest GitHub release for ${app.repoSlug}..."))
        val release = releaseOverride ?: gitHubRepo.fetchLatestRelease(app).getOrElse { err ->
            emit(
                updateStep(0, StepStatus.FAILED, err.message ?: "Failed to fetch release")
                    .copy(isFinished = true, isSuccess = false, finalMessage = err.message ?: "Release lookup failed")
            )
            return@flow
        }

        emit(updateStep(0, StepStatus.RUNNING, "Downloading ${release.apkName} (${release.tagName})..."))
        val downloaded = gitHubRepo.downloadApk(app, release) { bytes, total ->
            if (total > 0L) {
                state = state.copy(downloadProgress = (bytes.toFloat() / total).coerceIn(0f, 1f))
            }
        }.getOrElse { err ->
            emit(
                updateStep(0, StepStatus.FAILED, err.message ?: "Download failed")
                    .copy(isFinished = true, isSuccess = false, finalMessage = err.message ?: "APK download failed")
            )
            return@flow
        }

        val shaNote = when (downloaded.checksumVerified) {
            true -> "SHA-256 verified: ${downloaded.sha256.take(16)}…"
            else -> "SHA-256: ${downloaded.sha256.take(16)}…"
        }
        state = state.copy(
            downloadProgress = 1f,
            computedSha256 = downloaded.sha256,
            downloadedApkFile = downloaded.file
        )
        emit(updateStep(0, StepStatus.SUCCESS, "${release.apkName} · $shaNote"))

        // --- STEP 2: Optional VirusTotal v3 scan ---
        val vtKey = secretKeyStorage.getVirusTotalApiKey()
        if (vtKey.isNotBlank() && prefs.autoScanVirusTotal) {
            emit(updateStep(1, StepStatus.RUNNING, "Checking SHA-256 against VirusTotal v3..."))
            val vtResult = virusTotalRepo.scanApk(
                apiKey = vtKey,
                sha256 = downloaded.sha256,
                apkFile = downloaded.file,
                allowUploadIfUnknown = true
            )
            vtResult.onSuccess { report ->
                state = state.copy(virusTotalReport = report)
                if (report.hasThreat && !bypassVirusTotalWarning) {
                    emit(
                        updateStep(
                            1,
                            StepStatus.FAILED,
                            "BLOCKED: ${report.malicious} malicious / ${report.suspicious} suspicious detections."
                        ).copy(
                            blockedByVirusTotalThreat = true,
                            isFinished = true,
                            isSuccess = false,
                            finalMessage = "Installation halted due to VirusTotal detections."
                        )
                    )
                    return@flow
                } else if (report.foundInDatabase) {
                    val detail = if (report.hasThreat) {
                        "User overrode warning (${report.malicious} malicious / ${report.suspicious} suspicious)"
                    } else {
                        "Clean · 0/${report.totalEngines} engines flagged this APK"
                    }
                    emit(updateStep(1, if (report.hasThreat) StepStatus.WARNING else StepStatus.SUCCESS, detail))
                } else {
                    emit(updateStep(1, StepStatus.WARNING, "Hash not yet indexed on VirusTotal; queued for analysis."))
                }
            }.onFailure { err ->
                emit(updateStep(1, StepStatus.WARNING, "Scan skipped (${err.message ?: "API error"})."))
            }
        } else {
            val reason = if (vtKey.isBlank()) "No VirusTotal API key configured in Settings" else "Auto-scan disabled in Settings"
            emit(updateStep(1, StepStatus.SKIPPED, reason))
        }

        // --- STEP 3: Silent install via Shizuku ---
        if (!shizukuManager.status.value.isReady) {
            emit(
                updateStep(
                    2,
                    StepStatus.WARNING,
                    "Shizuku disconnected — tap 'Install via System Prompt' to finish manually."
                ).copy(
                    requiresManualInstallFallback = true,
                    isFinished = true,
                    isSuccess = false,
                    finalMessage = "APK downloaded & ready. Shizuku is disconnected; manual installer fallback available."
                )
            )
            return@flow
        }

        emit(updateStep(2, StepStatus.RUNNING, "Streaming APK to pm install via Shizuku UserService..."))
        val installResult = shizukuManager.installApk(downloaded.file)
        if (!installResult.isSuccess || !installResult.stdout.contains("Success", ignoreCase = true)) {
            emit(
                updateStep(2, StepStatus.FAILED, installResult.summary)
                    .copy(
                        requiresManualInstallFallback = true,
                        isFinished = true,
                        isSuccess = false,
                        finalMessage = "Silent Shizuku install failed: ${installResult.summary}"
                    )
            )
            return@flow
        }
        emit(updateStep(2, StepStatus.SUCCESS, "Installed ${app.packageName} (${release.tagName}) silently."))

        // --- STEP 4: Verify installed & grant permissions ---
        emit(updateStep(3, StepStatus.RUNNING, "Verifying ${app.packageName} and granting permissions..."))
        val replacementInstalled = isPackageInstalledAndEnabled(app.packageName)
        if (!replacementInstalled) {
            emit(
                updateStep(3, StepStatus.FAILED, "PackageManager could not verify ${app.packageName} as installed.")
                    .copy(
                        isFinished = true,
                        isSuccess = false,
                        finalMessage = "Stopped before touching stock app: replacement verification failed."
                    )
            )
            return@flow
        }

        var grantedCount = 0
        for (perm in app.requiredPermissions) {
            if (shizukuManager.grantPermission(app.packageName, perm).isSuccess) {
                grantedCount++
            }
        }
        for ((op, mode) in app.specialAppOps) {
            if (shizukuManager.setAppOp(app.packageName, op, mode).isSuccess) {
                grantedCount++
            }
        }
        val totalRequested = app.requiredPermissions.size + app.specialAppOps.size
        val permSummary = if (totalRequested == 0) {
            "Verified installed · No extra runtime grants required"
        } else {
            "Verified installed · Granted $grantedCount/$totalRequested permissions"
        }
        emit(updateStep(3, StepStatus.SUCCESS, permSummary))

        // --- STEP 5: Default Role assignment ---
        val role = app.category.androidRole
        if (role != null) {
            emit(updateStep(4, StepStatus.RUNNING, "Assigning default role $role..."))
            val roleRes = shizukuManager.addRoleHolder(role, app.packageName)
            if (roleRes.isSuccess) {
                emit(updateStep(4, StepStatus.SUCCESS, "Assigned ${app.name} as default ${app.category.displayName}."))
            } else {
                state = state.copy(roleToPromptManually = role)
                emit(
                    updateStep(
                        4,
                        StepStatus.WARNING,
                        "Tap 'Set Default Role' below to confirm in Android RoleManager."
                    )
                )
            }
        } else {
            emit(updateStep(4, StepStatus.SKIPPED, "No Android RoleManager role for ${app.category.displayName}"))
        }

        // --- STEP 6: Safely disable/remove stock OEM app (--user 0) ---
        if (detectedStockPackage.isNullOrBlank()) {
            emit(
                updateStep(5, StepStatus.SKIPPED, "No OEM stock equivalent detected for user 0.")
                    .copy(
                        isFinished = true,
                        isSuccess = true,
                        finalMessage = "${app.name} installed and configured cleanly."
                    )
            )
            return@flow
        }

        val guardDecision = BootloopGuard.checkRemovalSafety(
            stockPackageName = detectedStockPackage,
            category = app.category,
            replacementPackageName = app.packageName,
            isReplacementVerifiedInstalled = replacementInstalled
        )
        if (guardDecision is BootloopGuard.GuardDecision.Blocked) {
            emit(
                updateStep(5, StepStatus.WARNING, guardDecision.reason)
                    .copy(
                        isFinished = true,
                        isSuccess = true,
                        finalMessage = "${app.name} installed. Stock app kept intact by BootloopGuard."
                    )
            )
            return@flow
        }

        val disableOnly = prefs.disableInsteadOfUninstall
        val actionVerb = if (disableOnly) "Disabling" else "Uninstalling (--user 0)"
        emit(updateStep(5, StepStatus.RUNNING, "$actionVerb $detectedStockPackage..."))

        val removalResult = shizukuManager.removeOrDisableStockPackage(
            stockPackageName = detectedStockPackage,
            disableOnly = disableOnly,
            category = app.category,
            replacementPackageName = app.packageName,
            isReplacementVerifiedInstalled = replacementInstalled
        )

        if (removalResult.isSuccess) {
            preferencesRepository.recordReplacedPackage(
                ReplacedPackageRecord(
                    stockPackageName = detectedStockPackage,
                    replacementPackageName = app.packageName,
                    replacementAppName = app.name,
                    categoryName = app.category.displayName,
                    disabledOnly = disableOnly,
                    timestampEpochMs = System.currentTimeMillis()
                )
            )
            val doneLabel = if (disableOnly) "Disabled" else "Removed for user 0"
            emit(
                updateStep(5, StepStatus.SUCCESS, "$doneLabel $detectedStockPackage (restorable anytime).")
                    .copy(
                        isFinished = true,
                        isSuccess = true,
                        finalMessage = "Replaced $detectedStockPackage with ${app.name}."
                    )
            )
        } else {
            emit(
                updateStep(5, StepStatus.WARNING, "Could not modify stock app: ${removalResult.summary}")
                    .copy(
                        isFinished = true,
                        isSuccess = true,
                        finalMessage = "${app.name} installed, but stock package remained active."
                    )
            )
        }
    }

    private fun isPackageInstalledAndEnabled(packageName: String): Boolean {
        return runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            info.enabled
        }.getOrDefault(false)
    }
}
