package com.gungun.music.data.extension

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.webkit.CookieManager
import com.gungun.music.data.security.SecureCredentialStore
import com.gungun.music.domain.model.ResolvedStream
import com.gungun.music.domain.model.SourceCollection
import com.gungun.music.domain.model.SourceShelf
import com.gungun.music.domain.model.SourceType
import com.gungun.music.domain.model.Track
import com.gungun.music.extension.GungunMusicExtension
import dev.brahmkshatriya.echo.common.clients.AlbumClient
import dev.brahmkshatriya.echo.common.clients.ArtistClient
import dev.brahmkshatriya.echo.common.clients.ExtensionClient
import dev.brahmkshatriya.echo.common.clients.HomeFeedClient
import dev.brahmkshatriya.echo.common.clients.LibraryFeedClient
import dev.brahmkshatriya.echo.common.clients.LoginClient
import dev.brahmkshatriya.echo.common.clients.PlaylistClient
import dev.brahmkshatriya.echo.common.clients.SearchFeedClient
import dev.brahmkshatriya.echo.common.clients.TrackClient
import dev.brahmkshatriya.echo.common.helpers.ClientException
import dev.brahmkshatriya.echo.common.helpers.WebViewRequest
import dev.brahmkshatriya.echo.common.models.Album
import dev.brahmkshatriya.echo.common.models.Artist
import dev.brahmkshatriya.echo.common.models.Feed
import dev.brahmkshatriya.echo.common.models.ImageHolder
import dev.brahmkshatriya.echo.common.models.Playlist
import dev.brahmkshatriya.echo.common.models.Shelf
import dev.brahmkshatriya.echo.common.models.Streamable
import dev.brahmkshatriya.echo.common.models.Tab
import dev.brahmkshatriya.echo.common.models.User
import dev.brahmkshatriya.echo.common.settings.Settings
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile
import dev.brahmkshatriya.echo.common.models.Track as EchoTrack

/**
 * Adapts an Echo-format [ExtensionClient] (`.eapk` / `.apk`) to Stealth's
 * [GungunMusicExtension] interface so Echo music extensions run inside Stealth.
 */
class EchoExtensionAdapter(
    override val id: String,
    override val displayName: String,
    private val client: ExtensionClient
) : GungunMusicExtension {

    private val initMutex = Mutex()
    private var initialized = false
    private var credentialStore: SecureCredentialStore? = null

    val supportsWebViewLogin: Boolean
        get() = client is LoginClient.WebView

    val supportsLibraryFeed: Boolean
        get() = client is LibraryFeedClient

    // Keeps full Echo Track/Playlist/Album objects so loadTrack/loadTracks receive
    // the exact data and extras produced by the extension.
    private data class CachedStream(
        val stream: ResolvedStream,
        val expiresAtMs: Long
    )

    private val echoTrackCache = ConcurrentHashMap<String, EchoTrack>()
    private val resolvedStreamCache = ConcurrentHashMap<String, CachedStream>()
    private val echoPlaylistCache = ConcurrentHashMap<String, Playlist>()
    private val echoAlbumCache = ConcurrentHashMap<String, Album>()

    override fun onAttach(context: Context) {
        val store = SecureCredentialStore.forExtension(context.applicationContext, id)
        credentialStore = store
        runCatching { client.setSettings(SecureEchoSettings(store)) }
        (client as? LoginClient)?.let { loginClient ->
            restoreSavedUser()?.let { saved ->
                runCatching { loginClient.setLoginUser(saved) }
            }
        }
    }

    override fun onDetach() {
        echoTrackCache.clear()
        resolvedStreamCache.clear()
        echoPlaylistCache.clear()
        echoAlbumCache.clear()
        initialized = false
    }

    /** Clears any cached stream URL for [trackId] so the next resolve fetches a fresh URL. */
    fun invalidateStreamCache(trackId: String) {
        resolvedStreamCache.remove(trackId)
        echoTrackCache.remove(trackId)
    }

    fun getWebViewLoginRequest(): WebViewRequest<List<User>>? {
        return (client as? LoginClient.WebView)?.webViewRequest
    }

    suspend fun setLoginUser(user: User?) {
        ensureInitialized()
        val loginClient = client as? LoginClient ?: return
        loginClient.setLoginUser(user)
        saveUser(user)
        if (user == null) {
            // Clear only this extension's WebView cookies on logout so other sources stay signed in.
            clearScopedCookies()
        }
    }

    private fun clearScopedCookies() {
        runCatching {
            val initialUrl = (client as? LoginClient.WebView)?.webViewRequest?.initialUrl?.url ?: return
            val host = android.net.Uri.parse(initialUrl).host?.lowercase()?.takeIf { it.isNotBlank() }
            // Some sources (for example Spotify) start login on a data: page, so host is null.
            // Fall back to the extension id to find the origins to clear.
            val key = "${host.orEmpty()} ${id.lowercase()}"
            val origins = buildSet {
                host?.let { add("https://$it") }
                when {
                    key.contains("youtube") -> {
                        add("https://music.youtube.com")
                        add("https://www.youtube.com")
                    }
                    key.contains("spotify") -> {
                        add("https://accounts.spotify.com")
                        add("https://open.spotify.com")
                        add("https://www.spotify.com")
                    }
                }
            }
            if (origins.isEmpty()) return
            val cm = CookieManager.getInstance()
            for (origin in origins) {
                val raw = cm.getCookie(origin).orEmpty()
                raw.split(";").forEach { pair ->
                    val name = pair.substringBefore('=').trim()
                    if (name.isNotEmpty()) {
                        cm.setCookie(origin, "$name=; Max-Age=0; Path=/")
                    }
                }
            }
            cm.flush()
        }
    }

    suspend fun getCurrentUser(): User? {
        ensureInitialized()
        val loginClient = client as? LoginClient ?: return null
        return runCatching { loginClient.getCurrentUser() }.getOrNull() ?: restoreSavedUser()
    }

    private fun saveUser(user: User?) {
        val store = credentialStore ?: return
        if (user == null) {
            store.remove(KEY_SAVED_USER)
            return
        }
        val json = JSONObject().apply {
            put("id", user.id)
            put("name", user.name)
            user.subtitle?.let { put("subtitle", it) }
            if (user.extras.isNotEmpty()) {
                val extrasObj = JSONObject()
                user.extras.forEach { (k, v) -> extrasObj.put(k, v) }
                put("extras", extrasObj)
            }
        }
        store.putString(KEY_SAVED_USER, json.toString())
    }

    private fun restoreSavedUser(): User? {
        val raw = credentialStore?.getString(KEY_SAVED_USER) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            val extras = HashMap<String, String>()
            json.optJSONObject("extras")?.let { obj ->
                obj.keys().forEach { k -> extras[k] = obj.optString(k) }
            }
            User(
                id = json.getString("id"),
                name = json.optString("name", ""),
                subtitle = json.optString("subtitle").takeIf { it.isNotBlank() },
                extras = extras
            )
        }.getOrNull()
    }

    private suspend fun ensureInitialized() {
        if (initialized) return
        initMutex.withLock {
            if (initialized) return
            runCatching { client.onInitialize() }
            (client as? LoginClient)?.let { loginClient ->
                restoreSavedUser()?.let { saved ->
                    runCatching { loginClient.setLoginUser(saved) }
                }
            }
            runCatching { client.onExtensionSelected() }
            initialized = true
        }
    }

    companion object {
        private const val KEY_SAVED_USER = "__gungun_saved_user__"
    }

    override suspend fun getTrending(limit: Int): List<Track> {
        ensureInitialized()
        val homeClient = client as? HomeFeedClient
            ?: throw IllegalStateException("$displayName does not provide a home feed.")
        val feed = homeClient.loadHomeFeed()
        val tracks = collectTracksFromFeed(feed, limit, preferSongsTab = false)
        return tracks.map { toGungunTrack(it) }
    }

    override suspend fun search(query: String, limit: Int): List<Track> {
        ensureInitialized()
        val searchClient = client as? SearchFeedClient
            ?: throw IllegalStateException("$displayName does not support search.")
        val feed = searchClient.loadSearchFeed(query)
        val tracks = collectTracksFromFeed(feed, limit, preferSongsTab = true)
        return tracks.map { toGungunTrack(it) }
    }

    override suspend fun resolveStreamUrl(track: Track): String {
        return resolveStreamWithHeaders(track).url
    }

    /** Resolves both the playable URL and any required HTTP headers for [track]. */
    suspend fun resolveStreamWithHeaders(track: Track): ResolvedStream {
        val nowWallMs = System.currentTimeMillis()
        resolvedStreamCache[track.id]?.let { cached ->
            if (cached.expiresAtMs > nowWallMs) {
                Log.d("GungunPerf", "[$id] resolve cache hit for \"${track.title}\" (0 ms)")
                return cached.stream
            } else {
                resolvedStreamCache.remove(track.id)
            }
        }

        val totalStart = SystemClock.elapsedRealtime()
        ensureInitialized()
        val trackClient = client as? TrackClient
            ?: throw IllegalStateException("$displayName cannot resolve stream URLs.")

        val cachedEchoTrack = echoTrackCache[track.id]
        val loadedTrack = if (cachedEchoTrack != null && cachedEchoTrack.streamables.isNotEmpty()) {
            Log.d("GungunPerf", "[$id] loadTrack cache hit for \"${track.title}\"")
            cachedEchoTrack
        } else {
            val t0 = SystemClock.elapsedRealtime()
            val echoTrack = cachedEchoTrack ?: EchoTrack(
                id = track.id,
                title = track.title
            )
            val fetched = trackClient.loadTrack(echoTrack, isDownload = false)
            echoTrackCache[track.id] = fetched
            Log.d("GungunPerf", "[$id] loadTrack took ${SystemClock.elapsedRealtime() - t0} ms for \"${track.title}\"")
            fetched
        }

        val serverStreamables = loadedTrack.streamables
            .filter { it.type == Streamable.MediaType.Server }
            .sortedByDescending { it.quality }

        if (serverStreamables.isEmpty()) {
            throw IllegalStateException("$displayName returned no playable audio streams for \"${track.title}\".")
        }

        var lastError: Throwable? = null
        for ((idx, streamable) in serverStreamables.withIndex()) {
            val t1 = SystemClock.elapsedRealtime()
            try {
                val media = withTimeout(25_000L) {
                    trackClient.loadStreamableMedia(streamable, isDownload = false)
                }
                if (media is Streamable.Media.Server) {
                    val bestHttp = media.sources
                        .filterIsInstance<Streamable.Source.Http>()
                        .filter { !it.isVideo && !it.isLive }
                        .filter {
                            it.request.url.startsWith("https://")
                        }
                        .sortedWith(
                            compareByDescending<Streamable.Source.Http> { isPreferredM4a(it) }
                                .thenByDescending { it.quality }
                        )
                        .firstOrNull()
                    if (bestHttp != null) {
                        val resolved = ResolvedStream(
                            url = bestHttp.request.url,
                            headers = bestHttp.request.headers
                        )
                        resolvedStreamCache[track.id] = CachedStream(
                            stream = resolved,
                            expiresAtMs = System.currentTimeMillis() + 30L * 60L * 1000L
                        )
                        Log.d(
                            "GungunPerf",
                            "[$id] loadStreamableMedia #$idx (q=${streamable.quality}) took ${SystemClock.elapsedRealtime() - t1} ms, total=${SystemClock.elapsedRealtime() - totalStart} ms"
                        )
                        return resolved
                    }
                }
                Log.d("GungunPerf", "[$id] loadStreamableMedia #$idx returned no HTTP audio (${SystemClock.elapsedRealtime() - t1} ms)")
            } catch (t: Throwable) {
                lastError = t
                Log.w("GungunPerf", "[$id] loadStreamableMedia #$idx failed after ${SystemClock.elapsedRealtime() - t1} ms: ${t.message}")
            }
        }
        throw IllegalStateException(
            lastError?.message ?: "$displayName returned no HTTP audio URL for \"${track.title}\".",
            lastError
        )
    }

    /** Loads structured shelves (tracks + playlists/albums) from HomeFeedClient. */
    suspend fun loadHomeShelves(limitPerShelf: Int = 20): List<SourceShelf> {
        ensureInitialized()
        val homeClient = client as? HomeFeedClient ?: return emptyList()
        val feed = homeClient.loadHomeFeed()
        return extractShelvesFromFeed(feed, limitPerShelf)
    }

    /** Loads user's library/playlists when signed in (LibraryFeedClient). */
    suspend fun loadLibraryShelves(limitPerShelf: Int = 20): List<SourceShelf> {
        ensureInitialized()
        val libClient = client as? LibraryFeedClient ?: return emptyList()
        val feed = libClient.loadLibraryFeed()
        return extractShelvesFromFeed(feed, limitPerShelf)
    }

    /** Loads tracks inside a tapped [SourceCollection] (playlist or album). */
    suspend fun loadCollectionTracks(collection: SourceCollection): List<Track> {
        ensureInitialized()
        val feed: Feed<EchoTrack>? = if (collection.isPlaylist) {
            val playlistClient = client as? PlaylistClient ?: return emptyList()
            val pl = echoPlaylistCache[collection.id] ?: Playlist(id = collection.id, title = collection.title, isEditable = false)
            val loadedPl = runCatching { playlistClient.loadPlaylist(pl) }.getOrDefault(pl)
            echoPlaylistCache[collection.id] = loadedPl
            runCatching { playlistClient.loadTracks(loadedPl) }.getOrNull()
        } else {
            val albumClient = client as? AlbumClient ?: return emptyList()
            val al = echoAlbumCache[collection.id] ?: Album(id = collection.id, title = collection.title)
            val loadedAl = runCatching { albumClient.loadAlbum(al) }.getOrDefault(al)
            echoAlbumCache[collection.id] = loadedAl
            runCatching { albumClient.loadTracks(loadedAl) }.getOrNull()
        }
        val tracks = if (feed != null) {
            val tab = feed.notSortTabs.firstOrNull()
            loadAllPages(feed, tab, maxPages = 20)
        } else {
            emptyList()
        }
        return tracks.map {
            echoTrackCache[it.id] = it
            toGungunTrack(it)
        }
    }

    private fun Throwable.isAuthError(): Boolean = generateSequence(this) { it.cause }.any {
        it is ClientException.LoginRequired || it is ClientException.Unauthorized
    }

    private suspend fun <T : Any> loadAllPages(
        feed: Feed<T>,
        tab: Tab?,
        maxPages: Int
    ): List<T> {
        val data = runCatching { feed.getPagedData(tab) }.getOrElse { t ->
            if (t.isAuthError()) throw t
            return emptyList()
        }
        val result = ArrayList<T>()
        val seenTokens = HashSet<String>()
        var continuation: String? = null
        repeat(maxPages) {
            val page = runCatching { data.pagedData.loadPage(continuation) }.getOrElse { t ->
                if (t.isAuthError()) throw t
                return result
            }
            if (page.data.isEmpty()) return result
            result += page.data
            val next = page.continuation?.takeIf { it.isNotBlank() } ?: return result
            if (!seenTokens.add(next)) return result
            continuation = next
        }
        return result
    }

    /**
     * Resolves a shared Spotify link (track, album, playlist, artist or Liked Songs)
     * into a Stealth collection and its playable tracks.
     */
    suspend fun loadLinkContent(url: String): Pair<SourceCollection?, List<Track>>? {
        ensureInitialized()
        val (type, rawId) = parseSpotifyLink(url) ?: return null
        val uri = when {
            rawId.startsWith("spotify:") -> rawId
            type == "collection" -> "spotify:collection:$rawId"
            else -> "spotify:$type:$rawId"
        }
        return when (type) {
            "track" -> {
                val trackClient = client as? TrackClient ?: return null
                val loaded = runCatching {
                    trackClient.loadTrack(EchoTrack(id = uri, title = ""), isDownload = false)
                }.getOrElse { t ->
                    if (t.isAuthError()) throw t
                    return null
                }
                echoTrackCache[loaded.id] = loaded
                null to listOf(toGungunTrack(loaded))
            }
            "playlist", "collection" -> {
                val playlistClient = client as? PlaylistClient ?: return null
                val fallbackTitle = if (type == "collection") "Liked Songs" else "Spotify Playlist"
                val stub = Playlist(id = uri, title = fallbackTitle, isEditable = false)
                val loaded = runCatching { playlistClient.loadPlaylist(stub) }.getOrElse { t ->
                    if (t.isAuthError()) throw t
                    stub
                }
                echoPlaylistCache[loaded.id] = loaded
                val feed = playlistClient.loadTracks(loaded)
                val echoTracks = if (feed != null) {
                    loadAllPages(feed, feed.notSortTabs.firstOrNull(), maxPages = 40)
                } else {
                    emptyList()
                }
                if (echoTracks.isEmpty()) {
                    null
                } else {
                    echoTracks.forEach { echoTrackCache[it.id] = it }
                    val collection = SourceCollection(
                        id = loaded.id,
                        title = loaded.title.ifBlank { fallbackTitle },
                        subtitle = loaded.subtitle ?: loaded.authors.joinToString(", ") { it.name }.takeIf { it.isNotBlank() },
                        artworkUri = loaded.cover.toUrlOrNull(),
                        isPlaylist = true,
                        extensionId = id
                    )
                    collection to echoTracks.map { toGungunTrack(it) }
                }
            }
            "album" -> {
                val albumClient = client as? AlbumClient ?: return null
                val stub = Album(id = uri, title = "")
                val loaded = runCatching { albumClient.loadAlbum(stub) }.getOrElse { t ->
                    if (t.isAuthError()) throw t
                    stub
                }
                echoAlbumCache[loaded.id] = loaded
                val feed = albumClient.loadTracks(loaded)
                val echoTracks = if (feed != null) {
                    loadAllPages(feed, feed.notSortTabs.firstOrNull(), maxPages = 20)
                } else {
                    emptyList()
                }
                if (echoTracks.isEmpty()) {
                    null
                } else {
                    echoTracks.forEach { echoTrackCache[it.id] = it }
                    val collection = SourceCollection(
                        id = loaded.id,
                        title = loaded.title.ifBlank { "Spotify Album" },
                        subtitle = loaded.subtitle ?: loaded.artists.joinToString(", ") { it.name }.takeIf { it.isNotBlank() },
                        artworkUri = loaded.cover.toUrlOrNull(),
                        isPlaylist = false,
                        extensionId = id
                    )
                    collection to echoTracks.map { toGungunTrack(it) }
                }
            }
            "artist" -> {
                val artistClient = client as? ArtistClient ?: return null
                val stub = Artist(id = uri, name = "")
                val loaded = runCatching { artistClient.loadArtist(stub) }.getOrDefault(stub)
                val feed = artistClient.loadFeed(loaded) ?: return null
                val shelvesInFeed = loadAllPages(feed, feed.notSortTabs.firstOrNull(), maxPages = 2)
                val echoTracks = ArrayList<EchoTrack>()
                for (shelf in shelvesInFeed) {
                    when (shelf) {
                        is Shelf.Lists.Tracks -> echoTracks += shelf.list
                        is Shelf.Lists.Items -> echoTracks += shelf.list.filterIsInstance<EchoTrack>()
                        is Shelf.Item -> (shelf.media as? EchoTrack)?.let { echoTracks += it }
                        else -> Unit
                    }
                    if (echoTracks.size >= 50) break
                }
                if (echoTracks.isEmpty()) {
                    null
                } else {
                    val chosen = echoTracks.distinctBy { it.id }.take(50)
                    chosen.forEach { echoTrackCache[it.id] = it }
                    null to chosen.map { toGungunTrack(it) }
                }
            }
            else -> null
        }
    }

    /** Extracts a Spotify entity type and id from a URL or `spotify:` URI. */
    private fun parseSpotifyLink(input: String): Pair<String, String>? {
        val text = input.trim()
        val uriMatch = Regex(
            "spotify:(track|album|playlist|artist|collection):([A-Za-z0-9:_-]+)",
            RegexOption.IGNORE_CASE
        ).find(text)
        if (uriMatch != null) {
            return uriMatch.groupValues[1].lowercase() to uriMatch.groupValues[2]
        }
        val url = Regex("https?://[^\\s\"'<>]+").find(text)?.value ?: text
        val parsed = android.net.Uri.parse(url)
        val host = parsed.host?.lowercase().orEmpty()
        if (host != "open.spotify.com" && !host.endsWith(".spotify.com")) return null
        val segments = parsed.pathSegments.filter { it.isNotBlank() }
        val types = setOf("track", "album", "playlist", "artist", "collection")
        val typeIndex = segments.indexOfFirst { it.lowercase() in types }
        if (typeIndex < 0 || typeIndex + 1 >= segments.size) return null
        val type = segments[typeIndex].lowercase()
        var entityId = segments[typeIndex + 1]
        if (type == "collection") entityId = "tracks"
        return type to entityId
    }

    private suspend fun extractShelvesFromFeed(feed: Feed<Shelf>, limitPerShelf: Int): List<SourceShelf> {
        val shelves = ArrayList<SourceShelf>()
        val tabs = if (feed.notSortTabs.isEmpty()) listOf<Tab?>(null) else feed.notSortTabs.take(3)

        fun addItem(
            item: Any,
            tracks: MutableList<Track>,
            collections: MutableList<SourceCollection>
        ) {
            when (item) {
                is EchoTrack -> {
                    echoTrackCache[item.id] = item
                    tracks += toGungunTrack(item)
                }
                is Playlist -> {
                    echoPlaylistCache[item.id] = item
                    collections += SourceCollection(
                        id = item.id,
                        title = item.title,
                        subtitle = item.subtitle ?: item.authors.joinToString(", ") { it.name }.takeIf { it.isNotBlank() },
                        artworkUri = item.cover.toUrlOrNull(),
                        isPlaylist = true,
                        extensionId = id
                    )
                }
                is Album -> {
                    echoAlbumCache[item.id] = item
                    collections += SourceCollection(
                        id = item.id,
                        title = item.title,
                        subtitle = item.subtitle ?: item.artists.joinToString(", ") { it.name }.takeIf { it.isNotBlank() },
                        artworkUri = item.cover.toUrlOrNull(),
                        isPlaylist = false,
                        extensionId = id
                    )
                }
                else -> Unit
            }
        }

        suspend fun addShelf(shelf: Shelf, depth: Int) {
            when (shelf) {
                is Shelf.Lists.Tracks -> {
                    val tracks = shelf.list.take(limitPerShelf).map { t ->
                        echoTrackCache[t.id] = t
                        toGungunTrack(t)
                    }
                    if (tracks.isNotEmpty()) {
                        shelves += SourceShelf(id = shelf.id, title = shelf.title, tracks = tracks)
                    }
                }
                is Shelf.Lists.Items -> {
                    val tracks = ArrayList<Track>()
                    val collections = ArrayList<SourceCollection>()
                    for (item in shelf.list.take(limitPerShelf)) {
                        addItem(item, tracks, collections)
                    }
                    if (tracks.isNotEmpty() || collections.isNotEmpty()) {
                        shelves += SourceShelf(
                            id = shelf.id,
                            title = shelf.title,
                            tracks = tracks,
                            collections = collections
                        )
                    }
                }
                is Shelf.Item -> {
                    // Spotify returns Recently Played items as single Shelf.Item entries.
                    val tracks = ArrayList<Track>()
                    val collections = ArrayList<SourceCollection>()
                    addItem(shelf.media, tracks, collections)
                    if (tracks.isNotEmpty()) {
                        val existing = shelves.firstOrNull { it.id == "gungun_recent_items" }
                        if (existing != null) {
                            shelves[shelves.indexOf(existing)] = existing.copy(
                                tracks = (existing.tracks + tracks).distinctBy { it.id }.take(limitPerShelf)
                            )
                        } else {
                            shelves += SourceShelf(
                                id = "gungun_recent_items",
                                title = "Recently Played",
                                tracks = tracks.take(limitPerShelf)
                            )
                        }
                    }
                    if (collections.isNotEmpty()) {
                        shelves += SourceShelf(
                            id = shelf.id,
                            title = shelf.title.ifBlank { "More from your account" },
                            collections = collections.take(limitPerShelf)
                        )
                    }
                }
                is Shelf.Lists.Categories -> {
                    if (depth < 1) {
                        for (category in shelf.list.take(4)) {
                            val catFeed = category.feed ?: continue
                            val nested = loadAllPages(
                                catFeed,
                                catFeed.notSortTabs.firstOrNull(),
                                maxPages = 1
                            )
                            for (inner in nested) addShelf(inner, depth + 1)
                        }
                    }
                }
                is Shelf.Category -> {
                    if (depth < 1) {
                        val catFeed = shelf.feed ?: return
                        val nested = loadAllPages(
                            catFeed,
                            catFeed.notSortTabs.firstOrNull(),
                            maxPages = 1
                        )
                        for (inner in nested) addShelf(inner, depth + 1)
                    }
                }
                else -> Unit
            }
        }

        for (tab in tabs) {
            val shelvesInTab = loadAllPages(feed, tab, maxPages = 5)
            for (shelf in shelvesInTab) {
                addShelf(shelf, 0)
            }
        }
        return shelves
    }

    private fun isPreferredM4a(source: Streamable.Source.Http): Boolean {
        val url = source.request.url.lowercase()
        val title = source.title?.lowercase().orEmpty()
        if (title.contains("m4a") || title.contains("mp4") || title.contains("aac")) return true
        if (url.contains("mime=audio%2fmp4") || url.contains("mime=audio/mp4")) return true
        if (url.contains("itag=140") || url.contains("itag=141") || url.contains("itag=139") ||
            url.contains("itag=256") || url.contains("itag=258")
        ) return true
        val cleanPath = url.substringBefore('?')
        return cleanPath.endsWith(".m4a") || cleanPath.endsWith(".mp4") || cleanPath.endsWith(".aac")
    }

    private fun ImageHolder?.toUrlOrNull(): String? = when (this) {
        is ImageHolder.NetworkRequestImageHolder -> request.url
        is ImageHolder.ResourceUriImageHolder -> uri
        else -> null
    }

    /** Resolves the full Echo Track and first playable Server media for EchoDown. */
    suspend fun resolveEchoTrackAndServer(track: Track): Pair<EchoTrack, Streamable.Media.Server>? {
        ensureInitialized()
        val trackClient = client as? TrackClient ?: return null
        val echoTrack = echoTrackCache[track.id] ?: EchoTrack(
            id = track.id,
            title = track.title
        )
        val loadedTrack = runCatching { trackClient.loadTrack(echoTrack, isDownload = true) }
            .getOrElse { trackClient.loadTrack(echoTrack, isDownload = false) }
        echoTrackCache[track.id] = loadedTrack

        val serverStreamables = loadedTrack.streamables
            .filter { it.type == Streamable.MediaType.Server }
            .sortedByDescending { it.quality }
        for (streamable in serverStreamables) {
            val media = runCatching { trackClient.loadStreamableMedia(streamable, isDownload = true) }
                .getOrNull() ?: continue
            if (media is Streamable.Media.Server && media.sources.isNotEmpty()) {
                return loadedTrack to media
            }
        }
        return null
    }

    private suspend fun collectTracksFromFeed(
        feed: Feed<Shelf>,
        limit: Int,
        preferSongsTab: Boolean
    ): List<EchoTrack> {
        val result = ArrayList<EchoTrack>()
        val seenIds = HashSet<String>()

        fun addTrack(t: EchoTrack) {
            if (result.size >= limit) return
            if (t.id.isNotBlank() && seenIds.add(t.id)) {
                echoTrackCache[t.id] = t
                result += t
            }
        }

        fun extractFromShelf(shelf: Shelf) {
            if (result.size >= limit) return
            when (shelf) {
                is Shelf.Lists.Tracks -> shelf.list.forEach(::addTrack)
                is Shelf.Lists.Items -> shelf.list.forEach { item ->
                    if (item is EchoTrack) addTrack(item)
                }
                is Shelf.Item -> {
                    if (shelf.media is EchoTrack) addTrack(shelf.media as EchoTrack)
                }
                else -> Unit
            }
        }

        val tabsToLoad: List<Tab?> = if (feed.notSortTabs.isEmpty()) {
            listOf(null)
        } else if (preferSongsTab) {
            val songTabs = feed.notSortTabs.filter {
                val t = it.title.lowercase()
                t.contains("song") || t.contains("track") || t.contains("music") || t.contains("all")
            }
            if (songTabs.isNotEmpty()) songTabs else feed.notSortTabs
        } else {
            feed.notSortTabs
        }

        for (tab in tabsToLoad) {
            if (result.size >= limit) break
            val data = runCatching { feed.getPagedData(tab) }.getOrNull() ?: continue
            val page = runCatching { data.pagedData.loadPage(null) }.getOrNull() ?: continue
            page.data.forEach(::extractFromShelf)
        }

        return result
    }

    private fun toGungunTrack(echo: EchoTrack): Track {
        val artistText = echo.artists.joinToString(", ") { it.name }
            .ifBlank { echo.subtitle.orEmpty() }
            .ifBlank { displayName }
        val albumTitle = echo.album?.title.orEmpty()
        val artworkUrl = when (val cover = echo.cover) {
            is ImageHolder.NetworkRequestImageHolder -> cover.request.url
            is ImageHolder.ResourceUriImageHolder -> cover.uri
            else -> null
        }
        return Track(
            id = echo.id,
            sourceType = SourceType.EXTENSION,
            extensionId = id,
            externalId = echo.id,
            title = echo.title,
            artist = artistText,
            album = albumTitle,
            artworkUri = artworkUrl,
            durationMs = echo.duration ?: 0L,
            mediaUri = "gungun-extension://$id/${echo.id}",
            genre = echo.genres.firstOrNull().orEmpty(),
            isAvailable = true,
            isStreamable = true
        )
    }

    internal class SecureEchoSettings(
        private val store: SecureCredentialStore
    ) : Settings {
        override fun getString(key: String): String? = store.getString(key)
        override fun putString(key: String, value: String?) {
            store.putString(key, value)
        }

        override fun getStringSet(key: String): Set<String>? = store.getStringSet(key)
        override fun putStringSet(key: String, value: Set<String>?) {
            store.putStringSet(key, value)
        }

        override fun getInt(key: String): Int? = store.getInt(key)
        override fun putInt(key: String, value: Int?) {
            store.putInt(key, value)
        }

        override fun getBoolean(key: String): Boolean? = store.getBoolean(key)
        override fun putBoolean(key: String, value: Boolean?) {
            store.putBoolean(key, value)
        }
    }
}

/** Parsed metadata from an Echo `.eapk` / `.apk` binary `AndroidManifest.xml`. */
data class EchoManifestMeta(
    val id: String,
    val name: String,
    val version: String,
    val entryClass: String,
    val description: String?
)

/**
 * Extracts Echo `<meta-data>` entries from an `.eapk` archive's binary `AndroidManifest.xml`
 * without needing external APK parsing libraries.
 */
object EchoManifestParser {
    private const val MAX_MANIFEST_BYTES = 5L * 1024L * 1024L
    private const val CHUNK_STRING_POOL = 0x0001
    private const val CHUNK_START_ELEMENT = 0x0102
    private const val TYPE_STRING = 0x03

    fun parse(file: File): EchoManifestMeta? {
        val bytes = ZipFile(file).use { zip ->
            val entry = zip.getEntry("AndroidManifest.xml") ?: return null
            if (entry.size > MAX_MANIFEST_BYTES) return null
            zip.getInputStream(entry).use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_MANIFEST_BYTES) return null
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        }
        if (bytes.size < 8) return null

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val strings = ArrayList<String>()
        val meta = HashMap<String, String>()
        var packageName: String? = null

        var offset = 8
        while (offset + 8 <= bytes.size) {
            val chunkType = buf.getShort(offset).toInt() and 0xFFFF
            val headerSize = buf.getShort(offset + 2).toInt() and 0xFFFF
            val chunkSize = buf.getInt(offset + 4)
            if (chunkSize <= 0 || offset + chunkSize > bytes.size) break

            when (chunkType) {
                CHUNK_STRING_POOL -> {
                    parseStringPool(bytes, buf, offset, headerSize, strings)
                }
                CHUNK_START_ELEMENT -> {
                    if (offset + 28 <= bytes.size) {
                        val nameIdx = buf.getInt(offset + 20)
                        val attrStart = buf.getShort(offset + 24).toInt() and 0xFFFF
                        val attrSize = buf.getShort(offset + 26).toInt() and 0xFFFF
                        val attrCount = buf.getShort(offset + 28).toInt() and 0xFFFF
                        val tag = strings.getOrNull(nameIdx)

                        if (tag == "manifest" || tag == "meta-data") {
                            val attrs = HashMap<String, String>()
                            for (i in 0 until attrCount) {
                                val aOff = offset + 16 + attrStart + i * attrSize
                                if (aOff + 20 > bytes.size) break
                                val attrNameIdx = buf.getInt(aOff + 4)
                                val rawValIdx = buf.getInt(aOff + 8)
                                val dataType = bytes[aOff + 15].toInt() and 0xFF
                                val dataVal = buf.getInt(aOff + 16)
                                val key = strings.getOrNull(attrNameIdx) ?: continue
                                val value = when {
                                    rawValIdx in strings.indices -> strings[rawValIdx]
                                    dataType == TYPE_STRING && dataVal in strings.indices -> strings[dataVal]
                                    else -> dataVal.toString()
                                }
                                attrs[key] = value
                            }
                            if (tag == "manifest") {
                                packageName = attrs["package"]
                            } else if (tag == "meta-data") {
                                val k = attrs["name"]
                                val v = attrs["value"]
                                if (!k.isNullOrBlank() && v != null) {
                                    meta[k] = v
                                }
                            }
                        }
                    }
                }
            }
            offset += chunkSize
        }

        val entryClass = meta["class"]?.trim().orEmpty()
        if (entryClass.isBlank()) return null

        val rawId = meta["id"]?.trim().orEmpty()
            .ifBlank { packageName?.substringAfterLast('.')?.trim().orEmpty() }
            .lowercase()
            .replace(Regex("[^a-z0-9._-]"), "_")
        if (!rawId.matches(Regex("^[a-z0-9][a-z0-9._-]{1,40}$"))) return null

        val name = meta["name"]?.trim().orEmpty().ifBlank { rawId }
        val version = meta["version"]?.trim().orEmpty().ifBlank { "1.0.0" }
        val description = meta["description"]?.trim()?.takeIf { it.isNotEmpty() }

        return EchoManifestMeta(
            id = rawId,
            name = name,
            version = version,
            entryClass = entryClass,
            description = description
        )
    }

    private fun parseStringPool(
        bytes: ByteArray,
        buf: ByteBuffer,
        offset: Int,
        headerSize: Int,
        out: MutableList<String>
    ) {
        if (offset + 28 > bytes.size) return
        val stringCount = buf.getInt(offset + 8)
        val flags = buf.getInt(offset + 16)
        val stringsStart = buf.getInt(offset + 20)
        val isUtf8 = (flags and 0x100) != 0

        for (i in 0 until stringCount) {
            val idxPos = offset + headerSize + i * 4
            if (idxPos + 4 > bytes.size) break
            var sOff = offset + stringsStart + buf.getInt(idxPos)
            if (sOff < 0 || sOff >= bytes.size) {
                out += ""
                continue
            }
            val str = if (isUtf8) {
                val u16Len = bytes[sOff].toInt() and 0xFF
                sOff += if (u16Len and 0x80 != 0) 2 else 1
                var byteLen = bytes[sOff].toInt() and 0xFF
                sOff += 1
                if (byteLen and 0x80 != 0 && sOff < bytes.size) {
                    byteLen = ((byteLen and 0x7F) shl 8) or (bytes[sOff].toInt() and 0xFF)
                    sOff += 1
                }
                val end = (sOff + byteLen).coerceAtMost(bytes.size)
                String(bytes, sOff, (end - sOff).coerceAtLeast(0), Charsets.UTF_8)
            } else {
                var u16Len = buf.getShort(sOff).toInt() and 0xFFFF
                sOff += 2
                if (u16Len and 0x8000 != 0 && sOff + 2 <= bytes.size) {
                    u16Len = ((u16Len and 0x7FFF) shl 16) or (buf.getShort(sOff).toInt() and 0xFFFF)
                    sOff += 2
                }
                val byteLen = u16Len * 2
                val end = (sOff + byteLen).coerceAtMost(bytes.size)
                String(bytes, sOff, (end - sOff).coerceAtLeast(0), Charsets.UTF_16LE)
            }
            out += str
        }
    }
}
