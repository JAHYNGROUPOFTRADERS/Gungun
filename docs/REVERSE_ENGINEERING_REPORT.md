# Reverse Engineering Report — `rea/` (Static Analysis)

Date: 2026-12-20
Method: static only. Unzip of XAPK/APK, `strings` on `libapp.so`, DEX and `resources.arsc`. No device, no runtime tracing, no decompiler. Dart AOT symbol names are stripped, so Dart findings come from string constants and embedded package/source URIs.

## 1. Artifacts in `rea/`

| Artifact | What it is |
|---|---|
| `Music+OS+27+_+Glass,+Playlists_2.0.0_APKPure.xapk` | DrizL Music 2.0.0 (`com.frostedglass.musicos`), APKPure XAPK bundle (65 MB) |
| `base/`, `arm64/` | Unpacked DrizL base APK + arm64 split (`libapp.so`, `libflutter.so`, `libmpv.so`, `libquickjs.so`, `libzero_player_native.so`, ...) |
| `xapk_unpacked/` | Raw splits + `manifest.json` (19 splits: locales, arm64, xxhdpi) |
| `app-release.apk` | **Different app**: Echo Nightly (`dev.brahmkshatriya.echo.nightly`) v3.0.725, 2 DEX files, Kotlin |
| `app_release_unpacked/` | Unpacked Echo APK (DEX, resources, manifest) |
| `drizl_report.txt`, `osmusic_files.txt`, `dart_source_uris.txt`, `libapp_urls.txt` | Previous extraction output (manifest, 529 `package:osmusic/...` URIs, 2196 total Dart URIs, 55 URLs) |
| `freebuff-wrapped-2026-saved.png` | Unrelated screenshot |

---

## 2. DrizL Music 2.0.0 (`com.frostedglass.musicos`)

### 2.1 App facts
- Flutter (Dart AOT) app. `libapp.so` = 25,560,024 bytes, arm64-v8a.
- versionCode 44, versionName 2.0.0, compileSdk 37, minSdk 29, targetSdk 36.
- Application class: `com.pairip.application.Application` (Google Play Integrity / PairIP wrapper). License check activity `com.pairip.licensecheck.LicenseActivity`.
- Native libs: Flutter, mpv (`libmpv.so`), MediaKit helper, QuickJS (`libquickjs.so`), Zero player, Dart JNI.
- Monetization / tracking: Google Mobile Ads, Facebook Audience Network, Firebase Analytics, AdMob app ID + AD_ID permissions, GDPR consent flow (`core/services/ads/gdpr_consent`).
- Login: Google Sign-In + WebView cookie login to YouTube Music.
- Permissions: media audio read, Internet, foreground media playback, wake lock, ignore battery optimizations, biometric.

### 2.2 App architecture (from Dart URIs, 529 files under `package:osmusic/`)
Feature-first clean architecture: `presentation` (screens/controllers/widgets) → `domain` (entities/repositories) → `data` (datasources/repositories/models). State: Riverpod; routing: go_router; DI: get_it; storage: Hive, sqflite, flutter_secure_storage; HTTP: dio + cookie_jar, http; UI: custom "liquid glass" package (`liquid_glass_widgets`, `flutter_shaders_ui`, `inspire_blur`, `mesh_gradient`).

Feature module size (file counts):
- `features/player` 98 — now playing, lyrics, queue, engines, audio routing, lyric cut (video export), sleep timer, auto-play queue
- `features/library` 59 — playlists, favorites, recent, moments
- `features/youtube` 39 — artist page, playlist/album page, YT Music browsing UI
- `features/settings` 29
- `features/search` 14
- `features/home` 12
- `features/auth` 9

Core services (`core/services/`): `music/yt_music.dart`, `music/yt_music_api_client.dart`, `music/youtube_services.dart`, `music/inner_tube/inner_tube.dart`, `music/ytmusic/nav.dart`, `music/jiosaavn/{jiosaavn_source,track_matcher}.dart`, `lyrics_translation/`, `canvas/` (Canvas clips: repository, cache, artwork, sources), `artist/` (wordmark, signature, video), `home_widget/`, `ads/`, `auth/ytm_login.dart`.

### 2.3 Streaming pipeline (YouTube InnerTube)

Two-layer design: Dart layer + native Kotlin extractor.

Kotlin classes in `base/classes.dex` (`com.frostedglass.musicos.*`):
- `MainActivity.resolveStreamUrl` (multiple coroutines) → Dart-to-native entry via method channel `com.frostedglass.musicos/innertube`.
- `streaming.InnerTubeXStreamer` — main extractor. Log strings: "Trying InnerTubeX (Metrolist) pipeline for: ", "InnerTubeX pipeline failed; falling back to legacy: ". Has `ExtractionBundle`, `FailedStreamClients`, `PendingPlayback`, `prewarm`, `refreshAfterStreamRejection`, `registerPlaybackAfterListen`, `withEmbeddedConfigFallback`.
- `streaming.YouTubeSession`, `session.YouTubeSessionManager` — guest session mint, visitorData caching (`ensureVisitorData`, `mintGuestSession`, `refreshVisitorData`).
- `potoken.PoTokenGenerator`, `PoTokenWebView`, `PoTokenResult`, `JavaScriptUtilKt` — generates YouTube `po_token` by loading BotGuard JS in a hidden WebView. Script asset: `base/assets/po_token.html` ("BotGuard client for generating poTokens ... match BgUtils v3.2.0 patterns").
- `LyricCutChannel` / `LyricCutEncoderKt` — renders lyrics video ("lyric cut") natively.
- Other channels: `com.frostedglass.musicos/lyric_cut`, `.../native_ad_palette`.

Dart layer (`features/player/data/models/stream_http_proxy.dart`, `player_engine.dart`, `hm_streaming_data.dart`, `core/services/music/yt_music*.dart`):
- Endpoint: `https://www.youtube.com/youtubei/v1/player?prettyPrint=false`, context `INNERTUBE_CONTEXT`, `visitorData`, headers `X-Youtube-Client-Name`, `X-Youtube-Client-Version`, `X-Goog-Visitor-Id`, `X-Goog-Api-Key`.
- Public web API key hard-coded: `AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX30`.
- Embedded `innertube` package models from `com.github.innertube` (legacy) and `com.metrolist.innertubex` (InnerTubeX) — Metrolist is an open-source YT Music client; this is its extraction approach.
- `signatureCipher` handling present. Visitor data obtained from native guest session, cached prefs (`yt_visitor_data`), or scraped from `window.ytcfg.get('VISITOR_DATA')` / `INNERTUBE_CONTEXT`.
- Stream URLs are proxied through a local HTTP proxy (`127.0.0.1:` string, `stream_http_proxy.dart`) so players get the right headers/redirects; 403/rejection triggers `refreshAfterStreamRejection`.
- Login path: WebView to `https://accounts.google.com/ServiceLogin?service=youtube&continue=https://music.youtube.com`; `YtMusic.initNonLoggedIn` for guest mode.

Playback engines: `just_audio` (+ media_kit backend), `media_kit` (libmpv) for audio, `d_zero_player` + `ZeroNativeBridge` JNI, QuickJS (`libquickjs.so`). Audio service: `com.ryanheise.audioservice.AudioService` + own `MyAudioService`.

### 2.4 Other features found
- **Lyrics**: `features/player/data/lyrics/lyrics_service.dart` with provider registry. Providers (14 files): BiniLyrics, BetterLyrics, BetterLyricsPortato, LyricsPlus, Paxsenix (+ Spotify/Musixmatch variants), SimpMusic, Unison, YouTubeSubtitle, YtMusic/YouTube, Megalobiz, KuGou, LrcLib, Musixmatch, Genius. Order string in binary: `BiniLyrics,BetterLyrics,BetterLyricsPortato,Paxsenix,PaxsenixSpotify,PaxsenixMusixmatch,LyricsPlus,SimpMusic,Unison,YouTubeSubtitle,YouTube,Megalobiz,KuGou,LrcLib,Musixmatch,Genius`.
  Endpoints: `api-lyrics.simpmusic.org/v1/`, `api.betterlyrics.org`, `unison.betterlyrics.org/lyrics`, `lyrics.api.dacubeking.com/v2/lyrics`, `lyrics-api.boidu.dev`, `lyrics-api.binimum.org/`, `lrc.red/`, `apic.musixmatch.com/ws/1.1`, `genius.com/api/search/multi`, `megalobiz.com/searchall`, `api-lyrics.simpmusic.org`. TTML parser for synced lyrics, word-level timing.
- **Translation**: DeepL (`api.deepl.com`, `api-free.deepl.com`, header `DeepL-Auth-Key`), Google Translate (`translate.googleapis.com/translate_a/single`), OpenRouter (`openrouter.ai/api/v1/chat/completions`), plus transliteration.
- **Catalogs/metadata**: YouTube Music (primary), Apple Music (`itunes.apple.com/search`, `beta.music.apple.com`, `music.apple.com`), Spotify public embeds (`open.spotify.com/embed/playlist/`), Tidal resources (`resources.tidal.com/videos/`), JioSaavn source (`core/services/music/jiosaavn/` with track matcher), Canvas clips (`vivimusicanvas.mkmdevilmi.workers.dev/canvas.json`), `youtube_explode_dart` for video/stream info, `apple_music_cover_art`.
- **UI/UX**: liquid glass, ambient backdrop from artwork palette (`palette_generator_master`, `flutter_color_extractor`), animated art, home-screen widgets with album-art blur (Glance), share intent receiver, in-app review, backup/restore, multi-language (43 localizations).
- **Ads**: AdMob + Facebook native ads with custom layouts (`DrizlNativeAdFactory`, native ad palette channel), rewarded ads, install integrity check.
- **Auth**: Google Sign-In + WebView cookies; YouTube Music login.
- **Player extras**: lyric offset, sleep timer, volume/audio route selection, replay gain-ish settings, Auto browse tree.

---

## 3. Echo Nightly v3.0.725 (`rea/app-release.apk`, package `dev.brahmkshatriya.echo.nightly`)

- Kotlin/Android app (Java + Koin DI + Room + Media3/ExoPlayer + Coil). 2 DEX files (9.99 MB + 4.55 MB). AGP 8.12.2, revision `aafa00816bd8e4856cbe60c043966702e0efa6ba`. Size 18.7 MB, 1681 entries. Almost no native code (only datastore counter `.so`). DEX strings show an app label "Musica" (customized Echo build) alongside `Echo`.
- **Extension/plugin system** (`dev.brahmkshatriya.echo.extensions`): `ExtensionLoader`, `repo/DexLoader` (loads DEX code at runtime from external extension APKs/JARs), `repo/AppRepository`, `repo/ExtensionParser`, `InstallationUtils`, `ExtensionDatabase` (Room), built-in extensions `offline` and `unified` (merges all signed-in extensions into one feed), `WebViewClientFactory` (extension login via WebView), `TrackerExtension`/`LyricsExtension` extension points. Extensions fetched through GitHub API (`api.github.com/repos/`), `nightly.link`, extension channel `t.me/echo_extension`.
- **Capability interfaces** (`common/clients/`): Album, Artist, Download, Extension, Follow, Hide, HomeFeed, LibraryFeed, Like, Login, Lyrics, LyricsSearch, Playlist, PlaylistEdit, PlaylistEditCover, PlaylistEditorListener, PlaylistEditPrivacy, QuickSearch, Radio, Save, SearchFeed, SettingsChangeListener, Share, Track, TrackChapter, Tracker, TrackerMark. Any extension implements the subset it supports; UI is fed by the built-in `UnifiedExtension` fan-out.
- **Data**: Room DB with `UserEntity`, `ExtensionDao`, `DownloadEntity` (download queue/tasks, tag writing), Retrofit/OkHttp, protobuf/tink, DataStore.
- **Playback**: `playback.PlayerService` (Media3) with notification `PlayerCallback$ButtonReceiver`; home-screen widgets (`WidgetCircle`, `WidgetHorizontal`, `WidgetVertical`); extension management UI (`ManageExtensionsFragment`, `ExtensionsAddBottomSheet`, `ExtensionInfoFragment`, `ExtensionInstallerBottomSheet`, `ExtensionOpenerActivity`).
- URLs found: GitHub, `nightly.link`, `paste.rs`, Discord, Telegram extension channel, Google search; analytics via Firebase measurement.

---

## 4. Reusable patterns vs. risk notes

Safe, generic patterns worth copying:
1. **Provider registry with fallback chain** — DrizL lyrics (14 providers, ordered, cache + workers) and Echo (capability interfaces + unified extension fan-out). Gungun can use the same shape for online catalogs (Audius today, Jamendo/Radio Browser later).
2. **Stream URL proxy + re-resolve on rejection** — DrizL resolves, plays through a local proxy that injects headers, and re-resolves on 403 (`refreshAfterStreamRejection`). This matches Gungun's `AudiusRepository.resolveStreamUrl` design and would make it more robust.
3. **Separation of catalog source vs. stream resolver** — JioSaavn source is matched to metadata and used only for stream resolution (`track_matcher`).
4. **Modular extension model** — Echo loads each source as its own extension and merges them; too heavy for Gungun now, but the `OnlineMusicProvider` interface from `ONLINE_MUSIC_AUDIT.md` is the same idea.
5. **Synced lyrics pipeline** — TTML parser, word-level sync, offset control, translation as a separate post-step.

Risk / do not copy:
- DrizL's core streaming bypasses YouTube's protections: it extracts googlevideo URLs with `signatureCipher` + BotGuard `po_token` minted in a hidden WebView, reuses the Metrolist InnerTube pipeline, and proxies streams. That likely violates YouTube ToS and may break legal terms; also uses a hard-coded public API key. Do not ship this in Gungun.
- DrizL wraps the app in `com.pairip.application.Application` (Play Integrity / PairIP) and includes ad SDKs + Facebook Audience Network; Gungun is documented as "zero ads / zero trackers".
- Scraping lyrics sites (Genius, Musixmatch, Megalobiz, KuGou) has similar ToS issues; open APIs like LrcLib have clearer terms.
- Echo's `DexLoader` executes code from downloaded extension packages; it needs signature checks and sandboxing.

## 5. Limits of this analysis
- Findings are from string tables and DEX class names only. Function bodies, constants inside native code and Dart VM snapshots were not decompiled (no jadx/apktool installed; Dart AOT has stripped names).
- No live network calls were made to any endpoint listed. Endpoint existence and current behavior are unverified.
- `#` in `app-release.apk` label shows "Musica" and "Echo"; the exact store listing name was not checked.
