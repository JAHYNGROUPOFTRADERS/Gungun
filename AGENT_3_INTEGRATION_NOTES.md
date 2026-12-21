# Agent 3 — Integration Notes for Agent 1 & Agent 2

This document tracks cross-agent integration requirements discovered while Agent 3 worked on `remediation/agent-3-release-quality`. **No Agent 1 or Agent 2 owned files were modified by Agent 3.**

## Files Intentionally NOT Modified

### Agent 1 Owned
- `Android-project/app/src/main/java/com/gungun/music/data/extension/ExtensionManager.kt`
- `Android-project/app/src/main/java/com/gungun/music/data/extension/EchoExtensionAdapter.kt`
- `Android-project/app/src/main/java/com/gungun/music/extension/GungunMusicExtension.kt`
- `Android-project/app/src/main/assets/extensions/*` (`echodown.eapk`, `saavn_music.eapk`, `youtube_music.eapk`)
- Any Open Source Licenses screen or license-specific string resources.

### Agent 2 Owned
- `Android-project/app/src/main/AndroidManifest.xml`
- Network security configuration XML (none currently present in `res/xml/`).
- Authentication credential storage (`SharedPreferencesEchoSettings` inside `EchoExtensionAdapter.kt`).

---

## Required Integrations for Agent 1

1. **Bundled extension payload size (PR-5):**
   - Verified baseline sizes inside `Android-project/app/src/main/assets/extensions/`:
     - `echodown.eapk`: 9,825,546 bytes raw / 5,010,930 bytes compressed in APK
     - `youtube_music.eapk`: 5,287,311 bytes raw / 5,253,220 bytes compressed in APK
     - `saavn_music.eapk`: 45,927 bytes raw / 42,195 bytes compressed in APK
     - **Total bundled extensions:** 15,158,784 bytes raw (14.46 MB) / 10,306,345 bytes compressed (9.83 MB)
   - These payloads now represent the dominant non-code share of the optimized release APK/AAB. Any reduction (removing, deduplicating, or loading extensions on demand instead of bundling in `assets/extensions/`) must be handled by Agent 1.
   - Gradle packaging does not reintroduce removed extensions; whatever files remain in `assets/extensions/` at merge time will be packaged.

2. **R8 / ProGuard compatibility with dynamic extension loading (PR-3):**
   - `Android-project/app/proguard-rules.pro` keeps:
     - `interface com.gungun.music.extension.GungunMusicExtension { *; }`
     - `class com.gungun.music.domain.model.** { *; }`
     - `class dev.brahmkshatriya.echo.common.** { *; }`
     - `class com.gungun.music.data.extension.EchoExtensionAdapter$SharedPreferencesEchoSettings { *; }`
   - If Agent 1 adds new extension interfaces, adapter classes, or model packages linked by `.eapk` files at runtime via `DexClassLoader`, add corresponding `-keep` rules to `proguard-rules.pro`.

3. **Open Source Licenses screen & strings (PR-10):**
   - When Agent 1 adds an Open Source Licenses screen, keep license-specific strings in a dedicated resource file (e.g., `res/values/strings_licenses.xml` and `res/values-hi/strings_licenses.xml`) to avoid merge conflicts with `strings.xml`.

---

## Required Integrations for Agent 2

1. **Per-app language manifest registration (PR-10):**
   - Agent 3 added `Android-project/app/src/main/res/xml/locales_config.xml` declaring `en` and `hi`.
   - To expose per-app language selection in Android 13+ System Settings, Agent 2 should add the following attribute to `<application>` in `Android-project/app/src/main/AndroidManifest.xml`:
     ```xml
     android:localeConfig="@xml/locales_config"
     ```
   - In-app language switching already works immediately across API 26–37 via `Context.withAppLanguage()` in `GungunAppRoot` without restarting the Activity or losing state.

2. **Crash reporting endpoint & HTTPS enforcement (PR-8):**
   - `CrashReporter` strictly rejects any endpoint that does not start with `https://`.
   - When Agent 2 adds a network security configuration XML, ensure `cleartextTrafficPermitted="false"` applies to any self-hosted crash-reporting endpoint domain.
   - `BuildConfig.CRASH_REPORT_ENDPOINT` defaults to `""` (`NOT CONFIGURED`), so no network traffic is sent unless explicitly configured at build time via `GUNGUN_CRASH_ENDPOINT` or `keystore.properties`.

3. **Sensitive data redaction for auth/cookies (PR-8):**
   - `SensitiveDataRedactor` strips `Bearer`/`Basic` tokens, JWTs, `Authorization`/`api_key`/`access_token`/`password` headers/params, `Cookie`/`Set-Cookie` headers, Google/YouTube auth cookies (`SAPISID`, `SID`, `HSID`, `__Secure-*`), URL paths/queries, `content://`/`file://` URIs, local storage paths, and email addresses.
   - If Agent 2 introduces custom auth header names or cookie prefixes, please share them so `SensitiveDataRedactor` patterns can be updated to match.
