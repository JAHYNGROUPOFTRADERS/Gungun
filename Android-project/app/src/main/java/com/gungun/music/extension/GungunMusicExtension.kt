package com.gungun.music.extension

import android.content.Context
import com.gungun.music.domain.model.Track

/**
 * Contract for a third-party Stealth online music source package.
 *
 * A package is one .apk, .jar or .zip file. It must contain:
 *  1. `gungun-extension.json` at the archive root:
 *     {"id":"my-source","name":"My Source","version":"1.0.0",
 *      "entryClass":"com.example.MySourceExtension","description":"Optional text"}
 *  2. One class named by `entryClass`, compiled into the package, that implements this interface.
 *
 * Package code can use Stealth's runtime classes ([Track], coroutines, OkHttp, org.json)
 * and the Android framework. Stream resolution must return a fresh HTTPS URL each time;
 * Stealth never stores stream URLs in its database.
 */
interface GungunMusicExtension {
    val id: String
    val displayName: String

    /** Called once after the package is loaded. */
    fun onAttach(context: Context) {}

    /** Called before the package is unloaded. */
    fun onDetach() {}

    /** Return up to [limit] trending tracks for the Explore list. */
    suspend fun getTrending(limit: Int = 25): List<Track>

    /** Search this source for [query]. */
    suspend fun search(query: String, limit: Int = 25): List<Track>

    /** Resolve a fresh, playable HTTPS stream URL for [track] right before playback. */
    suspend fun resolveStreamUrl(track: Track): String
}
