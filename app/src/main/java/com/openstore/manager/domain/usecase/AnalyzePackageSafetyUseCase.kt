package com.openstore.manager.domain.usecase

import android.os.Build
import com.openstore.manager.core.safety.BootloopGuard
import com.openstore.manager.core.safety.CommandSanitizer
import com.openstore.manager.data.local.PreferencesRepository
import com.openstore.manager.data.local.SecretKeyStorage
import com.openstore.manager.data.remote.GeminiAdvisorRepository
import com.openstore.manager.domain.model.DebloatRisk
import com.openstore.manager.domain.model.DebloatVerdict
import kotlinx.coroutines.flow.first

/**
 * AI Safe-Debloat Advisor use case.
 * Evaluates an installed package via Gemini Interactions API, while ALWAYS enforcing
 * the hardcoded [BootloopGuard] blocklist so critical packages can never be downgraded by AI.
 */
class AnalyzePackageSafetyUseCase(
    private val geminiRepo: GeminiAdvisorRepository,
    private val preferencesRepository: PreferencesRepository,
    private val secretKeyStorage: SecretKeyStorage
) {
    suspend operator fun invoke(packageName: String): Result<DebloatVerdict> {
        val cleanPkg = packageName.trim()
        if (!CommandSanitizer.isValidPackageName(cleanPkg)) {
            return Result.failure(IllegalArgumentException("Enter a valid Android package name (e.g., com.samsung.android.bixby.agent)."))
        }

        // Immediate hardcoded bootloop blocklist short-circuit (zero network latency & zero risk)
        if (BootloopGuard.isCriticalSystemPackage(cleanPkg)) {
            val locked = BootloopGuard.enforceOnVerdict(
                DebloatVerdict(
                    packageName = cleanPkg,
                    risk = DebloatRisk.CRITICAL_BOOTLOOP_RISK,
                    summary = "",
                    recommendation = ""
                )
            )
            return Result.success(locked)
        }

        val apiKey = secretKeyStorage.getGeminiApiKey()
        val model = preferencesRepository.preferences.first().selectedGeminiModel

        val aiResult = geminiRepo.analyzePackage(
            apiKey = apiKey,
            modelId = model.modelId,
            packageName = cleanPkg,
            manufacturer = runCatching { Build.MANUFACTURER }.getOrDefault("Android"),
            androidVersion = runCatching { Build.VERSION.RELEASE }.getOrDefault("15")
        )

        return aiResult.map { verdict ->
            BootloopGuard.enforceOnVerdict(verdict)
        }
    }
}
