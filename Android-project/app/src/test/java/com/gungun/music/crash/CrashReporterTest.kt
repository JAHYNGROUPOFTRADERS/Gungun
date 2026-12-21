package com.gungun.music.crash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashReporterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun redactorStripsTokensCookiesUrlsPathsAndEmails() {
        val raw = buildString {
            appendLine("Authorization: Bearer secret_token_123456")
            appendLine("Cookie: SAPISID=abc123; SID=xyz789")
            appendLine("url=https://audio.example.com/private/track.m4a?token=supersecret&uid=42")
            appendLine("file=/storage/emulated/0/Music/MySong.mp3")
            appendLine("uri=content://media/external/audio/media/999")
            appendLine("jwt=eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U")
            appendLine("user=listener@example.com")
        }
        val redacted = SensitiveDataRedactor.redact(raw)

        assertFalse(redacted.contains("secret_token_123456"))
        assertFalse(redacted.contains("abc123"))
        assertFalse(redacted.contains("xyz789"))
        assertFalse(redacted.contains("supersecret"))
        assertFalse(redacted.contains("MySong.mp3"))
        assertFalse(redacted.contains("media/999"))
        assertFalse(redacted.contains("dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U"))
        assertFalse(redacted.contains("listener@example.com"))
    }

    @Test
    fun disabledByDefaultAndWhenEndpointIsMissing() {
        val dir = tempFolder.newFolder("reports_disabled")
        val reporter = CrashReporter(
            reportsDir = dir,
            endpoint = "",
            appVersionName = "1.0.0",
            appVersionCode = 1,
            buildType = "release",
            sdkInt = 35,
            deviceManufacturer = "Test",
            deviceModel = "Device"
        )
        assertFalse(reporter.isConsentEnabled())
        assertFalse(reporter.isEndpointConfigured)
        assertFalse(reporter.isActive)
        assertFalse(reporter.handleCrash(IllegalStateException("boom")))
        assertEquals(0, reporter.pendingReportCount())

        // Even with consent enabled, missing endpoint keeps reporting inactive.
        reporter.setConsentEnabled(true)
        assertFalse(reporter.isActive)
        assertFalse(reporter.handleCrash(IllegalStateException("boom")))
        assertEquals(0, reporter.pendingReportCount())
    }

    @Test
    fun consentEnabledWithHttpsEndpointPersistsOfflineAndFlushes() {
        val dir = tempFolder.newFolder("reports_enabled")
        var acceptUpload = false
        val received = mutableListOf<String>()
        val fakeTransport = object : CrashReportTransport {
            override fun send(endpoint: String, jsonBody: String): Boolean {
                if (!acceptUpload) return false
                received += jsonBody
                return true
            }
        }
        val reporter = CrashReporter(
            reportsDir = dir,
            endpoint = "https://crash.example.invalid/ingest",
            appVersionName = "1.0.0",
            appVersionCode = 1,
            buildType = "release",
            sdkInt = 35,
            deviceManufacturer = "TestMfg",
            deviceModel = "TestModel",
            transport = fakeTransport
        )
        reporter.setConsentEnabled(true)
        assertTrue(reporter.isActive)

        assertTrue(reporter.handleCrash(RuntimeException("Bearer mySecretToken123456")))
        assertEquals(1, reporter.pendingReportCount())

        // Offline: flush fails silently and keeps report queued.
        assertEquals(0, reporter.flushPendingReports())
        assertEquals(1, reporter.pendingReportCount())

        // Online: flush succeeds and deletes queued report.
        acceptUpload = true
        assertEquals(1, reporter.flushPendingReports())
        assertEquals(0, reporter.pendingReportCount())
        assertEquals(1, received.size)
        assertFalse(received.first().contains("mySecretToken123456"))
        assertFalse(received.first().contains("songTitle"))
        assertFalse(received.first().contains("history"))
    }
}
