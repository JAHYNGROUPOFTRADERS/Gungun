# PROJECT_AUDIT.md — Gungun Music

**Agent:** Agent 1 (`remediation/agent-1-content-license`)
**Application:** Gungun Music (`com.gungun.music`, version `1.0.0`, `versionCode = 1`)
**Base Commit:** `0eb1f85` (`Initial commit: Gungun Android music player`)
**Audit Date:** 2026-12-21

## Reference Document Availability

| Reference | Status | Notes |
| --- | --- | --- |
| `docs/reference/Gungun_APK_Analysis_Report.pdf` | **NOT PRESENT IN CURRENT SOURCE** | File does not exist in this repository. All findings below were verified directly against the source code, Gradle files, cached Maven POMs, and bundled `.eapk` archives. |

## Architecture Summary

- **Language / UI:** Kotlin `2.3.20`, Jetpack Compose (BOM `2026.11.01`), Material 3, Navigation Compose `2.10.2`.
- **Playback / Storage / Background:** AndroidX Media3 `1.11.0`, Room `2.8.5`, DataStore Preferences `1.2.1`, WorkManager `2.12.0`, Coil 3 `3.7.0`, Retrofit `3.0.0`.
- **Build System:** AGP `9.1.0`, KSP `2.3.15`, `compileSdk = 37`, `minSdk = 26`, `targetSdk = 37`, Java 17 target.
- **Extension Layer:** `ExtensionManager`, `EchoExtensionAdapter`, `EchoManifestParser`, `GungunMusicExtension`, and dependency `dev.brahmkshatriya.echo:common-android:1.0.0`.
- **Local Music Player:** `MediaStoreScanner`, `LibraryRepository`, `GungunDatabase`, `GungunPlayerManager`, `GungunPlaybackService` — fully independent of online extensions.

## Verified Findings vs. APK Analysis Report Claims

| Finding | Classification | Source-Code / Binary Evidence |
| --- | --- | --- |
| `saavn_music.eapk` bundled in `assets/extensions/` | **CONFIRMED** | 45 KB archive (`sha256: e6a1888f7facead079a8c87acebe49ae47884e4473689e0c49ab2e304a1abdd3`). `AndroidManifest.xml` metadata: `id=saavn_music`, `version=vc2c45d2`, `author=TAbhishekkumar6`, `class=dev.brahmkshatriya.echo.extension.SaavnExtension`. DEX contains unofficial endpoints: `https://www.jiosaavn.com/api.php?__call=webapi.getLaunchData`, `webradio.createEntityStation`, `webradio.getSong`. **Removed by Agent 1.** |
| `youtube_music.eapk` bundled in `assets/extensions/` | **CONFIRMED** | 5.1 MB archive (`sha256: a12efb320cbf09d33348699b14748a66ca614f360a3d6c2ea69de87c831ccdda`), 15 DEX files. Manifest: `id=Youtube_music`, `version=vba0fa73`, `author=TAbhishekkumar6`, description cites `YTM-kt library + NewPipeExtractor-KMP`. DEX contains `org/mozilla/javascript/*` (Rhino), `org/jsoup/*` (MIT license file in `META-INF/jsoup/LICENSE`), `io/ktor/*`, `NewPipeExtractor`, `SignatureCipher`, and `https://music.youtube.com/youtubei/v1/...`. **Removed by Agent 1.** |
| `echodown.eapk` bundled in `assets/extensions/` | **CONFIRMED** (runtime DRM usage **REQUIRES RUNTIME TESTING**) | 9.4 MB archive (`sha256: 0eef44a88737c140e6a1ac213cedc750e0d9f6ff6f09755e328e2a1fa1a50f76`). Manifest: `id=echodown`, `version=v2286751`, `class=dev.brahmkshatriya.echo.extension.AndroidED`, `update_url=https://api.github.com/repos/LuftVerbot/echo-echodown-extension/releases/latest`. Author/repo fields contain joke/placeholder values (`Donald Trump`, YouTube links). Contains 9 `lib/arm64-v8a/*.so` FFmpegKit libraries, `org/bouncycastle/*`, and `license_protocol.proto` (`package pywidevine_license_protocol;`). Actual runtime DRM behavior was not executed; **quarantined/removed from production assets by Agent 1** pending legal and security review. |
| `ExtensionManager.seedBundledExtensions()` auto-installed bundled `.eapk` files on first launch | **CONFIRMED** | Called unconditionally from `ExtensionManager.restoreInstalled()` on app startup. **Removed by Agent 1.** |
| Extension imports lacked pre-install consent, SHA-256 display, path-traversal checks, and zip-bomb limits | **CONFIRMED** | `ExtensionManager.install(uri)` previously parsed manifest and immediately ran `DexClassLoader` without explicit user consent or archive safety limits. **Remediated by Agent 1** via `ExtensionValidator` + two-step `stageAndInspect()` / `confirmInstall()` + `ExtensionInstallConsentDialog`. |
| `EchoWebViewLoginDialog` exists | **CONFIRMED** | Located at `Android-project/app/src/main/java/com/gungun/music/ui/components/EchoWebViewLoginDialog.kt`. Security review owned by Agent 2. |
| `SharedPreferencesEchoSettings` exists | **CONFIRMED** | Nested inside `EchoExtensionAdapter.kt`. Uses unencrypted `MODE_PRIVATE` `SharedPreferences` (`echo_ext_<id>`). **NOT modified by Agent 1** (owned by Agent 2). |
| `dev.brahmkshatriya.echo:common-android:1.0.0` declares Unabandon Public License (UPL) | **CONFIRMED** (legal impact **REQUIRES LEGAL REVIEW**) | Confirmed directly in cached Maven POM (`common-android-1.0.0.pom`): `<name>Unabandon Public License</name>`, URL `https://github.com/brahmkshatriya/echo/blob/main/LICENSE.md`. Upstream repo incorporates GPLv3 with a Public Source Requirement. |
| Release minification / shrinking disabled | **CONFIRMED** | `app/build.gradle.kts` sets `isMinifyEnabled = false` in `release`. **NOT modified by Agent 1** (owned by Agent 3). |
| No Open Source Licenses screen or third-party notice catalog | **CONFIRMED** | Absent in `SettingsScreen.kt`. **Implemented by Agent 1.** |
| Residual default `"saavn_music"` in `AppSettings` and `GungunPreferences` | **CONFIRMED** | Present in `MusicModels.kt:138` and `GungunPreferences.kt:75`. **NOT modified by Agent 1** (outside Agent 1 ownership; documented for Agent 2/3). |

## Unverified / Runtime-Pending Items

- Actual runtime behavior of `echodown.eapk`'s `pywidevine_license_protocol` code path: **REQUIRES RUNTIME TESTING** (and **REQUIRES LEGAL REVIEW**).
- Full legal determination of whether linking `dev.brahmkshatriya.echo:common-android:1.0.0` (UPL/GPLv3) obligates public source disclosure for Gungun: **REQUIRES LEGAL REVIEW**.
- Live device verification of extension import consent dialog and Open Source Licenses screen: **REQUIRES RUNTIME TESTING**.
