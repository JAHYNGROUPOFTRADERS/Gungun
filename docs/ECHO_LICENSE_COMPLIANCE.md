# Echo & Third-Party License Compliance Report (PROMPT 1 — Part B)

- **Date:** 2026-12-21
- **Branch:** `remediation/audit-and-hardening`
- **Status:** **REQUIRES INDEPENDENT IP/LEGAL REVIEW** — this document does not constitute legal clearance.

---

## 1. Content Sources Removed vs. Retained

| Source / Artifact | Previous Status | Current Status | Action Taken |
|---|---|---|---|
| `saavn_music.eapk` (unofficial JioSaavn API) | Bundled in `assets/extensions/` & auto-seeded | **REMOVED from APK** | Deleted from `Android-project/app/src/main/assets/extensions/`; `seedBundledExtensions()` removed. |
| `youtube_music.eapk` (YTM-kt / NewPipe scraping) | Bundled in `assets/extensions/` & auto-seeded | **REMOVED from APK** | Deleted from `Android-project/app/src/main/assets/extensions/`; `seedBundledExtensions()` removed. |
| `echodown.eapk` (FFmpegKit downloader) | Bundled in `assets/extensions/` & auto-seeded | **REMOVED from APK** | Deleted from `Android-project/app/src/main/assets/extensions/`; `seedBundledExtensions()` removed. |
| Local device playback (`MediaStoreScanner`) | Active | **RETAINED** | Preserved fully (`Search` → Downloads & Offline Music, playlists, favorites, history, queue). |
| User-initiated package import (`GungunMusicExtension` / Echo adapter) | Auto-seeded + unconsented import | **RETAINED (hardened)** | Manual import only, ZIP path/size validation, SHA-256 fingerprint preview, explicit user consent dialog before loading. |

> **Important:** Removing the bundled scraping `.eapk` files does **not** automatically make the application legally cleared. The Echo API dependency, distribution terms, and any user-imported packages still require review.

---

## 2. Classification of Echo Usage in Stealth

| Component / File | Relationship to Echo | Applicable License | Obligations / Notes |
|---|---|---|---|
| Echo app source code (`dev.brahmkshatriya.echo.nightly`) | **NOT copied** | N/A | Only published Maven artifact `common-android:1.0.0` is depended on. |
| `dev.brahmkshatriya.echo:common-android:1.0.0` (Maven dependency) | **External API dependency** (`ExtensionClient`, `HomeFeedClient`, `SearchFeedClient`, `LibraryFeedClient`, `PlaylistClient`, `AlbumClient`, `TrackClient`, `LoginClient`, `DownloadClient`, `Track`, `Playlist`, `Album`, `Shelf`, `Feed`, `Streamable`, `User`, `WebViewRequest`, `DownloadContext`) | **Unabandon Public License (UPL)** (`https://github.com/brahmkshatriya/echo/blob/main/LICENSE.md`) | Verified from Maven POM metadata (`common-android-1.0.0.pom`). **Review exact UPL text with an IP lawyer** to confirm source-disclosure, attribution, and compatibility with your intended license and distribution model. |
| `EchoExtensionAdapter.kt`, `EchoWebViewLoginDialog.kt`, `ExtensionManager.kt` | **Independently written integration code** implementing/calling Echo's published interfaces | Stealth's own license (subject to UPL linking/derivative-work interpretation) | Flagged for **IP lawyer review** regarding whether linking to `common-android` creates derivative-work obligations under UPL. |
| `GungunMusicExtension.kt`, UI screens, Room DB, `SmartShuffleEngine`, `MediaStoreScanner` | **Independently implemented** (no Echo dependency) | Stealth's own license | Zero dependency on Echo. |
| FFmpegKit, BouncyCastle, jsoup, Rhino/script engines | Previously embedded inside **removed** `.eapk` files | LGPL/GPL (FFmpegKit), MIT (jsoup/BouncyCastle), MPL-2.0 (Rhino) | **No longer bundled** in Stealth's APK after removing `echodown.eapk` and `youtube_music.eapk`. |

---

## 3. Compliance Options (Do Not Change App License Automatically)

1. **Option 1 — Comply with UPL terms:** Publish Stealth under terms compatible with the Unabandon Public License, keep full attribution, and include the full UPL license text.
2. **Option 2 — Remove Echo dependency entirely:** Remove `dev.brahmkshatriya.echo:common-android:1.0.0`, `EchoExtensionAdapter.kt`, and `EchoWebViewLoginDialog.kt`, keeping only Stealth's own `GungunMusicExtension` interface for authorized sources. (Recommended if you want zero UPL obligations or closed-source distribution.)
3. **Option 3 — Obtain permission:** Contact the Echo maintainer (`brahmkshatriya`) for separate licensing permission if needed.

*No application license was changed automatically and no private source code was published.*
