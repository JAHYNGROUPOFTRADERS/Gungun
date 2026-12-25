# Stealth Online Extensions

Stealth does not ship a built-in online catalogue. Online music comes from third-party extension packages that the user installs in the Explore tab with the **+** button.

## Package format

An extension is one file (`.apk`, `.jar` or `.zip`). It contains:

1. `gungun-extension.json` at the archive root:

```json
{
  "id": "my-source",
  "name": "My Source",
  "version": "1.0.0",
  "entryClass": "com.example.mysource.MySourceExtension",
  "description": "Optional one-line description"
}
```

- `id`: 2-41 characters, lowercase letters, digits, `.`, `-` or `_`. It is the extension key.
- `entryClass`: the class that implements the Stealth extension interface.
- `name` and `entryClass` are required. `version` defaults to `1.0.0`.

2. Compiled code for the entry class. Stealth loads the package code at runtime with a `DexClassLoader`, so the class must be present inside the package as DEX code.

## Extension interface

Package code implements `com.gungun.music.extension.GungunMusicExtension`:

```kotlin
interface GungunMusicExtension {
    val id: String
    val displayName: String
    fun onAttach(context: Context) {}
    fun onDetach() {}
    suspend fun getTrending(limit: Int = 25): List<Track>
    suspend fun search(query: String, limit: Int = 25): List<Track>
    suspend fun resolveStreamUrl(track: Track): String
}
```

At runtime the package sees Stealth's classes (`Track`, `SourceType`, coroutines, OkHttp, org.json) through the app class loader, plus the Android framework.

## How Stealth uses it

- **Install:** Explore **+** button → user picks a file → Stealth copies it to app storage (`files/extensions/<id>.pkg`), validates the manifest, loads the entry class, saves the extension in the Room table `extensions`.
- **Browse:** `getTrending(limit)` from all active extensions is merged into the Explore feed.
- **Search:** `search(query, limit)` is called for each active extension.
- **Play:** before playback of an extension track, Stealth calls `resolveStreamUrl(track)` on the that extension and passes the fresh URL to Media3 ExoPlayer. Stream URLs are never stored in the database. Extension track IDs are namespaced as `ext_<extensionId>_<originalId>`.
- **Remove:** the delete button calls `onDetach()`, deletes the DB row and the package file.

## Safety

Extension code runs inside the Stealth process with Stealth's network and storage access. Only install packages you trust.

## Database change (version 2)

Migration 1 → 2 creates the `extensions` table and deletes old legacy online rows (`sourceType = 'AUDIUS'`) from `tracks`, plus any dangling rows in `playlist_tracks`, `favorites`, `listening_history` and `queue_entries`.
