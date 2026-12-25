# Stealth Music — Third-Party Dependency & License Inventory (PROMPT 0)

Verified from `Android-project/gradle/libs.versions.toml`, `Android-project/app/build.gradle.kts`, Maven POM metadata in `~/.gradle/caches`, and bundled `.eapk` archive contents.

> **Legal disclaimer:** This inventory is for technical tracking only and is **not** legal advice. Verify license compliance obligations (especially Unabandon Public License and FFmpegKit LGPL/GPL build flags) with a qualified IP lawyer before public distribution.

---

## 1. Direct Gradle Dependencies (`app/build.gradle.kts`)

| Dependency | Version | Category | Status / Usage | License (Standard Project License) |
|---|---|---|---|---|
| `androidx.core:core-ktx` | `1.20.0` | AndroidX Core | Used | Apache-2.0 |
| `androidx.lifecycle:lifecycle-runtime-ktx` | `2.11.1` | AndroidX Lifecycle | Used | Apache-2.0 |
| `androidx.lifecycle:lifecycle-runtime-compose` | `2.11.1` | AndroidX Lifecycle | Used | Apache-2.0 |
| `androidx.activity:activity-compose` | `1.13.1` | AndroidX Activity | Used | Apache-2.0 |
| `androidx.compose:compose-bom` | `2026.11.01` | Jetpack Compose | Used (`ui`, `graphics`, `tooling-preview`, `material3`, `material-icons-extended`) | Apache-2.0 |
| `androidx.compose.ui:ui-tooling` | (BOM) | Debug Tooling | `debugImplementation` only — adds `PreviewActivity` to debug manifest | Apache-2.0 |
| `androidx.media3:media3-exoplayer` | `1.11.0` | Playback | Used (`GungunPlaybackService`) | Apache-2.0 |
| `androidx.media3:media3-session` | `1.11.0` | MediaSession | Used (`GungunPlaybackService`, `GungunPlayerManager`) | Apache-2.0 |
| `androidx.media3:media3-ui` | `1.11.0` | Media3 UI | Declared | Apache-2.0 |
| `androidx.media3:media3-ui-compose-material3` | `1.11.0` | Media3 Compose | Declared | Apache-2.0 |
| `androidx.room:room-runtime` / `room-ktx` / `room-compiler` | `2.8.5` | Database | Used (`GungunDatabase`, DAOs) | Apache-2.0 |
| `androidx.navigation:navigation-compose` | `2.10.2` | Navigation | Used (`MainActivity`) | Apache-2.0 |
| `org.jetbrains.kotlinx:kotlinx-coroutines-core` / `android` | `1.11.0` | Concurrency | Used | Apache-2.0 |
| `androidx.work:work-runtime-ktx` | `2.12.0` | Background Work | **UNUSED in source** — injects `RECEIVE_BOOT_COMPLETED` & `DiagnosticsReceiver` | Apache-2.0 |
| `com.squareup.retrofit2:retrofit` | `3.0.0` | Networking | **UNUSED in source** (Audius leftover) | Apache-2.0 |
| `com.squareup.retrofit2:converter-gson` | `3.0.0` | JSON | **UNUSED in source** (Audius leftover) | Apache-2.0 |
| `io.coil-kt.coil3:coil-compose` / `coil-network-okhttp` | `3.7.0` | Image Loading | Used (`AlbumArtwork`) | Apache-2.0 |
| `androidx.datastore:datastore-preferences` | `1.2.1` | Preferences | Used (`GungunPreferences`) | Apache-2.0 |
| **`dev.brahmkshatriya.echo:common-android`** | **`1.0.0`** | **Extension API** | **Used (`EchoExtensionAdapter`, `ExtensionManager`, `EchoWebViewLoginDialog`)** | **Unabandon Public License** (`https://github.com/brahmkshatriya/echo/blob/main/LICENSE.md`) — **REQUIRES LEGAL REVIEW** |
| `junit:junit` | `4.13.2` | Unit Test | `testImplementation` | EPL-1.0 |
| `org.jetbrains.kotlinx:kotlinx-coroutines-test` | `1.11.0` | Unit Test | `testImplementation` | Apache-2.0 |

---

## 2. Notable Transitive Dependencies of `echo:common-android:1.0.0` (from Maven POM)

| Dependency | Declared Version | Notes | License |
|---|---|---|---|
| `org.jetbrains.kotlinx:kotlinx-serialization-json-jvm` | `1.9.0` | Used by Echo models | Apache-2.0 |
| `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | `1.10.2` | Overridden to `1.11.0` by Stealth | Apache-2.0 |
| `com.squareup.okhttp3:okhttp-android` | `5.1.0` | Also used directly in `ExtensionManager` & via Coil | Apache-2.0 |
| `com.google.protobuf:protobuf-java` | `4.32.0` | Contributes significantly to unminified DEX size | BSD-3-Clause |
| `org.jetbrains.kotlin:kotlin-stdlib` | `2.2.10` | Forced to `2.3.20` in `app/build.gradle.kts` | Apache-2.0 |

---

## 3. Bundled Third-Party `.eapk` Extensions (`app/src/main/assets/extensions/`)

| File | Size | Package / ID | Entry Class | Embedded Third-Party Components | Risk / Review |
|---|---|---|---|---|---|
| `saavn_music.eapk` | 45 KB | `dev.brahmkshatriya.echo.extension.saavn_music` (`vc2c45d2`) | `SaavnExtension` | Unofficial JioSaavn API client | **HIGH** — unofficial API access; no license file bundled inside archive |
| `youtube_music.eapk` | 5.1 MB | `dev.brahmkshatriya.echo.extension.Youtube_music` (`vba0fa73`) | `YoutubeExtension` | YTM-kt, NewPipeExtractor-KMP, Ktor, **jsoup** (`META-INF/jsoup/LICENSE`), `javax.script.ScriptEngineFactory` (script engine) | **HIGH** — unofficial scraping/auth; third-party redistribution & ToS risk |
| `echodown.eapk` | 9.4 MB | `dev.brahmkshatriya.echo.extension.echodown` (`v2286751`) | `AndroidED` | **FFmpegKit** (`arm64-v8a`: `libavcodec.so`, `libavformat.so`, `libavfilter.so`, `libavdevice.so`, `libavutil.so`, `libswresample.so`, `libswscale.so`, `libffmpegkit.so`), **BouncyCastle** (`org/bouncycastle/...`), `license_protocol.proto` | **HIGH** — LGPL/GPL obligations depend on FFmpeg build flags; `license_protocol.proto` indicates DRM-related protobuf definition; no license file bundled for EchoDown itself |

---

## 4. Recommendations for Prompt 1
- Remove the three bundled `.eapk` files from production builds (keep the modular loader for explicit user-supplied extensions with manifest validation + consent dialog).
- Verify whether `dev.brahmkshatriya.echo:common-android:1.0.0` (Unabandon Public License) aligns with your intended license and distribution model; if not, replace the Echo adapter with Stealth's own clean `GungunMusicExtension` interface only.
- Ship verified dependency versions & license texts in `Settings > Open Source Licenses`.
