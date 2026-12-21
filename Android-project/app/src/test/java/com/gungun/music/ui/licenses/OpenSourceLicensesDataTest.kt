package com.gungun.music.ui.licenses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenSourceLicensesDataTest {

    @Test
    fun catalogContainsExpectedVerifiedDependencies() {
        val ids = OpenSourceLicensesCatalog.entries.map { it.id }.toSet()
        assertTrue(ids.contains("androidx-media3"))
        assertTrue(ids.contains("androidx-compose"))
        assertTrue(ids.contains("androidx-room"))
        assertTrue(ids.contains("androidx-datastore"))
        assertTrue(ids.contains("androidx-work"))
        assertTrue(ids.contains("retrofit"))
        assertTrue(ids.contains("okhttp"))
        assertTrue(ids.contains("coil"))
        assertTrue(ids.contains("kotlin-stdlib"))
        assertTrue(ids.contains("kotlinx-coroutines"))
        assertTrue(ids.contains("echo-common-android"))
        assertTrue(ids.contains("junit"))
    }

    @Test
    fun everyEntryHasCompleteMetadataAndOfflineLicenseText() {
        assertTrue(OpenSourceLicensesCatalog.entries.isNotEmpty())
        val uniqueIds = HashSet<String>()
        for (entry in OpenSourceLicensesCatalog.entries) {
            assertTrue("Duplicate id: ${entry.id}", uniqueIds.add(entry.id))
            assertTrue(entry.name.isNotBlank())
            assertTrue(entry.version.isNotBlank())
            assertTrue(entry.developer.isNotBlank())
            assertTrue(entry.licenseId.isNotBlank())
            assertTrue(entry.licenseName.isNotBlank())
            assertTrue(entry.sourceUrl.startsWith("https://") || entry.sourceUrl.startsWith("http://"))
            val text = LicenseTexts.resolve(entry.licenseTextKey)
            assertFalse(
                "Offline license text missing for ${entry.id} (${entry.licenseTextKey})",
                text.contains("Full license text is not bundled")
            )
        }
    }

    @Test
    fun removedExtensionsAreMarkedAsNotBundled() {
        val removed = OpenSourceLicensesCatalog.entries.filter {
            it.id.startsWith("removed-")
        }
        assertEquals(3, removed.size)
        removed.forEach { entry ->
            assertEquals(DependencyDistribution.REMOVED_EXTENSION, entry.distribution)
        }
    }

    @Test
    fun searchFiltersByNameLicenseAndDeveloper() {
        assertEquals(OpenSourceLicensesCatalog.entries.size, OpenSourceLicensesCatalog.filter("").size)
        assertTrue(OpenSourceLicensesCatalog.filter("Media3").any { it.id == "androidx-media3" })
        assertTrue(OpenSourceLicensesCatalog.filter("UPL").any { it.id == "echo-common-android" })
        assertTrue(OpenSourceLicensesCatalog.filter("JetBrains").isNotEmpty())
        assertTrue(OpenSourceLicensesCatalog.filter("nonexistent-xyz-123").isEmpty())
    }
}
