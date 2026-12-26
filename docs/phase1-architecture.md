# Stereo architecture — Phase 1 (shared core)

Approved direction (2026-12-26): Kotlin Multiplatform + Compose
Multiplatform shared core/UI, Android playback via Media3, desktop
(Linux/Windows) playback via libVLC/vlcj, Room KMP shared data layer.

## What Phase 1 does

- Adds a `:core` module (pure Kotlin/JVM, no Android imports) under
  `Android-project/core`.
- Moves platform-independent code into `:core`, unchanged:
  domain models (`Track`, `PlaybackState`, playlists, streaming result
  types) and the smart-shuffle engine with its unit tests.
- Adds `StereoPlayer`, the platform-independent playback interface.
  `GungunPlayerManager` (Media3) now implements it; a desktop libVLC
  backend will implement the same contract.
- `AppSettings` stays in `:app` for now because it references Compose
  theme types. Package/applicationId `com.gungun.music` is unchanged
  for update/extension compatibility.

## What Phase 1 deliberately does not do

- No behaviour change, no UI change, no version bump, no release.
- `:core` is Kotlin/JVM, not yet a KMP module: converting it to
  `commonMain` (+ Android/desktop targets) is Phase 2, once the module
  boundary is proven in CI.
- Room, extensions, and the god files (ExploreScreen,
  EchoExtensionAdapter, ExtensionManager, GungunViewModel) are not
  moved yet.

## Next phases

1. Phase 2: convert `:core` to Kotlin Multiplatform (`commonMain`,
   Android + desktop JVM targets); move Room entities/DAOs to the
   shared data layer with migration tests.
2. Phase 3: Compose Multiplatform desktop shell (library, queue,
   playlists) with a libVLC/vlcj `StereoPlayer` implementation;
   Linux MPRIS / Windows SMTC media keys; per-OS installer CI.
3. Extensions on desktop only after publisher signature verification
   and sandboxing exist.
