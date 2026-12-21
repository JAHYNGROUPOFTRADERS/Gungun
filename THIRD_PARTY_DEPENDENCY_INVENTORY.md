# THIRD_PARTY_DEPENDENCY_INVENTORY.md — Gungun Music

**Verification Method:** Versions and licenses below were verified directly from:
1. `Android-project/gradle/libs.versions.toml`
2. `Android-project/app/build.gradle.kts`
3. Maven `.pom` files in `~/.gradle/caches/modules-2/files-2.1/`
4. Binary archive inspection of removed `.eapk` files (via Git commit `0eb1f85`).

> **Note:** No license is guessed. Where a POM omits license metadata or full license text requires legal review, it is explicitly flagged.

## 1. Direct App Dependencies (Production)

| Library | Exact Version | Developer / Project | License ID | Source Repository | Bundled in Prod | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| `androidx.media3:*` (`exoplayer`, `session`, `ui`, `ui-compose-material3`) | `1.11.0` | Google / AOSP | `Apache-2.0` | https://github.com/androidx/media | Yes | Verified from POM |
| `androidx.compose:compose-bom` (ui, graphics, material3, material-icons-extended) | `2026.11.01` | Google / AOSP | `Apache-2.0` | https://developer.android.com/jetpack/compose | Yes | `ui-tooling` is `debugImplementation` only |
| `androidx.core:core-ktx` | `1.20.0` | Google / AOSP | `Apache-2.0` | https://developer.android.com/jetpack/androidx/releases/core | Yes | Verified |
| `androidx.lifecycle:*` (`runtime-ktx`, `runtime-compose`) | `2.11.1` | Google / AOSP | `Apache-2.0` | https://developer.android.com/jetpack/androidx/releases/lifecycle | Yes | Verified |
| `androidx.activity:activity-compose` | `1.13.1` | Google / AOSP | `Apache-2.0` | https://developer.android.com/jetpack/androidx/releases/activity | Yes | Verified |
| `androidx.navigation:navigation-compose` | `2.10.2` | Google / AOSP | `Apache-2.0` | https://developer.android.com/jetpack/androidx/releases/navigation | Yes | Verified from POM |
| `androidx.room:*` (`runtime`, `ktx`, `compiler` KSP) | `2.8.5` | Google / AOSP | `Apache-2.0` | https://developer.android.com/jetpack/androidx/releases/room | Yes (runtime/ktx) | Verified from POM |
| `androidx.datastore:datastore-preferences` | `1.2.1` | Google / AOSP | `Apache-2.0` | https://developer.android.com/jetpack/androidx/releases/datastore | Yes | Verified from POM |
| `androidx.work:work-runtime-ktx` | `2.12.0` | Google / AOSP | `Apache-2.0` | https://developer.android.com/jetpack/androidx/releases/work | Yes | Verified from POM |
| `org.jetbrains.kotlin:kotlin-stdlib` | `2.3.20` (forced) | JetBrains s.r.o. | `Apache-2.0` | https://github.com/JetBrains/kotlin | Yes | Verified from POM; forces `jdk7`/`jdk8`/`common` to `2.3.20` |
| `org.jetbrains.kotlinx:kotlinx-coroutines-*` (`core`, `android`) | `1.11.0` | JetBrains s.r.o. | `Apache-2.0` | https://github.com/Kotlin/kotlinx.coroutines | Yes | Verified from POM |
| `com.squareup.retrofit2:retrofit` & `converter-gson` | `3.0.0` | Square, Inc. | `Apache-2.0` | https://github.com/square/retrofit | Yes | Verified from POM |
| `io.coil-kt.coil3:*` (`coil-compose`, `coil-network-okhttp`) | `3.7.0` | Coil Contributors | `Apache-2.0` | https://github.com/coil-kt/coil | Yes | Verified from POM |
| `dev.brahmkshatriya.echo:common-android` | `1.0.0` | Shivam (`brahmkshatriya`) | **Unabandon Public License (UPL) / GPLv3** | https://github.com/brahmkshatriya/echo | Yes | **REQUIRES LEGAL REVIEW.** Confirmed from `common-android-1.0.0.pom` (`https://github.com/brahmkshatriya/echo/blob/main/LICENSE.md`). |

## 2. Key Transitive Dependencies

| Library | Version(s) in Cache | Developer / Project | License ID | Source Repository | Status |
| --- | --- | --- | --- | --- | --- |
| `com.squareup.okhttp3:okhttp-android` | `5.1.0` | Square, Inc. | `Apache-2.0` | https://square.github.io/okhttp/ | Via Echo `common-android:1.0.0` & Coil 3 |
| `com.squareup.okio:okio` | `3.6.0`, `3.15.0`, `3.18.2` | Square, Inc. | `Apache-2.0` | https://github.com/square/okio/ | Verified from POM |
| `com.google.code.gson:gson` | `2.11.0`, `2.13.1` | Google Inc. | `Apache-2.0` | https://github.com/google/gson | Via Retrofit `converter-gson` |
| `org.jetbrains.kotlinx:kotlinx-serialization-json-jvm` | `1.9.0` (POM dep of Echo) | JetBrains s.r.o. | `Apache-2.0` | https://github.com/Kotlin/kotlinx.serialization | Verified from POM |
| `com.google.protobuf:protobuf-java` | `4.32.0` (POM dep of Echo) | Google Inc. | **Verify (`BSD-3-Clause` upstream)** | https://github.com/protocolbuffers/protobuf | POM omits `<licenses>` block; verify before release |

## 3. Test-Only Dependencies

| Library | Exact Version | Developer / Project | License ID | Source Repository | Bundled in Prod |
| --- | --- | --- | --- | --- | --- |
| `junit:junit` | `4.13.2` | JUnit Team | `EPL-1.0` | https://github.com/junit-team/junit4 | No (`testImplementation`) |
| `org.jetbrains.kotlinx:kotlinx-coroutines-test` | `1.11.0` | JetBrains s.r.o. | `Apache-2.0` | https://github.com/Kotlin/kotlinx.coroutines | No (`testImplementation`) |

## 4. Removed / Quarantined Extension Packages (NOT Bundled in Production)

These three `.eapk` files were previously in `Android-project/app/src/main/assets/extensions/` and have been **removed** by Agent 1.

| Extension | Version | Author Metadata | Embedded Third-Party Components Verified | License Status |
| --- | --- | --- | --- | --- |
| `saavn_music.eapk` | `vc2c45d2` | `TAbhishekkumar6` | Unofficial JioSaavn API calls (`__call=webapi.*`, `webradio.*`) | Unknown / **NOT BUNDLED** |
| `youtube_music.eapk` | `vba0fa73` | `TAbhishekkumar6` | Rhino (`org/mozilla/javascript`), jsoup (`META-INF/jsoup/LICENSE` = **MIT**), Ktor (`io/ktor`), NewPipeExtractor / `SignatureCipher` | Mixed / **NOT BUNDLED** (requires separate review if ever redistributed) |
| `echodown.eapk` | `v2286751` | Unreliable (`Donald Trump` placeholder) | FFmpegKit (`arm64-v8a`: `libavcodec`, `libavdevice`, `libavfilter`, `libavformat`, `libavutil`, `libffmpegkit`, `libffmpegkit_abidetect`, `libswresample`, `libswscale`), BouncyCastle (`org/bouncycastle`), `license_protocol.proto` (`pywidevine_license_protocol`) | **UNVERIFIED / QUARANTINED** — FFmpegKit GPL/LGPL build flags & codecs could not be verified from stripped `.so` files alone. **NOT BUNDLED.** |

## 5. Unresolved License Questions (**REQUIRES LEGAL REVIEW**)

1. **Echo `common-android:1.0.0` (UPL / GPLv3):** Does linking the Echo common interface/model library trigger GPLv3/UPL public-source disclosure requirements for Gungun? Must be reviewed by IP counsel using the exact `LICENSE.md` at the pinned revision.
2. **`protobuf-java:4.32.0`:** Maven POM omits `<licenses>`. Confirm exact BSD-3-Clause text to include in release attribution.
3. **FFmpegKit inside removed `echodown.eapk`:** Not bundled in Gungun anymore, so it does not affect Gungun's APK unless a user externally installs `echodown.eapk`. Its exact LGPL vs. GPL codec configuration was not independently verified.
