# Online Music Audit — Stealth

## Current Architecture
- `domain/model/MusicModels.kt` defines `SourceType` (`LOCAL`, `EXTENSION`) and `Track.isOnline`.
- `extension/GungunMusicExtension.kt` is the extension contract: `getTrending`, `search`, `resolveStreamUrl`.
- `data/extension/ExtensionManager.kt` installs packages into app storage, loads them with `DexClassLoader`, and exposes trending/search/stream resolution.
- `data/local/db` has the `extensions` table (database version 2). Migration 1 → 2 removes legacy online rows.
- `ui/screens/ExploreScreen.kt` has the **+** install button, installed extension list with remove, search, and merged trending tracks.
- Legacy Audius integration (Remote API folder, database rows and UI) is removed.
