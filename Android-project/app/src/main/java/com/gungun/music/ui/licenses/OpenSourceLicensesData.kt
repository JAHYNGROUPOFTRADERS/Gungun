package com.gungun.music.ui.licenses

/**
 * Distribution category for a third-party dependency in Gungun Music.
 */
enum class DependencyDistribution(val label: String) {
    APP_PRODUCTION("Bundled in app"),
    APP_TRANSITIVE("Transitive dependency"),
    TEST_ONLY("Test only"),
    REMOVED_EXTENSION("Removed extension (not bundled)")
}

/**
 * Verified third-party attribution entry.
 *
 * Every version, license identifier, and source URL in [OpenSourceLicensesCatalog]
 * is backed by `Android-project/gradle/libs.versions.toml`, `app/build.gradle.kts`,
 * or Maven POM metadata inspected in the repository/build cache.
 */
data class LicenseEntry(
    val id: String,
    val name: String,
    val version: String,
    val developer: String,
    val licenseId: String,
    val licenseName: String,
    val licenseUrl: String,
    val sourceUrl: String,
    val distribution: DependencyDistribution,
    val licenseTextKey: String,
    val notes: String? = null
)

object LicenseTexts {
    const val APACHE_2 = "APACHE-2.0"
    const val EPL_1 = "EPL-1.0"
    const val BSD_3_PROTOBUF = "BSD-3-PROTOBUF"
    const val UPL_ECHO = "UPL-ECHO"
    const val UNBUNDLED_NOTICE = "UNBUNDLED-NOTICE"

    private val texts: Map<String, String> = mapOf(
        APACHE_2 to """
            Apache License
            Version 2.0, January 2004
            http://www.apache.org/licenses/

            TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION

            Licensed under the Apache License, Version 2.0 (the "License");
            you may not use this file except in compliance with the License.
            You may obtain a copy of the License at

                http://www.apache.org/licenses/LICENSE-2.0

            Unless required by applicable law or agreed to in writing, software
            distributed under the License is distributed on an "AS IS" BASIS,
            WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
            See the License for the specific language governing permissions and
            limitations under the License.
        """.trimIndent(),

        EPL_1 to """
            Eclipse Public License - v 1.0

            This program and the accompanying materials are made available under the
            terms of the Eclipse Public License v1.0 which accompanies this distribution,
            and is available at https://www.eclipse.org/legal/epl-v10.html.

            Distribution is provided on an "AS IS" BASIS, WITHOUT WARRANTIES OR
            CONDITIONS OF ANY KIND, either express or implied.
        """.trimIndent(),

        BSD_3_PROTOBUF to """
            Protocol Buffers (protobuf-java) — BSD 3-Clause License Notice

            Copyright 2008 Google Inc. All rights reserved.

            NOTE: The Maven POM for com.google.protobuf:protobuf-java:4.32.0 omits a
            <licenses> block. Upstream Protocol Buffers is distributed under the
            BSD 3-Clause License:
            https://github.com/protocolbuffers/protobuf/blob/main/LICENSE

            Verify the exact bundled license text before production distribution.
        """.trimIndent(),

        UPL_ECHO to """
            Unabandon Public License (UPL) — Echo Common Library Notice

            Artifact: dev.brahmkshatriya.echo:common-android:1.0.0
            Developer: Shivam (brahmkshatriya)
            Repository: https://github.com/brahmkshatriya/echo
            Declared license URL: https://github.com/brahmkshatriya/echo/blob/main/LICENSE.md

            Summary (verified from POM metadata & upstream repository documentation):
            The Unabandon Public License (UPL) incorporates the terms of the GNU General
            Public License Version 3 (GPLv3) and adds a Public Source Requirement requiring
            source code for distributed derivative works to remain publicly accessible.

            LEGAL REVIEW REQUIRED:
            This summary is NOT a legal determination and does NOT include the full upstream
            LICENSE.md text (which must be fetched at the exact pinned revision and reviewed
            by qualified intellectual-property counsel before distribution).
        """.trimIndent(),

        UNBUNDLED_NOTICE to """
            NOT BUNDLED IN PRODUCTION

            This extension package was removed from Android-project/app/src/main/assets/extensions/
            and is no longer automatically seeded or shipped in production APK/AAB builds.
            See PROJECT_AUDIT.md and THIRD_PARTY_DEPENDENCY_INVENTORY.md for details.
        """.trimIndent()
    )

    fun resolve(key: String): String {
        return texts[key] ?: "Full license text is not bundled. Please consult the linked repository."
    }
}

object OpenSourceLicensesCatalog {

    val entries: List<LicenseEntry> = listOf(
        LicenseEntry(
            id = "androidx-media3",
            name = "AndroidX Media3 (ExoPlayer, Session, UI)",
            version = "1.11.0",
            developer = "Google / Android Open Source Project",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://github.com/androidx/media",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.APACHE_2
        ),
        LicenseEntry(
            id = "androidx-compose",
            name = "Jetpack Compose (BOM & Material 3)",
            version = "2026.11.01",
            developer = "Google / Android Open Source Project",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://developer.android.com/jetpack/compose",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.APACHE_2
        ),
        LicenseEntry(
            id = "androidx-core-ktx",
            name = "AndroidX Core KTX",
            version = "1.20.0",
            developer = "Google / Android Open Source Project",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://developer.android.com/jetpack/androidx/releases/core",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.APACHE_2
        ),
        LicenseEntry(
            id = "androidx-lifecycle",
            name = "AndroidX Lifecycle (Runtime KTX & Compose)",
            version = "2.11.1",
            developer = "Google / Android Open Source Project",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://developer.android.com/jetpack/androidx/releases/lifecycle",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.APACHE_2
        ),
        LicenseEntry(
            id = "androidx-activity-compose",
            name = "AndroidX Activity Compose",
            version = "1.13.1",
            developer = "Google / Android Open Source Project",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://developer.android.com/jetpack/androidx/releases/activity",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.APACHE_2
        ),
        LicenseEntry(
            id = "androidx-navigation-compose",
            name = "AndroidX Navigation Compose",
            version = "2.10.2",
            developer = "Google / Android Open Source Project",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://developer.android.com/jetpack/androidx/releases/navigation",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.APACHE_2
        ),
        LicenseEntry(
            id = "androidx-room",
            name = "AndroidX Room (Runtime & KTX)",
            version = "2.8.5",
            developer = "Google / Android Open Source Project",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://developer.android.com/jetpack/androidx/releases/room",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.APACHE_2
        ),
        LicenseEntry(
            id = "androidx-datastore",
            name = "AndroidX DataStore Preferences",
            version = "1.2.1",
            developer = "Google / Android Open Source Project",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://developer.android.com/jetpack/androidx/releases/datastore",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.APACHE_2
        ),
        LicenseEntry(
            id = "androidx-work",
            name = "AndroidX WorkManager Runtime KTX",
            version = "2.12.0",
            developer = "Google / Android Open Source Project",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://developer.android.com/jetpack/androidx/releases/work",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.APACHE_2
        ),
        LicenseEntry(
            id = "kotlin-stdlib",
            name = "Kotlin Standard Library",
            version = "2.3.20",
            developer = "JetBrains s.r.o.",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://github.com/JetBrains/kotlin",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.APACHE_2
        ),
        LicenseEntry(
            id = "kotlinx-coroutines",
            name = "Kotlinx Coroutines (Core & Android)",
            version = "1.11.0",
            developer = "JetBrains s.r.o.",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://github.com/Kotlin/kotlinx.coroutines",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.APACHE_2
        ),
        LicenseEntry(
            id = "kotlinx-serialization",
            name = "Kotlinx Serialization JSON",
            version = "1.9.0",
            developer = "JetBrains s.r.o.",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://github.com/Kotlin/kotlinx.serialization",
            distribution = DependencyDistribution.APP_TRANSITIVE,
            licenseTextKey = LicenseTexts.APACHE_2,
            notes = "Transitive via dev.brahmkshatriya.echo:common-android:1.0.0"
        ),
        LicenseEntry(
            id = "coil",
            name = "Coil 3 (Compose & OkHttp Network)",
            version = "3.7.0",
            developer = "Coil Contributors",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://github.com/coil-kt/coil",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.APACHE_2
        ),
        LicenseEntry(
            id = "retrofit",
            name = "Retrofit & Gson Converter",
            version = "3.0.0",
            developer = "Square, Inc.",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://github.com/square/retrofit",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.APACHE_2
        ),
        LicenseEntry(
            id = "okhttp",
            name = "OkHttp (Android)",
            version = "5.1.0",
            developer = "Square, Inc.",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://square.github.io/okhttp/",
            distribution = DependencyDistribution.APP_TRANSITIVE,
            licenseTextKey = LicenseTexts.APACHE_2,
            notes = "Transitive via Echo common-android:1.0.0 and Coil 3"
        ),
        LicenseEntry(
            id = "gson",
            name = "Google Gson",
            version = "2.13.1",
            developer = "Google Inc.",
            licenseId = "Apache-2.0",
            licenseName = "Apache License 2.0",
            licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
            sourceUrl = "https://github.com/google/gson",
            distribution = DependencyDistribution.APP_TRANSITIVE,
            licenseTextKey = LicenseTexts.APACHE_2,
            notes = "Transitive via retrofit converter-gson (cached versions: 2.11.0, 2.13.1)"
        ),
        LicenseEntry(
            id = "protobuf-java",
            name = "Protocol Buffers (protobuf-java)",
            version = "4.32.0",
            developer = "Google Inc.",
            licenseId = "BSD-3-Clause (verify)",
            licenseName = "BSD 3-Clause License (POM omits license block)",
            licenseUrl = "https://github.com/protocolbuffers/protobuf/blob/main/LICENSE",
            sourceUrl = "https://github.com/protocolbuffers/protobuf",
            distribution = DependencyDistribution.APP_TRANSITIVE,
            licenseTextKey = LicenseTexts.BSD_3_PROTOBUF,
            notes = "Transitive via dev.brahmkshatriya.echo:common-android:1.0.0"
        ),
        LicenseEntry(
            id = "echo-common-android",
            name = "Echo Common Library (common-android)",
            version = "1.0.0",
            developer = "Shivam (brahmkshatriya)",
            licenseId = "UPL / GPLv3",
            licenseName = "Unabandon Public License (incorporates GPLv3)",
            licenseUrl = "https://github.com/brahmkshatriya/echo/blob/main/LICENSE.md",
            sourceUrl = "https://github.com/brahmkshatriya/echo",
            distribution = DependencyDistribution.APP_PRODUCTION,
            licenseTextKey = LicenseTexts.UPL_ECHO,
            notes = "REQUIRES LEGAL REVIEW: Copyleft / Public Source Requirement. Full LICENSE.md must be reviewed before distribution."
        ),
        LicenseEntry(
            id = "junit",
            name = "JUnit 4",
            version = "4.13.2",
            developer = "JUnit Team",
            licenseId = "EPL-1.0",
            licenseName = "Eclipse Public License 1.0",
            licenseUrl = "https://www.eclipse.org/legal/epl-v10.html",
            sourceUrl = "https://github.com/junit-team/junit4",
            distribution = DependencyDistribution.TEST_ONLY,
            licenseTextKey = LicenseTexts.EPL_1
        ),
        LicenseEntry(
            id = "removed-saavn-extension",
            name = "saavn_music.eapk (Removed)",
            version = "vc2c45d2",
            developer = "TAbhishekkumar6",
            licenseId = "Unknown / Removed",
            licenseName = "Removed from production assets",
            licenseUrl = "https://github.com/TAbhishekkumar6/Echo-Saavn-Extension",
            sourceUrl = "https://github.com/TAbhishekkumar6/Echo-Saavn-Extension",
            distribution = DependencyDistribution.REMOVED_EXTENSION,
            licenseTextKey = LicenseTexts.UNBUNDLED_NOTICE,
            notes = "Unofficial JioSaavn API extension removed from assets/extensions/."
        ),
        LicenseEntry(
            id = "removed-youtube-extension",
            name = "youtube_music.eapk (Removed)",
            version = "vba0fa73",
            developer = "TAbhishekkumar6",
            licenseId = "Unknown / Removed",
            licenseName = "Removed from production assets (bundled jsoup MIT)",
            licenseUrl = "https://github.com/TAbhishekkumar6/Eco-Youtube_Music",
            sourceUrl = "https://github.com/TAbhishekkumar6/Eco-Youtube_Music",
            distribution = DependencyDistribution.REMOVED_EXTENSION,
            licenseTextKey = LicenseTexts.UNBUNDLED_NOTICE,
            notes = "Removed from assets/extensions/. Contained Rhino, jsoup (MIT), Ktor, NewPipeExtractor/SignatureCipher."
        ),
        LicenseEntry(
            id = "removed-echodown-extension",
            name = "echodown.eapk (Removed / Quarantined)",
            version = "v2286751",
            developer = "Unverified (manifest metadata unreliable)",
            licenseId = "Unknown / Quarantined",
            licenseName = "Removed from production assets pending review",
            licenseUrl = "https://github.com/LuftVerbot/echo-echodown-extension",
            sourceUrl = "https://github.com/LuftVerbot/echo-echodown-extension",
            distribution = DependencyDistribution.REMOVED_EXTENSION,
            licenseTextKey = LicenseTexts.UNBUNDLED_NOTICE,
            notes = "Removed from assets/extensions/. Contained FFmpegKit arm64-v8a .so libs, BouncyCastle, and pywidevine license_protocol.proto."
        )
    )

    fun filter(query: String): List<LicenseEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return entries
        return entries.filter { entry ->
            entry.name.lowercase().contains(q) ||
                entry.developer.lowercase().contains(q) ||
                entry.licenseId.lowercase().contains(q) ||
                entry.licenseName.lowercase().contains(q) ||
                entry.version.lowercase().contains(q) ||
                entry.id.lowercase().contains(q)
        }
    }
}
