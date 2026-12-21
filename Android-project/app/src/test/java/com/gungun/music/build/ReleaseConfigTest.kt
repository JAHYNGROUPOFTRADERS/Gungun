package com.gungun.music.build

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReleaseConfigTest {

    @Test
    fun releaseBuildEnablesMinificationAndResourceShrinkingWithoutHardcodedSecrets() {
        val gradleFile = File("build.gradle.kts")
        assertTrue("Missing app/build.gradle.kts", gradleFile.isFile)
        val content = gradleFile.readText()

        assertTrue(content.contains("isMinifyEnabled = true"))
        assertTrue(content.contains("isShrinkResources = true"))
        assertTrue(content.contains("proguard-rules.pro"))
        assertTrue(content.contains("localeFilters += listOf(\"en\", \"hi\")"))
        assertFalse(content.contains("storePassword = \""))
        assertFalse(content.contains("keyPassword = \""))
    }

    @Test
    fun proguardRulesProtectEchoRoomAndMedia3Boundaries() {
        val proguardFile = File("proguard-rules.pro")
        assertTrue("Missing proguard-rules.pro", proguardFile.isFile)
        val content = proguardFile.readText()

        assertTrue(content.contains("dev.brahmkshatriya.echo.common"))
        assertTrue(content.contains("GungunMusicExtension"))
        assertTrue(content.contains("androidx.room.Entity"))
        assertTrue(content.contains("GungunPlaybackService"))
    }
}
