package com.openstore.manager.core.safety

import com.openstore.manager.domain.model.DebloatRisk
import com.openstore.manager.domain.model.DebloatVerdict
import com.openstore.manager.domain.model.FossCategory

/**
 * Non-overridable Bootloop Protection Guard.
 *
 * Prevents removal or disabling of core Android framework, SystemUI, Settings,
 * telephony stack, package installer, permission controller, or critical categories
 * whose replacement has not been installed and verified.
 *
 * Even if an external AI model advises removing a blocklisted package,
 * [enforceOnVerdict] unconditionally escalates it to [DebloatRisk.CRITICAL_BOOTLOOP_RISK].
 */
object BootloopGuard {

    val CRITICAL_BLOCKLIST: Set<String> = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.providers.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.shell",
        "com.android.keychain",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.inputdevices",
        "com.android.externalstorage",
        "com.android.providers.media",
        "com.android.providers.media.module",
        "com.android.providers.telephony",
        "com.android.providers.contacts",
        "com.android.webview",
        "com.google.android.webview",
        "com.android.networkstack",
        "com.google.android.networkstack",
        "com.android.resolv",
        "com.google.android.resolv",
        "com.android.bluetooth",
        "com.android.se",
        "com.android.nfc",
        "com.android.localtransport",
        "com.android.location.fused",
        "com.android.dynsystem",
        "com.android.certinstaller",
        "com.android.vpndialogs",
        "com.android.proxyhandler",
        "com.android.statementservice",
        "com.android.intentresolver",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher",
        "com.miui.home",
        "com.oneplus.launcher",
        "moe.shizuku.privileged.api",
        "com.openstore.manager",
        "com.openstore.manager.debug"
    )

    private val CRITICAL_PREFIXES: List<String> = listOf(
        "com.android.systemui.",
        "android.ext.",
        "com.android.internal.",
        "com.android.modulemetadata"
    )

    sealed class GuardDecision {
        data object Allowed : GuardDecision()
        data class Blocked(val reason: String) : GuardDecision()
    }

    fun isCriticalSystemPackage(packageName: String): Boolean {
        val normalized = packageName.trim().lowercase()
        if (normalized in CRITICAL_BLOCKLIST) return true
        return CRITICAL_PREFIXES.any { normalized.startsWith(it) }
    }

    fun checkRemovalSafety(
        stockPackageName: String,
        category: FossCategory?,
        replacementPackageName: String?,
        isReplacementVerifiedInstalled: Boolean
    ): GuardDecision {
        if (!CommandSanitizer.isValidPackageName(stockPackageName)) {
            return GuardDecision.Blocked("Invalid package identifier: '$stockPackageName'")
        }
        if (isCriticalSystemPackage(stockPackageName)) {
            return GuardDecision.Blocked(
                "BLOCKED BY BOOTLOOP GUARD: '$stockPackageName' is a core system package and cannot be disabled or uninstalled."
            )
        }
        if (category != null && category.requiresReplacementBeforeRemoval) {
            if (replacementPackageName.isNullOrBlank() || !isReplacementVerifiedInstalled) {
                return GuardDecision.Blocked(
                    "BLOCKED: Cannot touch stock ${category.displayName} ('$stockPackageName') until the replacement FOSS app is installed and verified."
                )
            }
            if (replacementPackageName.equals(stockPackageName, ignoreCase = true)) {
                return GuardDecision.Blocked(
                    "BLOCKED: Replacement package cannot be identical to stock package '$stockPackageName'."
                )
            }
        }
        return GuardDecision.Allowed
    }

    /**
     * Unconditionally overrides any AI verdict if the target package is on the hardcoded blocklist.
     */
    fun enforceOnVerdict(verdict: DebloatVerdict): DebloatVerdict {
        if (!isCriticalSystemPackage(verdict.packageName)) return verdict
        return verdict.copy(
            risk = DebloatRisk.CRITICAL_BOOTLOOP_RISK,
            summary = "Hardcoded Bootloop Protection Blocklist match. Removing or disabling this package can cause a bootloop or break core Android OS functionality.",
            recommendation = "DO NOT DISABLE OR UNINSTALL. Protected permanently by OpenStore BootloopGuard (cannot be overridden by AI).",
            lockedByGuard = true
        )
    }
}
