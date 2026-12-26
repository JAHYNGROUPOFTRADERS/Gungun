// :core — platform-independent Stereo core (Phase 1 of the approved
// Kotlin Multiplatform plan). Pure Kotlin/JVM today so the Android app can
// depend on it without risk; the code has no Android imports and is written
// to move into a KMP commonMain source set in a later phase, where the
// desktop (Linux/Windows) target will reuse it unchanged.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

tasks.test {
    useJUnit()
}
