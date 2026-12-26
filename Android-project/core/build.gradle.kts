// :core — platform-independent Stereo core (Phase 1 of the approved
// Kotlin Multiplatform plan). Pure Kotlin/JVM today so the Android app can
// depend on it without risk; the code has no Android imports and is written
// to move into a KMP commonMain source set in a later phase, where the
// desktop (Linux/Windows) target will reuse it unchanged.
import org.gradle.api.tasks.testing.Test

plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-library`
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    // StereoPlayer exposes StateFlow in its public API
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

tasks.withType<Test>().configureEach {
    useJUnit()
}
