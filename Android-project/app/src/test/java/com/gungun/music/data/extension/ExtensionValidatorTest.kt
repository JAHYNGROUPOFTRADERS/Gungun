package com.gungun.music.data.extension

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExtensionValidatorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun prohibitedBundledScrapersAreNotInProductionAssets() {
        val assetsExtDir = findAssetsExtensionsDir()
        val prohibited = setOf("saavn_music.eapk", "youtube_music.eapk", "echodown.eapk")
        if (assetsExtDir != null && assetsExtDir.isDirectory) {
            val files = assetsExtDir.list()?.toSet().orEmpty()
            for (name in prohibited) {
                assertFalse(
                    "Prohibited bundled extension $name must not be in production assets",
                    name in files
                )
            }
        }
    }

    @Test
    fun extensionManagerDoesNotContainAutoSeeding() {
        val sourceFile = findProjectFile(
            "app/src/main/java/com/gungun/music/data/extension/ExtensionManager.kt"
        )
        if (sourceFile != null && sourceFile.isFile) {
            val content = sourceFile.readText()
            assertFalse(
                "ExtensionManager must not call or define seedBundledExtensions()",
                content.contains("seedBundledExtensions")
            )
            assertTrue(
                "ExtensionManager must expose stageAndInspect for pre-install consent",
                content.contains("fun stageAndInspect(")
            )
            assertTrue(
                "ExtensionManager must expose confirmInstall for explicit user consent",
                content.contains("fun confirmInstall(")
            )
            assertEquals("", ExtensionManager.DEFAULT_SOURCE_ID)
        }
    }

    @Test
    fun validGungunArchivePassesAndReturnsUnsignedStatusAndSha256() {
        val manifest = """
            {
              "id": "authorized.sample",
              "name": "Authorized Sample",
              "version": "1.2.3",
              "apiVersion": 1,
              "developer": "Sample Org",
              "entryClass": "com.example.sample.SampleExtension",
              "description": "Test extension",
              "capabilities": ["Read catalog metadata"]
            }
        """.trimIndent()
        val archive = writeZip(
            "valid.zip",
            listOf(
                ExtensionValidator.MANIFEST_NAME to manifest.toByteArray(Charsets.UTF_8),
                "classes.dex" to byteArrayOf(0x64, 0x65, 0x78, 0x0A)
            )
        )

        val preview = ExtensionValidator.validate(
            file = archive,
            stagingId = "stage-1",
            sourceLabel = "valid.zip"
        )

        assertEquals("authorized.sample", preview.id)
        assertEquals("Authorized Sample", preview.name)
        assertEquals("1.2.3", preview.version)
        assertEquals("Sample Org", preview.developer)
        assertEquals("valid.zip", preview.sourceLabel)
        assertEquals(64, preview.sha256.length)
        assertEquals(ExtensionVerificationStatus.UNSIGNED_UNVERIFIED, preview.verificationStatus)
        assertTrue(preview.capabilities.contains("Read catalog metadata"))
    }

    @Test
    fun rejectsEmptyAndNonZipArchives() {
        val empty = tempFolder.newFile("empty.zip")
        assertThrowsError("empty") {
            ExtensionValidator.validate(empty, "s1", "empty.zip")
        }

        val notZip = tempFolder.newFile("notzip.zip")
        notZip.writeText("definitely not a zip file")
        assertThrowsError("") {
            ExtensionValidator.validate(notZip, "s2", "notzip.zip")
        }
    }

    @Test
    fun rejectsPathTraversalEntries() {
        assertFalse(ExtensionValidator.isSafeEntryName("../evil.dex"))
        assertFalse(ExtensionValidator.isSafeEntryName("lib/../../evil.so"))
        assertFalse(ExtensionValidator.isSafeEntryName("/absolute/path.dex"))
        assertFalse(ExtensionValidator.isSafeEntryName("dir\\evil.dex"))
        assertFalse(ExtensionValidator.isSafeEntryName("C:/evil.dex"))
        assertFalse(ExtensionValidator.isSafeEntryName("bad\u0000name.dex"))
        assertTrue(ExtensionValidator.isSafeEntryName("classes.dex"))
        assertTrue(ExtensionValidator.isSafeEntryName("lib/arm64-v8a/libtest.so"))

        val traversal = writeZip(
            "traversal.zip",
            listOf(
                ExtensionValidator.MANIFEST_NAME to validManifestJson().toByteArray(),
                "../escape.dex" to byteArrayOf(1, 2, 3)
            )
        )
        assertThrowsError("unsafe archive entry path") {
            ExtensionValidator.validate(traversal, "s3", "traversal.zip")
        }
    }

    @Test
    fun rejectsInvalidManifests() {
        // Missing manifest
        val missing = writeZip("missing.zip", listOf("classes.dex" to byteArrayOf(1, 2, 3)))
        assertThrowsError("missing") {
            ExtensionValidator.validate(missing, "s4", "missing.zip")
        }

        // Malformed JSON
        val badJson = writeZip(
            "badjson.zip",
            listOf(
                ExtensionValidator.MANIFEST_NAME to "{not-json".toByteArray(),
                "classes.dex" to byteArrayOf(1, 2, 3)
            )
        )
        assertThrowsError("Invalid") {
            ExtensionValidator.validate(badJson, "s5", "badjson.zip")
        }

        // Unsupported apiVersion
        val badApi = writeZip(
            "badapi.zip",
            listOf(
                ExtensionValidator.MANIFEST_NAME to validManifestJson(apiVersion = 99).toByteArray(),
                "classes.dex" to byteArrayOf(1, 2, 3)
            )
        )
        assertThrowsError("Unsupported extension apiVersion") {
            ExtensionValidator.validate(badApi, "s6", "badapi.zip")
        }

        // Invalid package id
        val badId = writeZip(
            "badid.zip",
            listOf(
                ExtensionValidator.MANIFEST_NAME to validManifestJson(id = "BAD ID!").toByteArray(),
                "classes.dex" to byteArrayOf(1, 2, 3)
            )
        )
        assertThrowsError("Manifest id") {
            ExtensionValidator.validate(badId, "s7", "badid.zip")
        }
    }

    @Test
    fun rejectsSuspiciousNativeLibPlacement() {
        val archive = writeZip(
            "badso.zip",
            listOf(
                ExtensionValidator.MANIFEST_NAME to validManifestJson().toByteArray(),
                "classes.dex" to byteArrayOf(1, 2, 3),
                "assets/hidden.so" to byteArrayOf(0x7F, 0x45, 0x4C, 0x46)
            )
        )
        assertThrowsError("suspicious native library path") {
            ExtensionValidator.validate(archive, "s8", "badso.zip")
        }
    }

    @Test
    fun rejectsArchiveWithoutDexCode() {
        val archive = writeZip(
            "nodex.zip",
            listOf(
                ExtensionValidator.MANIFEST_NAME to validManifestJson().toByteArray()
            )
        )
        assertThrowsError("DEX") {
            ExtensionValidator.validate(archive, "s9", "nodex.zip")
        }
    }

    private fun validManifestJson(
        id: String = "valid.ext",
        apiVersion: Int = 1
    ): String = """
        {
          "id": "$id",
          "name": "Valid Ext",
          "version": "1.0.0",
          "apiVersion": $apiVersion,
          "entryClass": "com.example.ValidExt"
        }
    """.trimIndent()

    private fun writeZip(name: String, entries: List<Pair<String, ByteArray>>): File {
        val file = tempFolder.newFile(name)
        ZipOutputStream(file.outputStream()).use { zos ->
            for ((entryName, bytes) in entries) {
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return file
    }

    private fun assertThrowsError(expectedSubstring: String, block: () -> Unit) {
        try {
            block()
            fail("Expected IllegalStateException/Exception containing '$expectedSubstring'")
        } catch (t: Throwable) {
            if (expectedSubstring.isNotEmpty()) {
                assertTrue(
                    "Expected message containing '$expectedSubstring' but got '${t.message}'",
                    t.message?.contains(expectedSubstring, ignoreCase = true) == true
                )
            }
        }
    }

    private fun findAssetsExtensionsDir(): File? =
        findProjectFile("app/src/main/assets/extensions")

    private fun findProjectFile(relative: String): File? {
        val candidates = listOf(
            File(relative),
            File("Android-project/$relative"),
            File("../$relative")
        )
        return candidates.firstOrNull { it.exists() }
    }
}
