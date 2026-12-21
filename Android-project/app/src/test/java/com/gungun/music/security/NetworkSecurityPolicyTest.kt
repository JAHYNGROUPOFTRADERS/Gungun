package com.gungun.music.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NetworkSecurityPolicyTest {

    @Test
    fun allowsHttpsStreamUrls() {
        val result = NetworkSecurityPolicy.validateStreamUrl("https://cdn.example.com/audio/track.m4a?token=abc")
        assertTrue(result is NetworkSecurityPolicy.UrlValidationResult.Allowed)
        assertEquals(false, (result as NetworkSecurityPolicy.UrlValidationResult.Allowed).isLocal)
    }

    @Test
    fun rejectsCleartextHttpStreamUrlsByDefault() {
        val result = NetworkSecurityPolicy.validateStreamUrl("http://cdn.example.com/audio/track.mp3")
        assertTrue(result is NetworkSecurityPolicy.UrlValidationResult.Rejected)
        val reason = (result as NetworkSecurityPolicy.UrlValidationResult.Rejected).reason
        assertTrue(reason.contains("insecure HTTP", ignoreCase = true))
    }

    @Test
    fun allowsLocalMediaUrisForOfflinePlayback() {
        val content = NetworkSecurityPolicy.validateStreamUrl("content://media/external/audio/media/42")
        val file = NetworkSecurityPolicy.validateStreamUrl("file:///storage/emulated/0/Music/song.flac")
        assertTrue(content is NetworkSecurityPolicy.UrlValidationResult.Allowed && content.isLocal)
        assertTrue(file is NetworkSecurityPolicy.UrlValidationResult.Allowed && file.isLocal)
    }

    @Test
    fun rejectsLocalAndJavascriptSchemesForAuthUrls() {
        assertTrue(NetworkSecurityPolicy.validateAuthUrl("file:///etc/passwd") is NetworkSecurityPolicy.UrlValidationResult.Rejected)
        assertTrue(NetworkSecurityPolicy.validateAuthUrl("javascript:alert(1)") is NetworkSecurityPolicy.UrlValidationResult.Rejected)
        assertTrue(NetworkSecurityPolicy.validateAuthUrl("http://accounts.example.com/login") is NetworkSecurityPolicy.UrlValidationResult.Rejected)
        assertTrue(NetworkSecurityPolicy.validateAuthUrl("https://accounts.example.com/login") is NetworkSecurityPolicy.UrlValidationResult.Allowed)
    }

    @Test
    fun rejectsHttpsToHttpDowngradeRedirect() {
        val result = NetworkSecurityPolicy.validateRedirect(
            fromUrl = "https://stream.example.com/start",
            toUrl = "http://stream.example.com/downgraded"
        )
        assertTrue(result is NetworkSecurityPolicy.UrlValidationResult.Rejected)
        assertTrue(
            (result as NetworkSecurityPolicy.UrlValidationResult.Rejected).reason
                .contains("downgrade", ignoreCase = true)
        )
    }

    @Test
    fun allowsHttpsToHttpsRedirectAndDetectsCrossOrigin() {
        val same = NetworkSecurityPolicy.validateRedirect(
            fromUrl = "https://a.example.com/1",
            toUrl = "https://a.example.com:443/2"
        )
        assertTrue(same is NetworkSecurityPolicy.UrlValidationResult.Allowed)
        assertEquals(false, NetworkSecurityPolicy.isCrossOrigin("https://a.example.com/1", "https://a.example.com:443/2"))
        assertEquals(true, NetworkSecurityPolicy.isCrossOrigin("https://a.example.com/1", "https://b.example.net/2"))
    }

    @Test
    fun rejectsMalformedUrlsAndEmbeddedCredentials() {
        assertTrue(NetworkSecurityPolicy.validateStreamUrl("") is NetworkSecurityPolicy.UrlValidationResult.Rejected)
        assertTrue(NetworkSecurityPolicy.validateStreamUrl("ht tp://bad url") is NetworkSecurityPolicy.UrlValidationResult.Rejected)
        assertTrue(
            NetworkSecurityPolicy.validateStreamUrl("https://user:secret@cdn.example.com/track.mp3")
                is NetworkSecurityPolicy.UrlValidationResult.Rejected
        )
        assertTrue(
            NetworkSecurityPolicy.validateAuthUrl("https://user:secret@accounts.example.com/login")
                is NetworkSecurityPolicy.UrlValidationResult.Rejected
        )
    }

    @Test
    fun sanitizesUrlsBeforeLogging() {
        val sanitized = NetworkSecurityPolicy.sanitizeUrlForLogging(
            "https://user:pass@cdn.example.com:8443/audio?token=supersecret&sig=123#frag"
        )
        assertEquals("https://cdn.example.com:8443/...", sanitized)
        assertEquals("<invalid-url>", NetworkSecurityPolicy.sanitizeUrlForLogging("not a valid url"))
    }

    @Test
    fun networkSecurityConfigDisablesCleartextGlobally() {
        val configFile = File("src/main/res/xml/network_security_config.xml")
        assertTrue("network_security_config.xml must exist", configFile.isFile)
        val xml = configFile.readText()
        assertTrue(xml.contains("""cleartextTrafficPermitted="false""""))
        assertTrue(!xml.contains("""cleartextTrafficPermitted="true""""))
    }

    @Test
    fun backupRulesExcludeSharedPrefsAndManifestHasHardening() {
        val backupRules = File("src/main/res/xml/backup_rules.xml").readText()
        val extractionRules = File("src/main/res/xml/data_extraction_rules.xml").readText()
        val manifest = File("src/main/AndroidManifest.xml").readText()

        assertTrue(backupRules.contains("""<exclude domain="sharedpref" path="." />"""))
        assertTrue(extractionRules.contains("""<cloud-backup>"""))
        assertTrue(extractionRules.contains("""<device-transfer>"""))
        assertTrue(extractionRules.contains("""<exclude domain="sharedpref" path="." />"""))

        assertTrue(manifest.contains("""android:networkSecurityConfig="@xml/network_security_config""""))
        assertTrue(manifest.contains("""android:fullBackupContent="@xml/backup_rules""""))
        assertTrue(manifest.contains("""android:dataExtractionRules="@xml/data_extraction_rules""""))
        assertTrue(manifest.contains("RECEIVE_BOOT_COMPLETED"))
        assertTrue(manifest.contains("DiagnosticsReceiver"))
        assertTrue(manifest.contains("""tools:node="remove""""))
        assertTrue(manifest.contains("""android:maxSdkVersion="32""""))
        assertTrue(manifest.contains("FOREGROUND_SERVICE_MEDIA_PLAYBACK"))
        assertTrue(manifest.contains("INTERNET"))
        assertTrue(manifest.contains("READ_MEDIA_AUDIO"))
    }
}
