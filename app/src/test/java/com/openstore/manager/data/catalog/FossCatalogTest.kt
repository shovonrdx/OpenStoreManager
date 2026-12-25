package com.openstore.manager.data.catalog

import com.openstore.manager.core.safety.BootloopGuard
import com.openstore.manager.core.safety.CommandSanitizer
import com.openstore.manager.domain.model.FossCategory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FossCatalogTest {

    @Test
    fun `all 10 required FOSS categories are populated`() {
        FossCategory.entries.forEach { category ->
            val apps = FossCatalog.byCategory(category)
            assertTrue("Category ${category.displayName} must contain at least 1 FOSS app", apps.isNotEmpty())
        }
    }

    @Test
    fun `catalog entries have valid package names, github slugs, and never target blocklisted packages`() {
        val ids = mutableSetOf<String>()
        FossCatalog.APPS.forEach { app ->
            assertTrue("Duplicate app id: ${app.id}", ids.add(app.id))
            assertTrue("Invalid packageName: ${app.packageName}", CommandSanitizer.isValidPackageName(app.packageName))
            assertTrue("Missing GitHub owner for ${app.id}", app.githubOwner.isNotBlank())
            assertTrue("Missing GitHub repo for ${app.id}", app.githubRepo.isNotBlank())

            app.stockEquivalents.forEach { stockPkg ->
                assertTrue("Invalid stock equivalent $stockPkg in ${app.id}", CommandSanitizer.isValidPackageName(stockPkg))
                assertFalse(
                    "Stock equivalent $stockPkg in ${app.id} must not be on BootloopGuard blocklist",
                    BootloopGuard.isCriticalSystemPackage(stockPkg)
                )
            }
        }
    }
}
