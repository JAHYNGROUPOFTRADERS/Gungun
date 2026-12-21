package com.gungun.music.data.extension

import android.content.Context
import android.content.SharedPreferences
import com.gungun.music.domain.model.ResolvedStream
import com.gungun.music.domain.model.SourceCollection
import com.gungun.music.domain.model.SourceShelf
import com.gungun.music.domain.model.SourceType
import com.gungun.music.domain.model.Track
import com.gungun.music.extension.GungunMusicExtension
import com.gungun.music.security.NetworkSecurityPolicy
import com.gungun.music.security.SecureCredentialStore
import dev.brahmkshatriya.echo.common.clients.AlbumClient
import dev.brahmkshatriya.echo.common.clients.ExtensionClient
import dev.brahmkshatriya.echo.common.clients.HomeFeedClient
import dev.brahmkshatriya.echo.common.clients.LibraryFeedClient
import dev.brahmkshatriya.echo.common.clients.LoginClient
import dev.brahmkshatriya.echo.common.clients.PlaylistClient
import dev.brahmkshatriya.echo.common.clients.SearchFeedClient
import dev.brahmkshatriya.echo.common.clients.TrackClient
import dev.brahmkshatriya.echo.common.helpers.WebViewRequest
import dev.brahmkshatriya.echo.common.models.Album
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
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile
import dev.brahmkshatriya.echo.common.models.Track as EchoTrack

/**
 * Adapts an Echo-format [ExtensionClient] (`.eapk` / `.apk`) to Gungun's
 * [GungunMusicExtension] interface so Echo music extensions run inside Gungun.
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

    // Keeps full Echo Track/Playlist/Album objects so loadTrack/loadTracks receive
    // the exact data and extras produced by the extension.
    private val echoTrackCache = ConcurrentHashMap<String, EchoTrack>()
    private val echoPlaylistCache = ConcurrentHashMap<String, Playlist>()
    private val echoAlbumCache = ConcurrentHashMap<String, Album>()

    override fun onAttach(context: Context) {
        val store = SecureCredentialStore.createForExtension(context, id)
        credentialStore = store
        runCatching { client.setSettings(SharedPreferencesEchoSettings(store)) }
        (client as? LoginClient)?.let { loginClient ->
            restoreSavedUser()?.let { saved ->
                runCatching { loginClient.setLoginUser(saved) }
            }
        }
    }

    override fun onDetach() {
        echoTrackCache.clear()
        echoPlaylistCache.clear()
        echoAlbumCache.clear()
        initialized = false
    }

    fun getWebViewLoginRequest(): WebViewRequest<List<User>>? {
        return (client as? LoginClient.WebView)?.webViewRequest
    }

    suspend fun setLoginUser(user: User?) {
        ensureInitialized()
        val loginClient = client as? LoginClient ?: return
        loginClient.setLoginUser(user)
        saveUser(user)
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
        ensureInitialized()
        val trackClient = client as? TrackClient
            ?: throw IllegalStateException("$displayName cannot resolve stream URLs.")
        val echoTrack = echoTrackCache[track.id] ?: EchoTrack(
            id = track.id,
            title = track.title
        )
        val loadedTrack = trackClient.loadTrack(echoTrack, isDownload = false)
        echoTrackCache[track.id] = loadedTrack

        val serverStreamables = loadedTrack.streamables
            .filter { it.type == Streamable.MediaType.Server }
            .sortedByDescending { it.quality }

        if (serverStreamables.isEmpty()) {
            throw IllegalStateException("$displayName returned no playable audio streams for \"${track.title}\".")
        }

        var lastError: Throwable? = null
        var rejectedInsecureReason: String? = null
        for (streamable in serverStreamables) {
            try {
                val media = trackClient.loadStreamableMedia(streamable, isDownload = false)
                if (media is Streamable.Media.Server) {
                    val candidates = media.sources
                        .filterIsInstance<Streamable.Source.Http>()
                        .filter { !it.isVideo }
                        .sortedByDescending { it.quality }
                    for (candidate in candidates) {
                        when (val validation = NetworkSecurityPolicy.validateStreamUrl(candidate.request.url)) {
                            is NetworkSecurityPolicy.UrlValidationResult.Allowed -> {
                                return ResolvedStream(
                                    url = validation.normalizedUrl,
                                    headers = candidate.request.headers
                                )
                            }
                            is NetworkSecurityPolicy.UrlValidationResult.Rejected -> {
                                rejectedInsecureReason = validation.reason
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw IllegalStateException(
            lastError?.message
                ?: rejectedInsecureReason
                ?: "$displayName returned no secure HTTPS audio URL for \"${track.title}\".",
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
            runCatching { feed.getPagedData(tab).pagedData.loadPage(null).data }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        return tracks.map {
            echoTrackCache[it.id] = it
            toGungunTrack(it)
        }
    }

    private suspend fun extractShelvesFromFeed(feed: Feed<Shelf>, limitPerShelf: Int): List<SourceShelf> {
        val shelves = ArrayList<SourceShelf>()
        val tabs = if (feed.notSortTabs.isEmpty()) listOf<Tab?>(null) else feed.notSortTabs.take(3)
        for (tab in tabs) {
            val data = runCatching { feed.getPagedData(tab) }.getOrNull() ?: continue
            val page = runCatching { data.pagedData.loadPage(null) }.getOrNull() ?: continue
            for (shelf in page.data) {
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
                        if (tracks.isNotEmpty() || collections.isNotEmpty()) {
                            shelves += SourceShelf(
                                id = shelf.id,
                                title = shelf.title,
                                tracks = tracks,
                                collections = collections
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
        return shelves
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

    /**
     * Echo [Settings] implementation backed by [SecureCredentialStore] (Android Keystore AES-256-GCM).
     *
     * Keeps the secondary `SharedPreferences` constructor for source compatibility with
     * `ExtensionManager.kt` (Agent 1). Agent 1 should migrate to [forExtension] so download-helper
     * extension settings also use encrypted storage and legacy migration.
     */
    internal class SharedPreferencesEchoSettings private constructor(
        private val store: SecureCredentialStore?,
        private val fallbackPrefs: SharedPreferences?
    ) : Settings {
        constructor(store: SecureCredentialStore) : this(store = store, fallbackPrefs = null)

        @Deprecated(
            message = "Use forExtension(context, extensionId) for Keystore-backed encrypted storage.",
            replaceWith = ReplaceWith("SharedPreferencesEchoSettings.forExtension(context, extensionId)")
        )
        constructor(prefs: SharedPreferences) : this(store = null, fallbackPrefs = prefs)

        override fun getString(key: String): String? =
            store?.getString(key) ?: fallbackPrefs?.getString(key, null)

        override fun putString(key: String, value: String?) {
            if (store != null) {
                store.putString(key, value)
            } else {
                fallbackPrefs?.edit()?.apply { if (value == null) remove(key) else putString(key, value) }?.apply()
            }
        }

        override fun getStringSet(key: String): Set<String>? =
            store?.getStringSet(key) ?: fallbackPrefs?.getStringSet(key, null)

        override fun putStringSet(key: String, value: Set<String>?) {
            if (store != null) {
                store.putStringSet(key, value)
            } else {
                fallbackPrefs?.edit()?.apply { if (value == null) remove(key) else putStringSet(key, value) }?.apply()
            }
        }

        override fun getInt(key: String): Int? =
            if (store != null) store.getInt(key)
            else if (fallbackPrefs?.contains(key) == true) fallbackPrefs.getInt(key, 0) else null

        override fun putInt(key: String, value: Int?) {
            if (store != null) {
                store.putInt(key, value)
            } else {
                fallbackPrefs?.edit()?.apply { if (value == null) remove(key) else putInt(key, value) }?.apply()
            }
        }

        override fun getBoolean(key: String): Boolean? =
            if (store != null) store.getBoolean(key)
            else if (fallbackPrefs?.contains(key) == true) fallbackPrefs.getBoolean(key, false) else null

        override fun putBoolean(key: String, value: Boolean?) {
            if (store != null) {
                store.putBoolean(key, value)
            } else {
                fallbackPrefs?.edit()?.apply { if (value == null) remove(key) else putBoolean(key, value) }?.apply()
            }
        }

        companion object {
            fun forExtension(context: Context, extensionId: String): SharedPreferencesEchoSettings =
                SharedPreferencesEchoSettings(SecureCredentialStore.createForExtension(context, extensionId))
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
    private const val CHUNK_STRING_POOL = 0x0001
    private const val CHUNK_START_ELEMENT = 0x0102
    private const val TYPE_STRING = 0x03

    fun parse(file: File): EchoManifestMeta? {
        val bytes = ZipFile(file).use { zip ->
            val entry = zip.getEntry("AndroidManifest.xml") ?: return null
            zip.getInputStream(entry).use { it.readBytes() }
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
