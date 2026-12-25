<div align="center">

<img src="logo.png" alt="Stealth Logo" width="160" style="border-radius: 28px;" />

# Stealth

**Your Music. Your Mood. Your Rules.**

A modern, privacy-first Android music player crafted with **Jetpack Compose**, **Material 3**, **AndroidX Media3 (ExoPlayer)**, and a customizable **Liquid Glass** UI — built for both local device audio and user-installed third-party online music extensions.

![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026)-D8B77A?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.3.20-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.11.01-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Media3](https://img.shields.io/badge/Media3%20ExoPlayer-1.11.0-34A853?style=flat-square)
![Room](https://img.shields.io/badge/Room-2.8.5-00897B?style=flat-square)
![Ads](https://img.shields.io/badge/Ads%20%26%20Trackers-Zero-2E7D32?style=flat-square)

</div>

---

## Highlights

- **Liquid Glass Design System** — Frosted glass surfaces, soft ambient glow, floating navigation bar, and a live intensity slider with `Subtle`, `Balanced`, and `Rich` presets.
- **Dark, Light & System Themes + 7 Accents** — Choose between `Champagne`, `Copper`, `Sage`, `Sapphire`, `Rose`, `Amethyst`, and `Ember`, plus **Dynamic Album Tint** and **Reduced Motion** toggles.
- **Local Music Library (`MediaStoreScanner` + Room)** — Fast indexing of on-device audio with offline playback, one-tap rescanning, and local storage stats.
- **Media3 Audio Engine (`ExoPlayer`)** — Gapless playback, background foreground service (`GungunPlaybackService`), audio focus handling, lock-screen controls, and live codec badges.
- **Smart Queue & Smart Shuffle** — Reorderable queue with `NOW PLAYING` / `UP NEXT` badges, quick track removal, clear-queue control, and Smart Shuffle modes (`Pure`, `Smart`, `Discovery`).
- **Modular Online Extensions** — Ships with **zero** bundled scrapers or API keys. Users install compatible extension packages (`.eapk` / `.apk` / `.jar` / `.zip`) on demand from the **Explore** tab.
- **Privacy First** — No advertisements, no tracking SDKs, no forced accounts. Listening history, playlists, and favorites stay strictly on-device in Room.

---

## App Screenshots (18 Live Captures)

> Captured directly on a physical Android device running **Stealth**.

### 1. Splash, Home & Explore Feed

| Splash Screen | Explore Home (Dark) | Explore Feed (Scrolled) |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01_splash.jpg" alt="Splash Screen" width="240" /> | <img src="docs/screenshots/02_explore_home.jpg" alt="Explore Home Dark" width="240" /> | <img src="docs/screenshots/03_home_scrolled.jpg" alt="Explore Feed Scrolled" width="240" /> |
| Centered custom Stealth logo and wordmark over the warm dark ambient canvas during launch. | Main discovery hub with top search bar, filter chips (`All`, `Your Library`, `Trending`, `History`), refresh & overflow actions, **Song mixes**, and floating glass bottom navigation. | Continuous scrollable feed with album artwork thumbnails, duration labels, quick favorite, add-to-queue, download, and per-track overflow controls. |

### 2. Library Filters, Menus & Track Actions

| Your Library Filter | History Filter | Sources Overflow Menu |
| :---: | :---: | :---: |
| <img src="docs/screenshots/04_home_library.jpg" alt="Your Library Filter" width="240" /> | <img src="docs/screenshots/05_home_history.jpg" alt="History Filter" width="240" /> | <img src="docs/screenshots/06_home_menu.jpg" alt="Overflow Menu" width="240" /> |
| Dedicated chip view for saved/local library items with consistent top search and floating navigation bar. | Focused view for recent listening history stored strictly in the local Room database on-device. | Quick actions from the top-right overflow button: **Manage sources**, **Add source**, and profile **Sign out**. |

| Track Options Sheet | Now Playing | Playback Queue |
| :---: | :---: | :---: |
| <img src="docs/screenshots/07_track_options.jpg" alt="Track Options Bottom Sheet" width="240" /> | <img src="docs/screenshots/08_now_playing.jpg" alt="Now Playing Screen" width="240" /> | <img src="docs/screenshots/09_queue.jpg" alt="Queue Screen" width="240" /> |
| Liquid Glass modal bottom sheet for any track with instant **Download**, **Play next**, and **Add to queue** actions. | Full-screen player with large artwork, source indicator (`ONLINE` / local), favorite toggle, codec pill (`MPEG`), seek bar, Shuffle / Previous / Play-Pause / Next / Repeat controls, and queue button. | Live queue view showing total track count (`18 tracks`), **Smart** & **Shuffle** mode pills, `NOW PLAYING` / `UP NEXT` status badges, up/down reordering, play-next, and remove buttons. |

### 3. Search & Offline Downloads

| Search & Offline Downloads |
| :---: |
| <img src="docs/screenshots/10_search.jpg" alt="Search & Offline Downloads" width="240" /> |
| Unified search across **device songs and active online extensions**, showing indexed offline tracks (`Downloads & Offline (18)`) with instant **Play All** and **Shuffle** controls plus per-track favorite and queue buttons. |

### 4. Settings, Liquid Glass & Privacy

| Appearance & Accent Colors | Liquid Glass & Playback | Library, Storage & Privacy |
| :---: | :---: | :---: |
| <img src="docs/screenshots/11_settings_appearance.jpg" alt="Settings Appearance" width="240" /> | <img src="docs/screenshots/12_settings_liquid_glass.jpg" alt="Settings Liquid Glass" width="240" /> | <img src="docs/screenshots/13_settings_library_privacy.jpg" alt="Settings Library and Privacy" width="240" /> |
| Choose **System**, **Dark**, or **Light** theme and customize accent colors (**Champagne**, **Copper**, **Sage**, **Sapphire**, **Rose**, **Amethyst**, **Ember**), **Dynamic album tint**, and **Reduced motion**. | Real-time **Liquid Glass** intensity slider (`70%`) with **Subtle / Balanced / Rich** presets, **Gapless playback** toggle, and **Configure Smart Shuffle** button. | Displays indexed local track count (`18 tracks`), total device audio size (`125.1 MB`), **Rescan Device Music** action, and privacy statement confirming zero ads/trackers. |

| Sources Guide & Actions | Open Source Licenses | Account & About |
| :---: | :---: | :---: |
| <img src="docs/screenshots/14_settings_sources_guide.jpg" alt="Settings Sources Guide" width="240" /> | <img src="docs/screenshots/15_open_source_licenses.jpg" alt="Open Source Licenses" width="240" /> | <img src="docs/screenshots/16_account_about.jpg" alt="Account and About" width="240" /> |
| One-tap **Clear Listening History**, **Open Source Licenses**, and the **Sources Guide** card explaining how to install `.eapk` extensions from GitHub releases. | Transparent license viewer listing **18 verified libraries** with version, Maven coordinates, license name, and upstream source URLs. | Local user profile card (editable display name/age/bio via the pencil button) alongside the **Stealth** About card featuring the app logo and tagline. |

### 5. Light Mode Experience

| Settings (Light Mode) | Explore Home (Light Mode) |
| :---: | :---: |
| <img src="docs/screenshots/17_settings_light_mode.jpg" alt="Settings Light Mode" width="240" /> | <img src="docs/screenshots/18_explore_light_mode.jpg" alt="Explore Home Light Mode" width="240" /> |
| Warm cream Liquid Glass surfaces with deep high-contrast champagne accents, preserving full visual clarity across controls and sliders. | Bright, balanced discovery feed with soft card borders, crisp typography, and a translucent bottom navigation bar. |

---

## Streaming & Extension Architecture

Stealth deliberately ships **without** any built-in online music provider or embedded API keys. Online catalogues are powered by user-installed third-party extension packages:

1. **Install** — Open **Explore → Add source** and pick a compatible extension package (`.eapk`, `.apk`, `.jar`, or `.zip`). `ExtensionManager` copies it to app-private storage, validates `gungun-extension.json`, loads it via `DexClassLoader`, and registers it in Room (`extensions` table).
2. **Browse & Search** — `getTrending()` and `search()` across active extensions are merged into the feed with namespaced IDs (`ext_<extensionId>_<originalId>`).
3. **Resolve & Stream** — Before playback, `GungunPlayerManager` calls `resolveStreamUrl(track)` to obtain a fresh HTTPS URL and hands it directly to **Media3 ExoPlayer**. Stream URLs are never persisted in the database.

> **Security Note:** Extension code runs inside the app process with Stealth's network and storage permissions. Only install extension packages from sources you trust.

For the full specification, see [docs/EXTENSIONS.md](docs/EXTENSIONS.md) and [docs/STREAMING_ARCHITECTURE.md](docs/STREAMING_ARCHITECTURE.md).

---

## Tech Stack

| Layer | Library / Tool | Version |
| :--- | :--- | :--- |
| **Build / Language** | Android Gradle Plugin / Kotlin / KSP | `9.1.0` / `2.3.20` / `2.3.15` |
| **UI** | Jetpack Compose BOM + Material 3 + Extended Icons | `2026.11.01` |
| **Audio Engine** | AndroidX Media3 (ExoPlayer, Session, UI) | `1.11.0` |
| **Database** | Room (Runtime, KTX, KSP Compiler) | `2.8.5` |
| **Navigation** | Navigation Compose | `2.10.2` |
| **Async / Background** | Kotlin Coroutines / WorkManager | `1.11.0` / `2.12.0` |
| **Networking & Images** | Retrofit (Gson) / Coil 3 (Compose + OkHttp) | `3.0.0` / `3.7.0` |
| **Preferences** | DataStore Preferences | `1.2.1` |
| **Extension API** | `dev.brahmkshatriya.echo:common-android` | `1.0.0` |
| **SDK Targets** | `minSdk 26` / `compileSdk 37` / `targetSdk 37` | Java 17 |

---

## Building Locally

```bash
cd Android-project
./gradlew assembleDebug
```

To install onto a connected Android device with USB debugging enabled:

```bash
./gradlew installDebug
```

To run unit tests:

```bash
./gradlew testDebugUnitTest
```

---

## Repository Structure

```text
Gungun/
├── logo.png                          # Official Stealth app icon & README logo
├── README.md                         # Project overview & 18 device screenshots
├── Android-project/                  # Jetpack Compose + Media3 Android app
│   ├── app/src/main/java/com/gungun/music/
│   │   ├── data/                     # Room DB, DAOs, MediaStore scanner, extensions
│   │   ├── player/                   # Media3 ExoPlayer & PlaybackService
│   │   └── ui/                       # Liquid Glass theme, components, screens
│   └── gradle/libs.versions.toml     # Centralized dependency versions
├── docs/
│   ├── screenshots/                  # 18 optimized device captures used in README
│   ├── EXTENSIONS.md                 # Extension package format & interface
│   ├── STREAMING_ARCHITECTURE.md     # Online stream resolution flow
│   ├── IMPLEMENTATION_STATUS.md      # Feature checklist
│   ├── ECHO_LICENSE_COMPLIANCE.md    # Echo API licensing notes
│   └── SECURITY_AUTH_REPORT.md       # Security & auth review
├── PROJECT_AUDIT.md                  # Full repository audit
├── REMEDIATION_PLAN.md               # Hardening & remediation plan
└── THIRD_PARTY_DEPENDENCY_INVENTORY.md
```

---

## Documentation

- [Extension Specification](docs/EXTENSIONS.md)
- [Streaming Architecture](docs/STREAMING_ARCHITECTURE.md)
- [Implementation Status](docs/IMPLEMENTATION_STATUS.md)
- [Project Audit](PROJECT_AUDIT.md)
- [Remediation Plan](REMEDIATION_PLAN.md)
- [Third-Party Dependency Inventory](THIRD_PARTY_DEPENDENCY_INVENTORY.md)
- [Echo License Compliance](docs/ECHO_LICENSE_COMPLIANCE.md)
- [Security & Auth Report](docs/SECURITY_AUTH_REPORT.md)

---

<div align="center">

Made with care by **Yathartha** — *a gift to 28th April*.

</div>
