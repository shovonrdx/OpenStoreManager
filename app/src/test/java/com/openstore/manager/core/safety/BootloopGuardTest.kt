package com.openstore.manager.core.safety

import com.openstore.manager.domain.model.DebloatRisk
import com.openstore.manager.domain.model.DebloatVerdict
import com.openstore.manager.domain.model.FossCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootloopGuardTest {

    @Test
    fun `critical blocklist packages are permanently protected`() {
        assertTrue(BootloopGuard.isCriticalSystemPackage("com.android.systemui"))
        assertTrue(BootloopGuard.isCriticalSystemPackage("android"))
        assertTrue(BootloopGuard.isCriticalSystemPackage("com.android.settings"))
        assertTrue(BootloopGuard.isCriticalSystemPackage("com.android.systemui.overlay.custom"))
        assertFalse(BootloopGuard.isCriticalSystemPackage("com.google.android.youtube"))
    }

    @Test
    fun `cannot disable critical category stock dialer before replacement is verified`() {
        val blocked = BootloopGuard.checkRemovalSafety(
            stockPackageName = "com.google.android.dialer",
            category = FossCategory.DIALER,
            replacementPackageName = "org.fossify.phone",
            isReplacementVerifiedInstalled = false
        )
        assertTrue(blocked is BootloopGuard.GuardDecision.Blocked)

        val allowed = BootloopGuard.checkRemovalSafety(
            stockPackageName = "com.google.android.dialer",
            category = FossCategory.DIALER,
            replacementPackageName = "org.fossify.phone",
            isReplacementVerifiedInstalled = true
        )
        assertTrue(allowed is BootloopGuard.GuardDecision.Allowed)
    }

    @Test
    fun `ai verdict claiming safe for systemui is unconditionally overridden`() {
        val hallucinatedVerdict = DebloatVerdict(
            packageName = "com.android.systemui",
            risk = DebloatRisk.SAFE_TO_DISABLE,
            summary = "Totally fine to remove",
            recommendation = "Disable it"
        )

        val enforced = BootloopGuard.enforceOnVerdict(hallucinatedVerdict)
        assertEquals(DebloatRisk.CRITICAL_BOOTLOOP_RISK, enforced.risk)
        assertTrue(enforced.lockedByGuard)
    }

    @Test
    fun `non-critical oem bloatware verdict passes through untouched`() {
        val aiVerdict = DebloatVerdict(
            packageName = "com.samsung.android.bixby.agent",
            risk = DebloatRisk.SAFE_TO_DISABLE,
            summary = "Samsung Bixby voice assistant",
            recommendation = "Safe to disable for user 0."
        )

        val enforced = BootloopGuard.enforceOnVerdict(aiVerdict)
        assertEquals(DebloatRisk.SAFE_TO_DISABLE, enforced.risk)
        assertFalse(enforced.lockedByGuard)
    }
}
