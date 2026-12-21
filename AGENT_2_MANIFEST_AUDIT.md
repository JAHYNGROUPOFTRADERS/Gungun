# Agent 2 — AndroidManifest, Permission & WorkManager Audit (PR-6, PR-7)

**Branch:** `remediation/agent-2-security`  
**Package:** `com.gungun.music`  
**Baseline:** `0eb1f85` (`Initial commit: Gungun Android music player`)

---

## 1. PR-6: `RECEIVE_BOOT_COMPLETED` Permission Audit

| Finding | Classification | Details |
|---|---|---|
| `RECEIVE_BOOT_COMPLETED` in merged APK manifest | **CONFIRMED** (transitive) | Not declared in `app/src/main/AndroidManifest.xml`; merged transitively by `androidx.work:work-runtime-ktx:2.12.0`. |
| App-level WorkManager usage | **NOT PRESENT IN CURRENT SOURCE** | Zero references to `WorkManager`, `Worker`, `CoroutineWorker`, `PeriodicWorkRequest`, `OneTimeWorkRequest`, or `BOOT_COMPLETED` receivers exist in `app/src/main/java`. |
| Action taken | Removed via manifest merger | Added `<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" tools:node="remove" />` to `app/src/main/AndroidManifest.xml`. |
| WorkManager dependency | Unchanged | `androidx.work:work-runtime-ktx:2.12.0` remains untouched because Agent 3 owns Gradle dependencies. `WorkManagerInitializer` still initializes safely via `androidx.startup.InitializationProvider`. |
| Future note | **REQUIRES RUNTIME TESTING** | If scheduled downloads or periodic background sync are added using WorkManager in a future PR, restore `RECEIVE_BOOT_COMPLETED` so reboot-persistent jobs reschedule properly. |

### Verification in Debug Merged Manifest
Inspected: `Android-project/app/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml`.  
- `android.permission.RECEIVE_BOOT_COMPLETED` is **absent**.
- `androidx.work.impl.background.systemalarm.RescheduleReceiver` remains `enabled="false"`, `exported="false"`.

---

## 2. PR-7: Exported Component Audit (Merged Debug Manifest)

| Component | Source / Library | Exported | Permission / Protection | Before | After | Rationale |
|---|---|---|---|---|---|---|
| `com.gungun.music.MainActivity` | App | `true` | `MAIN` / `LAUNCHER` | Exported | **Keep exported** | Required launcher entry point. |
| `com.gungun.music.player.GungunPlaybackService` | App | `true` | `foregroundServiceType="mediaPlayback"`, `MediaSessionService` | Exported | **Keep exported** | Required for Media3 `MediaSession`, lockscreen/notification controls, Bluetooth, and system media routing. |
| `androidx.media3.session.BluetoothValidationActivity` | `media3-session:1.11.0` | `true` | `android.permission.BLUETOOTH_PRIVILEGED` | Merged | **Keep exported** | **CONFIRMED** in merged manifest (not in app source). Required workaround for API 36/37 Bluetooth `MediaPlayerList.java` probe (`b/510644544`). Protected by privileged system permission; untrusted apps cannot invoke it. |
| `androidx.work.impl.background.systemjob.SystemJobService` | `work-runtime-ktx:2.12.0` | `true` | `android.permission.BIND_JOB_SERVICE` | Merged | **Keep exported** | Required system JobScheduler binding permission for WorkManager initialization. Untrusted apps cannot invoke it. |
| `androidx.profileinstaller.ProfileInstallReceiver` | `androidx.profileinstaller` | `true` | `android.permission.DUMP` | Merged | **Keep exported** | Standard AndroidX Baseline Profile receiver restricted to `DUMP` (system/adb). |
| `androidx.work.impl.diagnostics.DiagnosticsReceiver` | `work-runtime-ktx:2.12.0` | `true` | `android.permission.DUMP` | Merged | **Removed (`tools:node="remove"`)** | **CONFIRMED** unused in Gungun. Verified absent in merged debug manifest. |
| `androidx.compose.ui.tooling.PreviewActivity` | `compose-ui-tooling` (`debugImplementation`) | `true` | None (debug-only) | Merged (debug) | **Debug-only (unchanged)** | Only present via `debugImplementation`. Must be verified absent in release merged manifest (**REQUIRES RUNTIME TESTING** / release build check by Agent 3). |
| `androidx.startup.InitializationProvider` | `androidx.startup` | `false` | Internal | Not exported | **Keep not exported** | App startup initializer host. |
| `androidx.work.impl.foreground.SystemForegroundService` | `work-runtime-ktx:2.12.0` | `false` | Internal | Not exported | **Keep not exported** | Internal WorkManager service. |
| `androidx.work.impl.utils.ForceStopRunnable$BroadcastReceiver` | `work-runtime-ktx:2.12.0` | `false` | Internal | Not exported | **Keep not exported** | Internal WorkManager receiver. |
| `androidx.work.impl.background.systemalarm.RescheduleReceiver` | `work-runtime-ktx:2.12.0` | `false` | `enabled="false"` | Not exported | **Keep disabled & not exported** | Internal WorkManager receiver. |
| `androidx.room.MultiInstanceInvalidationService` | `room-runtime:2.8.5` | `false` | Internal | Not exported | **Keep not exported** | Internal Room DB service. |

---

## 3. Permission Audit (Merged Debug Manifest)

| Permission | Source | Status | Rationale |
|---|---|---|---|
| `INTERNET` | App | **Keep** | Required for online streaming extensions and artwork loading. |
| `ACCESS_NETWORK_STATE` | Library | **Keep** | Standard Media3/WorkManager/network connectivity check. |
| `FOREGROUND_SERVICE` | App | **Keep** | Required for background music playback. |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | App | **Keep** | Required on Android 14+ for media playback foreground service. |
| `POST_NOTIFICATIONS` | App | **Keep** | Required on Android 13+ for playback notification controls. |
| `WAKE_LOCK` | App | **Keep** | Required by ExoPlayer for uninterrupted background playback. |
| `READ_MEDIA_AUDIO` | App | **Keep** | Required on Android 13+ for local audio scanning. |
| `READ_EXTERNAL_STORAGE` | App | **Keep (`maxSdkVersion="32"`)** | Properly scoped to Android 12 and below. |
| `com.gungun.music.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | AndroidX Core | **Keep (`signature`)** | Signature-protected internal dynamic receiver permission. |
| `RECEIVE_BOOT_COMPLETED` | `work-runtime-ktx` | **Removed (`tools:node="remove"`)** | Unused by current codebase; verified absent in debug merged manifest. |

---

## 4. Release Manifest Limitation & Required Verification

Gradle release signing/R8 configuration is owned by Agent 3 (`app/build.gradle.kts` was not modified by Agent 2).  
After Agent 3 integrates release configuration, verify the **release** merged manifest (`processReleaseMainManifest`):

1. Run: `./gradlew processReleaseMainManifest --no-daemon`
2. Confirm `androidx.compose.ui.tooling.PreviewActivity` is **absent**.
3. Confirm `android.permission.RECEIVE_BOOT_COMPLETED` is **absent**.
4. Confirm `androidx.work.impl.diagnostics.DiagnosticsReceiver` is **absent**.
5. Confirm `android:networkSecurityConfig="@xml/network_security_config"`, `android:fullBackupContent="@xml/backup_rules"`, and `android:dataExtractionRules="@xml/data_extraction_rules"` are **present**.
6. Confirm `android:debuggable` is **absent / false**.
7. Test on device: app launch, local music scanning, background playback, Bluetooth media controls, and notification controls (**REQUIRES RUNTIME TESTING**).
