# AGENT_1_CONTENT_LICENSE_REPORT.md

**Branch:** `remediation/agent-1-content-license`
**Scope:** PR-1 (Content-source architecture & extension security), PR-2 (Echo license investigation), PR-12 (Third-party dependency attribution & Open Source Licenses screen).

## 1. Reference Document Status

- `docs/reference/Gungun_APK_Analysis_Report.pdf`: **NOT PRESENT IN CURRENT SOURCE**. No contents were invented; all findings were verified directly from repository source files, Gradle metadata, cached Maven POMs, and bundled `.eapk` archives.

## 2. Files Inspected

- `Android-project/build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `app/build.gradle.kts`, `gradle/libs.versions.toml`
- `Android-project/app/src/main/java/com/gungun/music/GungunApplication.kt`
- `Android-project/app/src/main/java/com/gungun/music/MainActivity.kt`
- `Android-project/app/src/main/java/com/gungun/music/data/extension/ExtensionManager.kt`
- `Android-project/app/src/main/java/com/gungun/music/data/extension/EchoExtensionAdapter.kt`
- `Android-project/app/src/main/java/com/gungun/music/extension/GungunMusicExtension.kt`
- `Android-project/app/src/main/java/com/gungun/music/domain/model/MusicModels.kt`
- `Android-project/app/src/main/java/com/gungun/music/ui/GungunViewModel.kt`
- `Android-project/app/src/main/java/com/gungun/music/ui/screens/ExploreScreen.kt`
- `Android-project/app/src/main/java/com/gungun/music/ui/screens/SearchScreen.kt`
- `Android-project/app/src/main/java/com/gungun/music/ui/screens/SettingsScreen.kt`
- `Android-project/app/src/main/res/values/strings.xml`
- `Android-project/app/src/main/assets/extensions/{saavn_music,youtube_music,echodown}.eapk`
- `docs/{EXTENSIONS,IMPLEMENTATION_STATUS,ONLINE_MUSIC_AUDIT,STREAMING_ARCHITECTURE}.md`
- Cached POM: `~/.gradle/caches/modules-2/files-2.1/dev.brahmkshatriya.echo/common-android/1.0.0/.../common-android-1.0.0.pom` (plus transitive POMs)

## 3. Files Modified / Created / Removed (Agent 1 Owned Only)

### Removed from production assets (`git rm`)
- `Android-project/app/src/main/assets/extensions/saavn_music.eapk` (45 KB)
- `Android-project/app/src/main/assets/extensions/youtube_music.eapk` (5.1 MB)
- `Android-project/app/src/main/assets/extensions/echodown.eapk` (9.4 MB)

### Created
- `Android-project/app/src/main/java/com/gungun/music/data/extension/ExtensionValidator.kt`
- `Android-project/app/src/main/java/com/gungun/music/ui/licenses/OpenSourceLicensesData.kt`
- `Android-project/app/src/main/java/com/gungun/music/ui/screens/OpenSourceLicensesScreen.kt`
- `Android-project/app/src/main/res/values/strings_licenses.xml`
- `Android-project/app/src/main/res/values-hi/strings_licenses.xml`
- `Android-project/app/src/test/java/com/gungun/music/data/extension/ExtensionValidatorTest.kt`
- `Android-project/app/src/test/java/com/gungun/music/ui/licenses/OpenSourceLicensesDataTest.kt`
- `PROJECT_AUDIT.md`
- `REMEDIATION_PLAN.md`
- `THIRD_PARTY_DEPENDENCY_INVENTORY.md`
- `AGENT_1_CONTENT_LICENSE_REPORT.md`

### Modified
- `Android-project/app/src/main/java/com/gungun/music/data/extension/ExtensionManager.kt`
- `Android-project/app/src/main/java/com/gungun/music/ui/GungunViewModel.kt`
- `Android-project/app/src/main/java/com/gungun/music/ui/screens/ExploreScreen.kt`
- `Android-project/app/src/main/java/com/gungun/music/ui/screens/SearchScreen.kt`
- `Android-project/app/src/main/java/com/gungun/music/ui/screens/SettingsScreen.kt`

### Explicitly NOT Modified (Other Agents' Ownership)
- `AndroidManifest.xml`, network security config, `SharedPreferencesEchoSettings` (in `EchoExtensionAdapter.kt`), `GungunPreferences.kt`, global `strings.xml`, Hindi global `strings.xml`, `GungunAppRoot` (`MainActivity.kt`), all Gradle build scripts, and `libs.versions.toml`.

## 4. PR-1: Extension Security Changes

1. **Bundled scrapers removed & auto-seeding disabled:** All three `.eapk` files (`saavn_music.eapk`, `youtube_music.eapk`, `echodown.eapk`) removed from `assets/extensions/`. `seedBundledExtensions()` deleted from `ExtensionManager.kt`.
2. **Pre-install validation (`ExtensionValidator.kt`):** Validates file non-empty, max archive size (25 MiB), max entry count (2,000), max uncompressed size (100 MiB), max single entry (32 MiB), zip-bomb compression ratio cap (50x for >= 1 MiB), path traversal rejection (`..`, `/`, `\`, drive letters, null bytes), duplicate entry detection, native library path restriction (`lib/<abi>/*.so`), DEX presence, and manifest schema/API version (`apiVersion = 1`). Computes local SHA-256 digest (explicitly labeled as file integrity only, NOT publisher authenticity).
3. **Two-step explicit consent flow:** `ExtensionManager.stageAndInspect()` stages and validates without executing any DEX bytecode. `ExploreScreen` shows `ExtensionInstallConsentDialog` with name, version, package ID, developer/publisher, file source, SHA-256 integrity digest, capabilities, `Unsigned / Unverified publisher` status, and security warning. Only after tapping **Install Anyway** does `ExtensionManager.confirmInstall()` load the package.
4. **Hardened native library extraction:** `extractNativeLibs()` now enforces `isSafeEntryName()`, canonical directory confinement, and single-entry size cap.
5. **Honest empty states:** `ExploreScreen` and `SearchScreen` clearly inform users that no authorized online source is configured and that local music playback works independently.

## 5. PR-2: Echo License Investigation

- **Artifact:** `dev.brahmkshatriya.echo:common-android:1.0.0` (cached Maven POM inspected).
- **Declared License:** **Unabandon Public License (UPL)** (`https://github.com/brahmkshatriya/echo/blob/main/LICENSE.md`).
- **Verified Summary:** UPL incorporates **GPLv3** terms plus a **Public Source Requirement** mandating that source code for distributed derivative works remains publicly accessible.
- **Usage in Gungun:** Interface/model integration (`EchoExtensionAdapter`, `ExtensionManager`, `ExploreScreen`, `GungunViewModel`) plus `SharedPreferencesEchoSettings` implementing `Settings`. No copied upstream source files were identified in Gungun's app module, though binary `.eapk` extensions previously bundled in `assets/extensions/` contained compiled Echo extension implementations.
- **Classification:** **CONFIRMED** (license declaration) / **REQUIRES LEGAL REVIEW** (derivative-work obligations for interface/model linking).
- **Options if incompatible with intended distribution model:**
  1. Comply with UPL/GPLv3 (including public source availability).
  2. Replace or remove `dev.brahmkshatriya.echo:common-android:1.0.0` and rely solely on Gungun's independent `GungunMusicExtension` contract.
  3. Obtain explicit licensing permission from the copyright holder (Shivam / `brahmkshatriya`).

## 6. PR-12: Third-Party Attribution Implementation

- Created `THIRD_PARTY_DEPENDENCY_INVENTORY.md` with verified versions, developers, licenses, and POM evidence.
- Created `OpenSourceLicensesData.kt` (offline license texts for Apache-2.0, EPL-1.0, BSD-3-Clause notice for protobuf, UPL/GPLv3 notice for Echo, and unbundled notices for the 3 removed extensions).
- Created `OpenSourceLicensesScreen.kt` (searchable, Liquid Glass themed, offline-capable, expandable license text viewer, repository links).
- Created isolated license strings in `values/strings_licenses.xml` and `values-hi/strings_licenses.xml`.
- Added **About & Legal → Open Source Licenses** inside `SettingsScreen.kt` launching a full-screen `Dialog` so `GungunAppRoot` (`MainActivity.kt`) remains untouched.

## 7. Tests & Build Verification

- **Unit tests authored:**
  - `ExtensionValidatorTest.kt` (7 test methods covering prohibited asset absence, no auto-seeding, valid archive + SHA-256 + unsigned status, empty/non-ZIP rejection, path traversal rejection, invalid manifest rejection, suspicious `.so` placement rejection, missing DEX rejection).
  - `OpenSourceLicensesDataTest.kt` (4 test methods covering expected dependencies, complete metadata + offline license text resolution, removed extensions marked not bundled, search filtering).
- **Gradle execution status:** **BLOCKED in this sandbox/environment** — `java` / `javac` is not installed on `PATH` and standard JDK directories (`/usr/lib/jvm`, `~/.jdks`, `/opt`) are not accessible in this environment. Therefore, Gradle compilation and unit test execution are marked **REQUIRES RUNTIME TESTING** in a JDK 17+ / Android SDK environment.

## 8. Remaining Problems & Integration Instructions

1. **Agent 2 / Agent 3:** Clear residual `"saavn_music"` default strings in `MusicModels.kt:138` and `GungunPreferences.kt:75`.
2. **Agent 3:** Optionally promote `OpenSourceLicensesScreen` to a `NavHost` route in `GungunAppRoot` and pass explicit `onConfirmExtensionInstall` / `onCancelExtensionInstall` lambdas to `ExploreScreen`.
3. **Agent 3:** Run `./gradlew testDebugUnitTest assembleDebug` in a configured Android build environment and enable release R8/shrinking (`PR-8`).
4. **Legal Counsel:** Review Echo's full `LICENSE.md` (UPL/GPLv3) and verify `protobuf-java:4.32.0` BSD-3-Clause notice before release.
