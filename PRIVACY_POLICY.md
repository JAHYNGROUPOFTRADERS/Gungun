# Gungun Music — Privacy Policy

_Last updated: 21 December 2026_

Gungun Music (`com.gungun.music`) is built with a privacy-first design:

- **No advertisements.**
- **No third-party advertising or behavioral analytics SDKs.**
- **No forced account creation.**
- **Local-first storage:** Your listening history, favorites, playlists, queue, theme preferences, and optional local profile name/age/bio are stored on your device using Android Room and DataStore.

## Optional Crash Reporting

Gungun includes a lightweight, opt-in crash reporter designed for self-hosted endpoints:

- **Disabled by default.** Crash reporting does **not** run unless:
  1. You explicitly enable **Crash Reporting** in **Settings → Privacy**, **and**
  2. The application build was compiled with a valid HTTPS `GUNGUN_CRASH_ENDPOINT`.
- If a build does not configure `GUNGUN_CRASH_ENDPOINT`, no crash reports are ever transmitted even if the toggle is enabled.

### Data included when crash reporting IS enabled and configured

- App version name and version code
- Build type (`release` or `debug`)
- Android OS API level (`Build.VERSION.SDK_INT`)
- Device manufacturer and model (generic hardware identifiers only)
- Exception class name
- Redacted exception message and redacted stack trace
- Timestamp of the crash (UTC epoch milliseconds)

### Data explicitly NOT collected

- No song titles, artist names, album names, or listening history
- No playlists, favorites, or search queries
- No authentication tokens, bearer headers, API keys, or JWTs
- No login cookies or session identifiers
- No raw private stream URLs or URL query parameters
- No local file paths or personal audio files
- No advertising ID, ANDROID_ID, IMEI, or cross-app tracking identifiers

Before any crash report is persisted or transmitted, Gungun applies automated redaction (`SensitiveDataRedactor`) to strip bearer tokens, cookies, URL query strings, local storage paths, and email addresses.

## Online Music Extensions

When you use an online music extension (such as JioSaavn or YouTube Music extensions), network requests made by that extension go directly to the third-party service associated with the extension you selected. If you choose to sign in to a source via WebView, credentials/cookies are handled by that extension integration on your device. Please review the privacy policies of those third-party services separately.

## Your Controls

- **Clear Listening History:** Settings → Privacy → Clear Listening History
- **Disable Crash Reporting:** Settings → Privacy → Crash Reporting toggle (off by default)
- **Clear App Data:** Android Settings → Apps → Gungun → Storage → Clear data
