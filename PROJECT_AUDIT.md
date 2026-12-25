# Stealth Music — Complete Project Audit (PROMPT 0)

- **Package:** `com.gungun.music`
- **Version:** `1.0.0` (`versionCode = 1`)
- **Date:** 2026-12-21
- **Scope:** Full static audit of the actual source tree, Gradle configuration, merged debug manifest, bundled `.eapk` assets, Room DB, preferences/auth storage, playback service, UI/localization, and APK contents.
- **Git safety:** No history modified, nothing pushed to GitHub. Untracked `Gungun_APK_Analysis_Report.pdf` preserved untouched.

---

## 1. Classification of the 12 Reported Problems (PR-1 to PR-12)

| ID | Problem | Status | Key Evidence |
|---|---|---|---|
| **PR-1** | Unofficial JioSaavn API & YouTube Music scraping | **CONFIRMED** | Bundled in `Android-project/app/src/main/assets/extensions/`: `saavn_music.eapk` (45 KB, JioSaavn unofficial API), `youtube_music.eapk` (5.1 MB, YTM-kt + NewPipeExtractor-KMP scraping), `echodown.eapk` (9.4 MB, FFmpegKit downloader). `ExtensionManager.seedBundledExtensions()` auto-seeds all three on launch. |
| **PR-2** | Echo UPL/GPL license compliance | **CONFIRMED / REQUIRES LEGAL REVIEW** | `dev.brahmkshatriya.echo:common-android:1.0.0` POM declares **Unabandon Public License** (`https://github.com/brahmkshatriya/echo/blob/main/LICENSE.md`). `echodown.eapk` bundles FFmpegKit `.so` files (LGPL/GPL depending on build flags) and `license_protocol.proto`; `youtube_music.eapk` embeds `META-INF/jsoup/LICENSE` and script engines. No license texts are shipped in the app UI. Requires IP/legal review before public distribution. |
| **PR-3** | Debug APK used as production build | **CONFIRMED** | `Android-project/app/build.gradle.kts` sets `isMinifyEnabled = false` in `release`, has no `isShrinkResources = true`, no `signingConfigs` for release, and `app/proguard-rules.pro` is a 1-line stub (`# ProGuard rules for Stealth`). The uploaded release asset on GitHub (`v1.0.0`) is `app-debug.apk` (`android:debuggable="true"`). |
| **PR-4** | Login cookies and tokens stored in plaintext | **CONFIRMED** | `EchoExtensionAdapter.kt` (`SharedPreferencesEchoSettings`, lines 63, 444–464) and `ExtensionManager.kt` (line 576) use standard unencrypted `context.getSharedPreferences("echo_ext_$id", Context.MODE_PRIVATE)`. Saved Echo `User` JSON (including `extras` that may contain auth/cookie data) is stored in plaintext. `AndroidManifest.xml` has `android:allowBackup="true"` with no `data_extraction_rules.xml` or `full_backup_content.xml`. |
| **PR-5** | 43.8 MB APK & unnecessary bundled ABIs | **PARTIALLY CONFIRMED** | Debug APK is `43,769,380` bytes (~42 MiB / 43.8 MB decimal), 14 DEX files (`classes.dex` = 42 MB raw / 10.6 MB compressed). **Correction vs. APK report:** the app's own native `lib/` folder is only **71 KB total** across 4 ABIs (`libandroidx.graphics.path.so` + `libdatastore_shared_counter.so`). The large footprint comes from **unminified debug DEX (~27 MB compressed)**, **`assets/extensions/youtube_music.eapk` (5.25 MB)**, **`assets/extensions/echodown.eapk` (5.01 MB, contains `arm64-v8a` FFmpegKit `.so`s)**, and unused dependencies (`retrofit`, `converter-gson`, `work-runtime-ktx`, `material-icons-extended`). |
| **PR-6** | `RECEIVE_BOOT_COMPLETED` permission | **CONFIRMED (via transitive dependency)** | Not declared in source `app/src/main/AndroidManifest.xml`. Injected into the merged manifest by `androidx.work:work-runtime-ktx:2.12.0`, which has **zero usages** in `app/src/main/java/`. |
| **PR-7** | Exported debug components | **CONFIRMED (debug build only)** | Merged debug manifest contains `androidx.compose.ui.tooling.PreviewActivity` (`exported="true"`), pulled in via `debugImplementation(libs.androidx.compose.ui.tooling)`. Also contains `androidx.work.impl.diagnostics.DiagnosticsReceiver` (`exported="true"`, permission `DUMP`), `ProfileInstallReceiver` (`exported="true"`, permission `DUMP`), `SystemJobService` (`BIND_JOB_SERVICE`), and `BluetoothValidationActivity` (`BLUETOOTH_PRIVILEGED`). Release verification is required once `isMinifyEnabled = true` and a release build is generated. |
| **PR-8** | No production crash reporting | **CONFIRMED** | Zero crash-reporting dependencies or `UncaughtExceptionHandler` in `app/build.gradle.kts` or `app/src/main/java/`. |
| **PR-9** | Overly complicated `GungunAppRoot` composable | **CONFIRMED** | `MainActivity.kt` is 428 lines. `GungunAppRoot` directly collects 13 `StateFlow`s, owns runtime permission launchers, splash state, onboarding gating, `NavHost`, mini-player/nav chrome, `NowPlayingScreen` overlay, and `ModalBottomSheet` track menu. |
| **PR-10** | Hardcoded English strings & missing Hindi localization | **CONFIRMED** | `res/values/strings.xml` contains **only** `<string name="app_name">Stealth</string>`. Zero `stringResource()` / `R.string.` usages exist in `app/src/main/java/`. No `res/values-hi/strings.xml` exists. |
| **PR-11** | Unclear HTTP vs. HTTPS network policy | **CONFIRMED** | No `network_security_config.xml` exists. `ExtensionManager.kt` (line 480) and `EchoExtensionAdapter.kt` (line 204) accept both `https://` and `http://`. `GungunPlaybackService.kt` (line 34) calls `setAllowCrossProtocolRedirects(true)` (allows HTTPS → HTTP downgrade). |
| **PR-12** | Missing open-source license attribution screen | **CONFIRMED** | Neither `SettingsScreen.kt` nor `AccountScreen.kt` contains an Open Source Licenses screen or third-party notices list. |

---

## 2. Detailed Area-by-Area Audit

### 2.1 Project Structure & Gradle Configuration
- AGP `9.1.0`, Kotlin `2.3.20`, KSP `2.3.15`, `compileSdk = 37`, `targetSdk = 37`, `minSdk = 26`.
- `configurations.all` forces `kotlin-stdlib*` to `2.3.20` (because `echo:common-android:1.0.0` pulls `2.2.10`).
- **Unused declared dependencies in `app/build.gradle.kts`:**
  - `androidx.work:work-runtime-ktx:2.12.0` — 0 code references.
  - `com.squareup.retrofit2:retrofit:3.0.0` and `converter-gson:3.0.0` — 0 code references (leftover from removed Audius integration).

### 2.2 Manifest & Merged Manifest
- Source `app/src/main/AndroidManifest.xml` declares: `INTERNET`, `READ_MEDIA_AUDIO`, `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`), `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`.
- Merged debug manifest adds: `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED` (from WorkManager), `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (signature).
- `android:allowBackup="true"` without exclusion rules (`data_extraction_rules.xml` / `full_backup_content.xml`).
- No `android:networkSecurityConfig` attribute.
- `MainActivity` (`exported="true"`, launcher) and `GungunPlaybackService` (`exported="true"`, `foregroundServiceType="mediaPlayback"`, `MediaSessionService` intent filter) are properly required.

### 2.3 Playback Service & MediaSession
- `GungunPlaybackService.kt` (79 lines) configures ExoPlayer with `AUDIO_CONTENT_TYPE_MUSIC`, `USAGE_MEDIA`, audio focus, and noisy-audio handling.
- **Finding:** `setAllowCrossProtocolRedirects(true)` allows HTTPS → HTTP redirects.
- **Finding:** `crossfadeSeconds` exists in `AppSettings` and `GungunPreferences` but is **not implemented** in `GungunPlaybackService.kt` or `GungunPlayerManager.kt` (`REQUIRES RUNTIME TESTING` for gapless as well).

### 2.4 Room Entities, DAOs & Migrations
- `GungunDatabase.kt`: Room v2, `exportSchema = false`.
- Entities: `TrackEntity`, `PlaylistEntity`, `PlaylistTrackEntity`, `FavoriteEntity`, `ListeningHistoryEntity`, `QueueEntryEntity`, `ExtensionEntity`.
- `MIGRATION_1_2` creates `extensions` table and deletes legacy `sourceType = 'AUDIUS'` rows and orphan join rows.
- **Finding:** `exportSchema = false` prevents automated migration verification tests with Room schema JSONs.
- **Finding:** `LibraryRepository.loadSavedQueue()` (`LibraryRepository.kt:172`) is **never called**, so queue entries are persisted to `queue_entries` but **not restored** on cold launch.
- **Finding:** `MediaStoreScanner.kt` filters `DURATION >= 10_000L` and checks `IS_MUSIC != 0` cleanly; on Android 9 and below (`< Q`), `folderName` always defaults to `"Music"`.
- **Finding:** `themes.xml` sets `android:statusBarColor` / `android:navigationBarColor` to transparent alongside `enableEdgeToEdge()` (deprecated attributes on API 35+/37).

### 2.5 SharedPreferences, DataStore & Auth
- App settings & profile live in DataStore (`gungun_prefs`).
- Extension settings & Echo `User` session JSON live in plaintext `SharedPreferences` (`echo_ext_<id>`).
- `EchoWebViewLoginDialog.kt` writes cookies into Android `CookieManager` and passes merged cookie strings (`SAPISID`, etc.) to `WebViewRequest.Cookie.onStop(...)`.
- No Android Keystore encryption, no Tink/EncryptedSharedPreferences, no backup exclusion rules, no logout cookie wipe (`CookieManager.removeAllCookies`).

### 2.6 Extension Manager & Bundled Extensions
- `ExtensionManager.kt` loads `.eapk`/`.apk`/`.zip`/`.jar` via `DexClassLoader`, marks `.pkg` files read-only (Android 14+ DCL rule), and extracts `lib/<abi>/*.so` into `filesDir/ext_native_libs/<id>/`.
- `seedBundledExtensions()` automatically installs `saavn_music.eapk`, `youtube_music.eapk`, and `echodown.eapk` from `assets/extensions/`.
- **Security risks:** No signature/hash verification, no user-consent warning dialog before executing third-party DEX code inside Stealth's process, and `install()` accepts any `*/*` document.

### 2.7 Existing Automated Tests
- Only **1 test file** exists: `Android-project/app/src/test/java/com/gungun/music/domain/shuffle/SmartShuffleEngineTest.kt` (**8 `@Test` methods**).
- No instrumented tests (`androidTest/`), no Room migration tests, no `ExtensionManager` tests, no auth storage/encryption tests.

### 2.8 Unresolved / Needs Runtime Testing
- Playback behavior (gapless, audio focus, Bluetooth headset controls, lock-screen controls, background recovery).
- EchoDown FFmpegKit native `.so` loading & muxing on arm64 phones.
- YouTube Music `WebView` login redirect & cookie extraction on a real device.
- Room `MIGRATION_1_2` on an upgraded v1 database.
