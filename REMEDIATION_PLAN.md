# Stealth Music — Remediation Plan (PROMPT 0)

Ordered, minimal-risk plan derived from [PROJECT_AUDIT.md](PROJECT_AUDIT.md). All work stays on a local branch (nothing pushed to GitHub until explicitly approved).

---

## Phase 1 — Content Source Architecture & Licensing (PR-1, PR-2, PR-12)
1. **Remove unauthorized bundled scrapers** from `assets/extensions/` in production builds (`saavn_music.eapk`, `youtube_music.eapk`, `echodown.eapk`) and stop auto-seeding them in `ExtensionManager.seedBundledExtensions()`.
2. **Preserve modular extension loading** for user-provided packages with:
   - Manifest validation & SHA-256 package fingerprint display.
   - Explicit security warning & user consent dialog before installing any package.
   - Clear honest empty state in **Explore** when no authorized source is installed.
3. **Echo licensing review (flagged for IP lawyer):** Document exact obligations for `dev.brahmkshatriya.echo:common-android:1.0.0` (Unabandon Public License) and keep third-party extension code cleanly separated.
4. **Open Source Licenses screen (PR-12):** Add `Settings > Open Source Licenses` listing verified direct and transitive dependencies, exact versions, developers, license names, and source/license links.

## Phase 2 — Auth & Token Security (PR-4)
1. Replace plaintext `SharedPreferences("echo_ext_$id")` in `EchoExtensionAdapter.kt` and `ExtensionManager.kt` with **Android Keystore-backed AES-256-GCM encrypted storage** (or maintained Tink `AndroidKeysetManager`).
2. Add one-time migration from legacy plaintext `echo_ext_*` prefs: read → encrypt → verify round-trip → delete legacy keys (never delete on failure).
3. Clear WebView cookies (`CookieManager.removeAllCookies`) on sign-out.
4. Add `res/xml/data_extraction_rules.xml` and `res/xml/backup_rules.xml` excluding extension auth stores and WebView cookies from cloud backup / device transfer.
5. Add unit/integration tests for migration, restart persistence, logout wipe, corruption recovery, and Keystore invalidation.

## Phase 3 — Manifest & Unused Dependencies Audit (PR-6, PR-7)
1. Remove unused `androidx.work:work-runtime-ktx`, `retrofit`, and `converter-gson` from `app/build.gradle.kts`.
   - Removing unused WorkManager removes `RECEIVE_BOOT_COMPLETED`, `SystemJobService`, `SystemForegroundService`, `RescheduleReceiver`, and `DiagnosticsReceiver` from the merged manifest without breaking any app feature.
2. Confirm `PreviewActivity` is excluded from the merged **release** manifest.
3. Keep required components (`MainActivity`, `GungunPlaybackService`, `BluetoothValidationActivity`, `ProfileInstallReceiver`).

## Phase 4 — Production Release Build & APK Optimization (PR-3, PR-5)
1. Enable `isMinifyEnabled = true` and `isShrinkResources = true` for `release` in `app/build.gradle.kts`.
2. Add targeted R8/ProGuard keep rules in `app/proguard-rules.pro` for Room, Media3, Compose, Kotlinx Serialization, OkHttp, and Echo extension interfaces loaded via reflection/`DexClassLoader`.
3. Add env-var / `local.properties`-driven `signingConfigs.release` with a committed `signing.properties.example` template (never commit real keystores or passwords).
4. Generate and measure: Debug APK, Release APK, and Release AAB (before/after size table).

## Phase 5 — Network Security, Localization, Architecture & Crash Reporting (PR-8, PR-9, PR-10, PR-11)
1. **PR-11 (Network Security):** Add `res/xml/network_security_config.xml` with `cleartextTrafficPermitted="false"`, disable `setAllowCrossProtocolRedirects(true)` in `GungunPlaybackService.kt`, and enforce HTTPS-only URLs (with clear error messages for unsupported HTTP URLs).
2. **PR-10 (Hindi + English Localization):** Extract hardcoded Compose UI strings to `res/values/strings.xml` and natural Hindi translations to `res/values-hi/strings.xml`, using `stringResource()`.
3. **PR-9 (Compose Refactor):** Decompose `GungunAppRoot` in `MainActivity.kt` into focused state holders/composables without rewriting screens.
4. **PR-8 (Privacy-Friendly Crash Reporting):** Add optional, consent-gated, redacted crash reporter interface (disabled until user supplies an endpoint; no ads/analytics, zero cookies/tokens/titles logged).

## Phase 6 — Regression Testing & Release Readiness Report
1. Run `./gradlew testDebugUnitTest lint assembleDebug assembleRelease bundleRelease`.
2. Inspect merged release manifest and APK/AAB contents.
3. Write `RELEASE_READINESS_REPORT.md` with explicit `PASS` / `FAIL` / `NOT TESTED` / `REQUIRES MANUAL DEVICE TESTING` statuses.

---

## Decisions Needed Before Starting Implementation
- Confirm whether you want to remove the three bundled `.eapk` files (`saavn_music.eapk`, `youtube_music.eapk`, `echodown.eapk`) from `assets/extensions/` in **Prompt 1**, leaving Stealth local-first + manual user import.
- Confirm whether you have a release keystore ready or want unsigned release build + `signing.properties.example`.
- Confirm whether you want crash reporting wired to a specific self-hosted ACRA/Sentry endpoint, or kept behind an opt-in interface until you configure one.
