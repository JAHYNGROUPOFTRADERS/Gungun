# API Configuration & Streaming Architecture

## Online music through extensions
Stealth has no built-in online provider and no API keys. Online catalogues are third-party extension packages that the user installs from Explore with the **+** button. See `docs/EXTENSIONS.md` for the package format and interface.

## Streaming Flow
1. User installs an extension package (`.apk`, `.jar` or `.zip`) in Explore.
2. `ExtensionManager` copies the file to app-private storage, reads `gungun-extension.json`, loads the entry class with `DexClassLoader`, and saves the extension row in the `extensions` table.
3. Explore loads `getTrending()` and search calls `search()` on every active extension; returned tracks get `SourceType.EXTENSION` and IDs of the form `ext_<extensionId>_<originalId>`.
4. For playback, `GungunPlayerManager` sees an online track and calls `ExtensionManager.resolveStreamUrl(track)`.
5. The extension returns a fresh HTTPS URL. Media3 ExoPlayer plays it through `DefaultHttpDataSource.Factory` (redirects, 15s connect / 20s read timeouts, audio focus, lock-screen controls, background playback).
6. Extension stream URLs are never persisted; only local track IDs are stored in Room.
