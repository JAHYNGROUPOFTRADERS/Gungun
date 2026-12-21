# REMEDIATION_PLAN.md — Gungun Music

**Scope:** Coordinated 3-agent remediation across PR-1 through PR-12.
**Agent 1 Branch:** `remediation/agent-1-content-license`

| ID | Problem | Owner | Status | Dependencies / Notes |
| --- | --- | --- | --- | --- |
| PR-1 | Unauthorized/unapproved bundled scraping sources (`saavn_music.eapk`, `youtube_music.eapk`, unverified `echodown.eapk`) and auto-seeding | **Agent 1** | **IMPLEMENTED** (runtime QA pending) | Removed all 3 `.eapk` files from `assets/extensions/`. Removed `seedBundledExtensions()`. Added `ExtensionValidator` (archive limits, path traversal, duplicate entries, native lib path checks, SHA-256 integrity hash) and two-step consent dialog (`stageAndInspect` -> `ExtensionInstallConsentDialog` -> `confirmInstall`). |
| PR-2 | Echo architecture & open-source license compliance (`dev.brahmkshatriya.echo:common-android:1.0.0`, UPL / GPLv3) | **Agent 1** | **DOCUMENTED — REQUIRES LEGAL REVIEW** | Confirmed UPL declaration in Maven POM. Options documented in `AGENT_1_CONTENT_LICENSE_REPORT.md`: (1) comply with UPL/GPLv3, (2) replace/remove Echo dependency, or (3) obtain licensing permission. |
| PR-3 | Credential encryption & authentication storage security (`SharedPreferencesEchoSettings`, saved user extras) | Agent 2 | Not owned by Agent 1 | Agent 1 did not modify `SharedPreferencesEchoSettings` or `GungunPreferences`. |
| PR-4 | `AndroidManifest.xml` permissions audit | Agent 2 | Not owned by Agent 1 | Agent 1 did not modify `AndroidManifest.xml`. |
| PR-5 | Exported component security | Agent 2 | Not owned by Agent 1 | Agent 1 did not modify `AndroidManifest.xml`. |
| PR-6 | Network security configuration | Agent 2 | Not owned by Agent 1 | Agent 1 did not create/modify network security config. |
| PR-7 | Gradle release configuration & signing hygiene | Agent 3 | Not owned by Agent 1 | Agent 1 did not modify Gradle build scripts. |
| PR-8 | R8 minification & resource shrinking (`isMinifyEnabled = true`) | Agent 3 | Not owned by Agent 1 | Requires keep rules for any retained extension interfaces. |
| PR-9 | APK/AAB size optimization | Agent 3 | Not owned by Agent 1 | Removal of the 3 bundled `.eapk` files by Agent 1 already saves ~14.5 MB compressed assets. |
| PR-10 | Crash reporting & diagnostics | Agent 3 | Not owned by Agent 1 | No changes made by Agent 1. |
| PR-11 | `GungunAppRoot` refactoring & general localization (`strings.xml`, Hindi) | Agent 3 | Not owned by Agent 1 | Agent 1 kept `GungunAppRoot` and global `strings.xml` untouched, placing license strings in `strings_licenses.xml`. |
| PR-12 | Third-party dependency attribution & Open Source Licenses screen | **Agent 1** | **IMPLEMENTED** (runtime QA pending) | Created `THIRD_PARTY_DEPENDENCY_INVENTORY.md`, `OpenSourceLicensesData.kt`, `OpenSourceLicensesScreen.kt`, `values/strings_licenses.xml`, `values-hi/strings_licenses.xml`, and integrated into `SettingsScreen.kt` via full-screen `Dialog`. |

## Cross-Agent Integration Tasks

1. **Agent 2 / Agent 3:** Replace residual default `activeSourceId = "saavn_music"` in `MusicModels.kt:138` and `GungunPreferences.kt:75` with `""`.
2. **Agent 3:** Optionally promote `OpenSourceLicensesScreen` from its self-contained `Dialog` inside `SettingsScreen.kt` to a dedicated `NavHost` route inside `GungunAppRoot` (`MainActivity.kt`), and optionally wire `onConfirmExtensionInstall` / `onCancelExtensionInstall` explicitly into `ExploreScreen`.
3. **Agent 3:** Run full Gradle debug/release builds and unit tests once JDK + Android SDK are configured in the build environment.
4. **Legal Counsel:** Review full `LICENSE.md` of `dev.brahmkshatriya.echo:common-android:1.0.0` (UPL/GPLv3) before public/closed-source distribution.
