# Agent 3 — Privacy-Friendly Crash Reporting Report (PR-8)

_Branch: `remediation/agent-3-release-quality`_
_Date: 21 December 2026_

## Evaluation & Selection

- **Sentry / commercial SaaS SDKs:** Rejected for now to preserve Gungun's zero-tracker, minimal-dependency footprint and avoid introducing a large third-party SDK/telemetry dependency.
- **ACRA:** Viable, though adds extra dependencies and manifest/config surface.
- **Selected approach:** Lightweight, zero-dependency, self-hosted-ready Kotlin crash reporter (`com.gungun.music.crash`) using `HttpURLConnection` + a self-contained JSON encoder.

## Implementation Details

Files added:
- `Android-project/app/src/main/java/com/gungun/music/crash/SensitiveDataRedactor.kt`
- `Android-project/app/src/main/java/com/gungun/music/crash/CrashReportPayload.kt`
- `Android-project/app/src/main/java/com/gungun/music/crash/CrashReportTransport.kt`
- `Android-project/app/src/main/java/com/gungun/music/crash/CrashReporter.kt`
- `PRIVACY_POLICY.md`

Files updated:
- `Android-project/app/src/main/java/com/gungun/music/GungunApplication.kt` (installs uncaught exception handler chained to the previous handler)
- `Android-project/app/src/main/java/com/gungun/music/data/local/prefs/GungunPreferences.kt` (`crash_reporting_enabled`, default `false`)
- `Android-project/app/src/main/java/com/gungun/music/domain/model/MusicModels.kt` (`AppSettings.crashReportingEnabled = false`)
- `Android-project/app/src/main/java/com/gungun/music/ui/GungunViewModel.kt` (`setCrashReportingEnabled`, `isCrashEndpointConfigured`)
- `Android-project/app/src/main/java/com/gungun/music/ui/screens/SettingsScreen.kt` (opt-in toggle, clear explanation of data collected/excluded, live endpoint configuration status)

## Privacy & Security Guarantees

- **Opt-in only:** Disabled by default (`false`).
- **HTTPS-only:** `HttpCrashReportTransport` rejects any endpoint that does not start with `https://`.
- **Automatic redaction (`SensitiveDataRedactor`):** Strips `Bearer`/`Basic` tokens, JWTs, `Authorization`/`api_key`/`access_token`/`password` values, `Cookie`/`Set-Cookie` headers, YouTube/Google auth cookies (`SAPISID`, `SID`, `HSID`, `__Secure-*`), URL paths/queries, `content://`/`file://` URIs, local storage paths, and email addresses.
- **Data excluded:** No song titles, listening history, playlists, usernames, cookies, tokens, personal files, or advertising/device IDs.
- **Safe failure:** Offline queue holds at most 5 reports in app-private `filesDir/crash_reports/` and never crashes if disk or network fails. Disabling consent clears any queued reports.
- **Pure Kotlin JSON serialization:** Removed dependency on Android stub `org.json.JSONObject` after unit test caught JVM stub failure.

## Endpoint Status

- **End-to-end reporting:** **NOT CONFIGURED**
- `BuildConfig.CRASH_REPORT_ENDPOINT` defaults to `""` (empty string).
- To configure a self-hosted endpoint, set `GUNGUN_CRASH_ENDPOINT=https://<your-host>/ingest` in CI or `crashReportEndpoint=...` in gitignored `Android-project/keystore.properties`.
- Expected HTTP contract: `POST` with `Content-Type: application/json; charset=utf-8`; body contains `appVersionName`, `appVersionCode`, `buildType`, `sdkInt`, `deviceManufacturer`, `deviceModel`, `exceptionClass`, `message`, `stackTrace`, `timestampMs`. Return HTTP `2xx` to acknowledge and allow client deletion of the queued file.

## Verification

- `CrashReporterTest` (**VERIFIED**, passed in `:app:testDebugUnitTest`):
  - `redactorStripsTokensCookiesUrlsPathsAndEmails`
  - `disabledByDefaultAndWhenEndpointIsMissing`
  - `consentEnabledWithHttpsEndpointPersistsOfflineAndFlushes`
- Live HTTPS upload: **NOT TESTED** (no endpoint configured).
