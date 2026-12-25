package com.gungun.music.data.extension

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.gungun.music.data.local.db.ExtensionDao
import com.gungun.music.data.local.db.ExtensionEntity
import com.gungun.music.data.security.SecureCredentialStore
import com.gungun.music.domain.model.OnlineErrorKind
import com.gungun.music.domain.model.OnlineResult
import com.gungun.music.domain.model.ResolvedStream
import com.gungun.music.domain.model.SourceCollection
import com.gungun.music.domain.model.SourceShelf
import com.gungun.music.domain.model.SourceType
import com.gungun.music.domain.model.StreamingResolver
import com.gungun.music.domain.model.Track
import com.gungun.music.extension.GungunMusicExtension
import dalvik.system.DexClassLoader
import dev.brahmkshatriya.echo.common.clients.DownloadClient
import dev.brahmkshatriya.echo.common.clients.ExtensionClient
import dev.brahmkshatriya.echo.common.clients.HomeFeedClient
import dev.brahmkshatriya.echo.common.helpers.ClientException
import dev.brahmkshatriya.echo.common.helpers.WebViewRequest
import dev.brahmkshatriya.echo.common.models.DownloadContext
import dev.brahmkshatriya.echo.common.models.Progress
import dev.brahmkshatriya.echo.common.models.User
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile

data class InstalledExtension(
    val id: String,
    val name: String,
    val version: String,
    val description: String?,
    val entryClass: String,
    val fileName: String,
    val installedAtMs: Long,
    val supportsSignIn: Boolean = false,
    val supportsLibrary: Boolean = false,
    val signedInUserName: String? = null
)

/**
 * Validated package staged in app-private storage awaiting explicit user consent
 * before any code inside the package is loaded or executed.
 */
data class PendingExtensionInstall(
    val id: String,
    val name: String,
    val version: String,
    val description: String?,
    val entryClass: String,
    val sha256Hex: String,
    val sizeBytes: Long,
    val tempFilePath: String,
    val formatLabel: String
)

/** Content resolved from an external source link (for example a shared Spotify link). */
data class LinkContent(
    val title: String,
    val tracks: List<Track>,
    val collection: SourceCollection? = null
)

/**
 * Installs, loads and runs third-party Stealth online music extension packages.
 *
 * Package files are copied into app-private storage, their manifest is validated, and their
 * entry class is loaded at runtime with a DexClassLoader. Packages are untrusted code:
 * they run inside the Stealth process, so only install packages from sources you trust.
 */
class ExtensionManager(
    private val context: Context,
    private val dao: ExtensionDao
) : StreamingResolver {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val extDir = File(context.filesDir, "extensions").apply { mkdirs() }
    private val optRoot = File(context.codeCacheDir, "gungun_extensions").apply { mkdirs() }
    private val nativeLibRoot = File(context.filesDir, "ext_native_libs").apply { mkdirs() }

    private val loaded = ConcurrentHashMap<String, GungunMusicExtension>()
    @Volatile
    private var downloadClient: DownloadClient? = null
    @Volatile
    private var downloadExtId: String? = null
    @Volatile
    private var downloadInitReady = CompletableDeferred<Boolean>()
    private val _downloadReady = MutableStateFlow(false)
    val downloadReady: StateFlow<Boolean> = _downloadReady.asStateFlow()

    private val httpClient = OkHttpClient()

    private val _extensions = MutableStateFlow<List<InstalledExtension>>(emptyList())
    val extensions: StateFlow<List<InstalledExtension>> = _extensions.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    init {
        scope.launch { restoreInstalled() }
    }

    private suspend fun restoreInstalled() {
        try {
            // Note: Bundled scraping extensions are intentionally NOT auto-seeded.
            // Only packages explicitly inspected and consented to by the user are loaded.
            val entities = runCatching { dao.getAll() }.getOrDefault(emptyList())
            val active = mutableListOf<InstalledExtension>()
            for (entity in entities) {
                runCatching {
                    ensureLoaded(entity)
                    val ext = loaded[entity.id] ?: return@runCatching
                    val user = (ext as? EchoExtensionAdapter)?.let {
                        if (it.supportsWebViewLogin) runCatching { it.getCurrentUser() }.getOrNull() else null
                    }
                    active += entity.toInstalled(
                        supportsSignIn = (ext as? EchoExtensionAdapter)?.supportsWebViewLogin == true,
                        supportsLibrary = (ext as? EchoExtensionAdapter)?.supportsLibraryFeed == true,
                        signedInUserName = user?.name?.takeIf { it.isNotBlank() }
                    )
                }.onFailure {
                    // Keep the DB entry so transient failures never permanently drop a source.
                    android.util.Log.e("ExtensionManager", "Failed to load extension ${entity.id}", it)
                }
            }
            _extensions.value = active
        } finally {
            _isInitialized.value = true
        }
    }

    /**
     * Stages a user-picked extension file, validates its ZIP structure and manifest,
     * and computes its SHA-256 fingerprint WITHOUT loading or executing any code.
     */
    suspend fun inspectPackage(uri: Uri): Result<PendingExtensionInstall> = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(uri)
                ?: error("Cannot open the selected file.")
            input.use { stageAndInspect(it) }
        }
    }

    /** Downloads a source package from a GitHub release link and stages it for consent. */
    suspend fun downloadSourcePackage(url: String): Result<PendingExtensionInstall> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!url.startsWith("https://github.com/")) error("Unsupported source link.")
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Stealth")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) error("Download failed (HTTP ${response.code}).")
                    val body = response.body ?: error("Download failed: empty response.")
                    body.byteStream().use { stageAndInspect(it) }
                }
            }
        }

    private fun stageAndInspect(input: InputStream): PendingExtensionInstall {
        val tempFile = File(extDir, "staged_${System.currentTimeMillis()}.pkg")
        try {
            var totalRead = 0L
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(8192)
            tempFile.outputStream().use { target ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    totalRead += read
                    if (totalRead > MAX_PACKAGE_BYTES) {
                        error("Extension package exceeds the maximum allowed size (${MAX_PACKAGE_BYTES / (1024 * 1024)} MB).")
                    }
                    digest.update(buffer, 0, read)
                    target.write(buffer, 0, read)
                }
            }
            if (totalRead == 0L) error("The selected file is empty.")

            validateArchiveIntegrity(tempFile)
            val manifest = parseManifest(tempFile)
            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            return PendingExtensionInstall(
                id = manifest.id,
                name = manifest.name,
                version = manifest.version,
                description = manifest.description,
                entryClass = manifest.entryClass,
                sha256Hex = sha256,
                sizeBytes = totalRead,
                tempFilePath = tempFile.absolutePath,
                formatLabel = manifest.formatLabel
            )
        } catch (t: Throwable) {
            if (tempFile.exists()) {
                tempFile.setWritable(true)
                tempFile.delete()
            }
            throw t
        }
    }

    /** Deletes a staged package when the user cancels the consent dialog. */
    fun discardStagedPackage(pending: PendingExtensionInstall) {
        runCatching {
            val f = File(pending.tempFilePath)
            if (f.exists()) {
                f.setWritable(true)
                f.delete()
            }
        }
    }

    /** Installs a previously inspected package after explicit user consent. */
    suspend fun installConfirmed(pending: PendingExtensionInstall): Result<InstalledExtension> =
        withContext(Dispatchers.IO) {
            runCatching {
                val tempFile = File(pending.tempFilePath)
                if (!tempFile.isFile) error("Staged extension file is no longer available.")
                try {
                    val id = pending.id
                    if (loaded.containsKey(id)) unload(id)
                    runCatching { dao.delete(id) }

                    val fileName = "$id.pkg"
                    val target = File(extDir, fileName)
                    if (target.exists()) target.setWritable(true)
                    tempFile.copyTo(target, overwrite = true)
                    target.setReadOnly()

                    val entity = ExtensionEntity(
                        id = id,
                        name = pending.name,
                        version = pending.version,
                        entryClass = pending.entryClass,
                        fileName = fileName,
                        description = pending.description,
                        enabled = true,
                        installedAtMs = System.currentTimeMillis()
                    )
                    try {
                        ensureLoaded(entity, fresh = true)
                        dao.upsert(entity)
                        publish()
                        entity.toInstalled()
                    } catch (t: Throwable) {
                        unload(id)
                        target.setWritable(true)
                        target.delete()
                        runCatching { dao.delete(id) }
                        publish()
                        throw t
                    }
                } finally {
                    if (tempFile.exists()) {
                        tempFile.setWritable(true)
                        tempFile.delete()
                    }
                }
            }
        }

    /** Installs (or replaces) an extension from a user-picked file URI (convenience wrapper). */
    suspend fun install(uri: Uri): Result<InstalledExtension> =
        inspectPackage(uri).fold(
            onSuccess = { installConfirmed(it) },
            onFailure = { Result.failure(it) }
        )

    private fun validateArchiveIntegrity(file: File) {
        ZipFile(file).use { zip ->
            var count = 0
            var totalUncompressed = 0L
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                count++
                if (count > MAX_ARCHIVE_ENTRIES) {
                    error("Extension archive contains too many entries ($count).")
                }
                val name = entry.name
                if (name.contains("..") || name.startsWith("/")) {
                    error("Extension archive contains an unsafe path: $name")
                }
                if (entry.size > 0) {
                    totalUncompressed += entry.size
                    if (totalUncompressed > MAX_UNCOMPRESSED_BYTES) {
                        error("Extension archive decompresses to more than the maximum allowed size (${MAX_UNCOMPRESSED_BYTES / (1024 * 1024)} MB).")
                    }
                }
            }
            if (count == 0) error("Extension archive is empty.")
        }
    }

    /** Removes an installed extension and its code file. */
    suspend fun uninstall(id: String) {
        withContext(Dispatchers.IO) {
            unload(id)
            runCatching { dao.delete(id) }
            runCatching { File(extDir, "$id.pkg").delete() }
            publish()
        }
    }

    suspend fun getTrending(limit: Int = 25, sourceId: String? = null): OnlineResult<List<Track>> =
        withContext(Dispatchers.IO) {
            val active = activeExtensions(sourceId)
            if (active.isEmpty()) return@withContext OnlineResult.Success(emptyList())
            val tracks = mutableListOf<Track>()
            var lastError: Throwable? = null
            for (extension in active) {
                runCatching { extension.getTrending(limit) }
                    .onSuccess { list -> tracks += list.take(limit).map { wrapTrack(extension.id, it) } }
                    .onFailure { lastError = it }
            }
            if (tracks.isEmpty() && lastError != null) {
                OnlineResult.Error(
                    message = lastError.message ?: "Could not load trending tracks.",
                    kind = classifyError(lastError),
                    cause = lastError
                )
            } else {
                OnlineResult.Success(tracks.distinctBy { it.id }.take(limit))
            }
        }

    suspend fun search(query: String, limit: Int = 25, sourceId: String? = null): OnlineResult<List<Track>> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.isEmpty()) return@withContext OnlineResult.Success(emptyList())
            val active = activeExtensions(sourceId)
            if (active.isEmpty()) return@withContext OnlineResult.Success(emptyList())
            val tracks = mutableListOf<Track>()
            var lastError: Throwable? = null
            for (extension in active) {
                runCatching { extension.search(q, limit) }
                    .onSuccess { list -> tracks += list.take(limit).map { wrapTrack(extension.id, it) } }
                    .onFailure { lastError = it }
            }
            if (tracks.isEmpty() && lastError != null) {
                OnlineResult.Error(
                    message = lastError.message ?: "Search failed.",
                    kind = classifyError(lastError),
                    cause = lastError
                )
            } else {
                OnlineResult.Success(tracks.distinctBy { it.id }.take(limit))
            }
        }

    fun getWebViewLoginRequest(sourceId: String): WebViewRequest<List<User>>? {
        return (loaded[sourceId] as? EchoExtensionAdapter)?.getWebViewLoginRequest()
    }

    suspend fun completeLogin(sourceId: String, user: User): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val adapter = loaded[sourceId] as? EchoExtensionAdapter
                    ?: error("The source is not available.")
                adapter.setLoginUser(user)
                publish()
            }
        }

    suspend fun signOut(sourceId: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                (loaded[sourceId] as? EchoExtensionAdapter)?.setLoginUser(null)
                publish()
            }
        }
    }

    /**
     * Downloads an online track to `Music/Gungun/` through the DownloadClient source only.
     * When no download source is installed, downloads are refused.
     */
    suspend fun downloadTrack(track: Track): OnlineResult<String> = withContext(Dispatchers.IO) {
        val dc = downloadClient
            ?: return@withContext OnlineResult.Error(
                message = "Add the download source first to download songs.",
                kind = OnlineErrorKind.UNAVAILABLE
            )
        val extId = track.extensionId
            ?: return@withContext OnlineResult.Error(
                message = "This track has no music source.",
                kind = OnlineErrorKind.UNAVAILABLE
            )
        val adapter = loaded[extId] as? EchoExtensionAdapter
            ?: return@withContext OnlineResult.Error(
                message = "The music source for this track is not available.",
                kind = OnlineErrorKind.UNAVAILABLE
            )

        val safeBase = "${track.artist} - ${track.title}"
            .replace(Regex("[^A-Za-z0-9._()\\- ]"), "_")
            .trim()
            .take(80)
            .ifBlank { "gungun_track" }

        runCatching { downloadInitReady.await() }

        return@withContext runCatching {
            val originalId = track.externalId ?: track.id.removePrefix(idPrefix(extId))
            val originalTrack = track.copy(id = originalId, extensionId = null)
            val (echoTrack, server) = adapter.resolveEchoTrackAndServer(originalTrack)
                ?: error("No downloadable media for this song.")
            val progress = MutableStateFlow(Progress())
            val ctx = DownloadContext(
                extensionId = extId,
                track = echoTrack,
                context = null
            )
            runCatching { dc.selectServer(ctx) }
            val sources = dc.selectSources(ctx, server)
            if (sources.isEmpty()) error("No download source available for this song.")
            val files = sources.map { source -> dc.download(progress, ctx, source) }
            val merged = if (files.size > 1) dc.merge(progress, ctx, files) else files.first()
            val tagged = runCatching { dc.tag(progress, ctx, merged) }.getOrDefault(merged)
            val ext = tagged.extension.ifBlank { "m4a" }
            val savedPath = saveFileToMusicDir(tagged, "$safeBase.$ext", guessAudioMime(ext))
            runCatching { tagged.delete() }
            "Downloaded \"${track.title}\" to $savedPath."
        }.fold(
            onSuccess = { OnlineResult.Success(it) },
            onFailure = {
                OnlineResult.Error(
                    message = it.message ?: "Failed to download \"${track.title}\".",
                    kind = OnlineErrorKind.UNAVAILABLE,
                    cause = it
                )
            }
        )
    }

    private fun guessAudioMime(ext: String): String = when (ext.lowercase()) {
        "mp3" -> "audio/mpeg"
        "ogg", "opus" -> "audio/ogg"
        "flac" -> "audio/flac"
        "webm" -> "audio/webm"
        else -> "audio/mp4"
    }

    private fun saveFileToMusicDir(source: File, fileName: String, mimeType: String): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Gungun")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create MediaStore entry.")
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Could not open MediaStore output stream.")
            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return "Music/Gungun"
        } else {
            @Suppress("DEPRECATION")
            val publicDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Gungun")
            val dest = runCatching {
                publicDir.mkdirs()
                val target = File(publicDir, fileName)
                source.copyTo(target, overwrite = true)
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(target.absolutePath),
                    arrayOf(mimeType),
                    null
                )
                target
            }.getOrNull()
            if (dest != null) return "Music/Gungun"

            // Fallback to app-specific external Music directory if WRITE_EXTERNAL_STORAGE isn't granted
            val appMusicDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "Gungun")
            appMusicDir.mkdirs()
            val fallbackTarget = File(appMusicDir, fileName)
            source.copyTo(fallbackTarget, overwrite = true)
            return "Gungun Music folder"
        }
    }

    private fun extractNativeLibs(file: File, extId: String): String? {
        val abis = Build.SUPPORTED_ABIS.orEmpty()
        if (abis.isEmpty()) return null
        val outDir = File(nativeLibRoot, extId)
        var extracted = false
        ZipFile(file).use { zip ->
            for (abi in abis) {
                val prefix = "lib/$abi/"
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (!entry.isDirectory && entry.name.startsWith(prefix) && entry.name.endsWith(".so")) {
                        outDir.mkdirs()
                        val libName = entry.name.substringAfterLast('/')
                        val target = File(outDir, libName)
                        if (!target.exists() || target.length() != entry.size) {
                            zip.getInputStream(entry).use { input ->
                                target.outputStream().use { output ->
                                    val buffer = ByteArray(8192)
                                    var written = 0L
                                    while (true) {
                                        val read = input.read(buffer)
                                        if (read <= 0) break
                                        written += read
                                        if (written > MAX_NATIVE_LIB_BYTES) {
                                            error("Extension native library exceeds the maximum allowed size (${MAX_NATIVE_LIB_BYTES / (1024 * 1024)} MB).")
                                        }
                                        output.write(buffer, 0, read)
                                    }
                                }
                            }
                            target.setReadOnly()
                        }
                        extracted = true
                    }
                }
                if (extracted) break
            }
        }
        return if (extracted) outDir.absolutePath else null
    }

    fun invalidateStreamCache(track: Track) {
        val extId = track.extensionId ?: return
        val adapter = loaded[extId] as? EchoExtensionAdapter ?: return
        val originalId = track.externalId ?: track.id.removePrefix(idPrefix(extId))
        adapter.invalidateStreamCache(originalId)
    }

    override suspend fun resolveStreamUrl(track: Track): OnlineResult<String> {
        return when (val res = resolveStream(track)) {
            is OnlineResult.Success -> OnlineResult.Success(res.data.url)
            is OnlineResult.Error -> res
        }
    }

    override suspend fun resolveStream(track: Track): OnlineResult<ResolvedStream> =
        withContext(Dispatchers.IO) {
            val extensionId = track.extensionId
                ?: return@withContext OnlineResult.Error(
                    message = "Track has no extension source.",
                    kind = OnlineErrorKind.UNAVAILABLE
                )
            val extension = loaded[extensionId]
                ?: return@withContext OnlineResult.Error(
                    message = "The extension that provides this track is not installed.",
                    kind = OnlineErrorKind.UNAVAILABLE
                )
            val originalId = track.externalId ?: track.id.removePrefix(idPrefix(extensionId))
            val originalTrack = track.copy(
                id = originalId,
                extensionId = null,
                mediaUri = "gungun-extension://$extensionId/$originalId"
            )
            try {
                val resolved = if (extension is EchoExtensionAdapter) {
                    extension.resolveStreamWithHeaders(originalTrack)
                } else {
                    ResolvedStream(extension.resolveStreamUrl(originalTrack))
                }
                val url = resolved.url.trim()
                if (url.startsWith("https://")) {
                    OnlineResult.Success(resolved.copy(url = url))
                } else {
                    OnlineResult.Error(
                        message = "Extension returned no playable HTTPS stream URL.",
                        kind = OnlineErrorKind.UNAVAILABLE
                    )
                }
            } catch (t: Throwable) {
                OnlineResult.Error(
                    message = t.message ?: "Extension failed to resolve the stream.",
                    kind = OnlineErrorKind.UNAVAILABLE,
                    cause = t
                )
            }
        }

    suspend fun getHomeShelves(sourceId: String, limitPerShelf: Int = 20): List<SourceShelf> =
        withContext(Dispatchers.IO) {
            val adapter = loaded[sourceId] as? EchoExtensionAdapter ?: return@withContext emptyList()
            runCatching {
                adapter.loadHomeShelves(limitPerShelf).map { shelf ->
                    shelf.copy(tracks = shelf.tracks.map { wrapTrack(sourceId, it) })
                }
            }.getOrDefault(emptyList())
        }

    suspend fun getLibraryShelves(sourceId: String, limitPerShelf: Int = 20): List<SourceShelf> =
        withContext(Dispatchers.IO) {
            val adapter = loaded[sourceId] as? EchoExtensionAdapter ?: return@withContext emptyList()
            runCatching {
                adapter.loadLibraryShelves(limitPerShelf).map { shelf ->
                    shelf.copy(tracks = shelf.tracks.map { wrapTrack(sourceId, it) })
                }
            }.getOrDefault(emptyList())
        }

    suspend fun getCollectionTracks(collection: SourceCollection): OnlineResult<List<Track>> =
        withContext(Dispatchers.IO) {
            val adapter = loaded[collection.extensionId] as? EchoExtensionAdapter
                ?: return@withContext OnlineResult.Error("Source is not available.", OnlineErrorKind.UNAVAILABLE)
            runCatching {
                adapter.loadCollectionTracks(collection).map { wrapTrack(collection.extensionId, it) }
            }.fold(
                onSuccess = { OnlineResult.Success(it) },
                onFailure = {
                    OnlineResult.Error(
                        message = it.message ?: "Could not load playlist tracks.",
                        kind = classifyError(it),
                        cause = it
                    )
                }
            )
        }

    /** Opens a shared source link (Spotify track, playlist, album or Liked Songs) and loads its tracks. */
    suspend fun loadSourceLink(url: String, sourceId: String = SPOTIFY_SOURCE_ID): OnlineResult<LinkContent> =
        withContext(Dispatchers.IO) {
            val adapter = loaded[sourceId] as? EchoExtensionAdapter
                ?: return@withContext OnlineResult.Error(
                    message = "The Spotify source is not added yet.",
                    kind = OnlineErrorKind.UNAVAILABLE
                )
            val resolvedUrl = resolveRedirects(url)
            runCatching {
                val (collection, tracks) = adapter.loadLinkContent(resolvedUrl)
                    ?: error("This link is not a Spotify track, playlist or album.")
                if (tracks.isEmpty()) error("No playable tracks were found in this link.")
                LinkContent(
                    title = collection?.title ?: tracks.first().title,
                    tracks = tracks.map { wrapTrack(sourceId, it) },
                    collection = collection
                )
            }.fold(
                onSuccess = { OnlineResult.Success(it) },
                onFailure = {
                    val kind = classifyError(it)
                    OnlineResult.Error(
                        message = if (kind == OnlineErrorKind.UNAUTHORIZED) {
                            "Sign in to Spotify to open this link."
                        } else {
                            it.message ?: "Could not open this link."
                        },
                        kind = kind,
                        cause = it
                    )
                }
            )
        }

    private fun classifyError(t: Throwable?): OnlineErrorKind {
        if (t == null) return OnlineErrorKind.UNAVAILABLE
        val auth = generateSequence(t) { it.cause }.any {
            it is ClientException.LoginRequired || it is ClientException.Unauthorized
        }
        return if (auth) OnlineErrorKind.UNAUTHORIZED else OnlineErrorKind.UNAVAILABLE
    }

    /** Follows short-link redirects (spotify.link) to the final URL. */
    private fun resolveRedirects(url: String): String {
        if (!url.contains("spotify.link", ignoreCase = true)) return url
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()
            httpClient.newCall(request).execute().use { response -> response.request.url.toString() }
        }.getOrDefault(url)
    }

    private fun activeExtensions(sourceId: String? = null): List<GungunMusicExtension> {
        if (!sourceId.isNullOrBlank()) {
            loaded[sourceId]?.let { return listOf(it) }
        }
        val orderedIds = _extensions.value.map { it.id }
        return orderedIds.mapNotNull { loaded[it] }
    }

    private fun wrapTrack(extensionId: String, track: Track): Track {
        val originalId = (track.externalId ?: track.id).ifBlank { return track }
        return track.copy(
            id = "${idPrefix(extensionId)}$originalId",
            extensionId = extensionId,
            externalId = originalId,
            sourceType = SourceType.EXTENSION,
            mediaUri = "gungun-extension://$extensionId/$originalId",
            isAvailable = true,
            isStreamable = true
        )
    }

    private fun idPrefix(extensionId: String) = "ext_${extensionId}_"

    private fun ensureLoaded(entity: ExtensionEntity, fresh: Boolean = false) {
        if (!fresh && loaded.containsKey(entity.id)) return
        val file = File(extDir, entity.fileName)
        if (!file.isFile) error("Extension file is missing: ${entity.fileName}")
        // Android 14+ forbids loading writable dex files via DexClassLoader.
        if (file.canWrite()) file.setReadOnly()
        val nativeLibPath = runCatching { extractNativeLibs(file, entity.id) }.getOrNull()
        val optDir = File(optRoot, "${entity.id}_${System.currentTimeMillis()}").apply { mkdirs() }
        val classLoader = DexClassLoader(file.absolutePath, optDir.absolutePath, nativeLibPath, context.classLoader)
        val clazz = classLoader.loadClass(entity.entryClass)
        when {
            GungunMusicExtension::class.java.isAssignableFrom(clazz) -> {
                val instance = clazz.getDeclaredConstructor().newInstance() as GungunMusicExtension
                instance.onAttach(context.applicationContext)
                loaded[entity.id] = instance
            }
            DownloadClient::class.java.isAssignableFrom(clazz) && !HomeFeedClient::class.java.isAssignableFrom(clazz) -> {
                val dc = clazz.getDeclaredConstructor().newInstance() as DownloadClient
                val secureStore = SecureCredentialStore.forExtension(context.applicationContext, entity.id)
                runCatching { dc.setSettings(EchoExtensionAdapter.SecureEchoSettings(secureStore)) }
                val ready = CompletableDeferred<Boolean>()
                downloadInitReady = ready
                downloadClient = dc
                downloadExtId = entity.id
                _downloadReady.value = true
                scope.launch {
                    runCatching { dc.onInitialize() }
                        .onFailure { android.util.Log.e("ExtensionManager", "Download source init failed", it) }
                    runCatching { dc.onExtensionSelected() }
                    ready.complete(true)
                }
                android.util.Log.i("ExtensionManager", "Loaded download source: ${entity.id}")
            }
            ExtensionClient::class.java.isAssignableFrom(clazz) -> {
                val echoClient = clazz.getDeclaredConstructor().newInstance() as ExtensionClient
                val instance = EchoExtensionAdapter(
                    id = entity.id,
                    displayName = entity.name,
                    client = echoClient
                )
                instance.onAttach(context.applicationContext)
                loaded[entity.id] = instance
            }
            else -> {
                error("Entry class ${entity.entryClass} does not implement GungunMusicExtension or Echo ExtensionClient.")
            }
        }
    }

    private fun unload(id: String) {
        loaded.remove(id)?.let { runCatching { it.onDetach() } }
        if (downloadExtId == id) {
            downloadClient = null
            downloadExtId = null
            downloadInitReady = CompletableDeferred()
            _downloadReady.value = false
        }
    }

    private suspend fun publish() {
        val entities = runCatching { dao.getAll() }.getOrDefault(emptyList())
        _extensions.value = entities
            .filter { loaded.containsKey(it.id) }
            .map { entity ->
                val ext = loaded[entity.id]
                val user = (ext as? EchoExtensionAdapter)?.let {
                    if (it.supportsWebViewLogin) runCatching { it.getCurrentUser() }.getOrNull() else null
                }
                entity.toInstalled(
                    supportsSignIn = (ext as? EchoExtensionAdapter)?.supportsWebViewLogin == true,
                    supportsLibrary = (ext as? EchoExtensionAdapter)?.supportsLibraryFeed == true,
                    signedInUserName = user?.name?.takeIf { it.isNotBlank() }
                )
            }
    }

    private data class Manifest(
        val id: String,
        val name: String,
        val version: String,
        val entryClass: String,
        val description: String?,
        val formatLabel: String
    )

    private fun parseManifest(file: File): Manifest {
        // 1. Check Stealth-native manifest first.
        val gungunText = ZipFile(file).use { zip ->
            zip.getEntry(MANIFEST_NAME)?.let { entry ->
                if (entry.size > MAX_MANIFEST_BYTES) {
                    error("Extension manifest exceeds the maximum allowed size.")
                }
                zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        }
        if (gungunText != null) {
            val json = runCatching { JSONObject(gungunText) }
                .getOrElse { error("Invalid $MANIFEST_NAME: ${it.message}") }
            val id = json.optString("id").trim()
            val name = json.optString("name").trim()
            val version = json.optString("version").trim().ifBlank { "1.0.0" }
            val entryClass = json.optString("entryClass").trim()
            val description = json.optString("description").trim().takeIf { it.isNotEmpty() }
            if (!id.matches(Regex("^[a-z0-9][a-z0-9._-]{1,40}$"))) {
                error("Manifest id must be 2-41 chars of a-z, 0-9, dot, dash or underscore.")
            }
            if (name.isBlank()) error("Manifest name is required.")
            if (entryClass.isBlank()) error("Manifest entryClass is required.")
            return Manifest(
                id = id,
                name = name,
                version = version,
                entryClass = entryClass,
                description = description,
                formatLabel = "Stealth package"
            )
        }

        // 2. Fallback to Echo .eapk/.apk AndroidManifest.xml metadata.
        val echoMeta = EchoManifestParser.parse(file)
            ?: error("Not a supported extension: missing $MANIFEST_NAME and Echo AndroidManifest metadata.")
        return Manifest(
            id = echoMeta.id,
            name = echoMeta.name,
            version = echoMeta.version,
            entryClass = echoMeta.entryClass,
            description = echoMeta.description,
            formatLabel = "Echo-compatible package"
        )
    }

    private fun ExtensionEntity.toInstalled(
        supportsSignIn: Boolean = false,
        supportsLibrary: Boolean = false,
        signedInUserName: String? = null
    ) = InstalledExtension(
        id = id,
        name = name,
        version = version,
        description = description,
        entryClass = entryClass,
        fileName = fileName,
        installedAtMs = installedAtMs,
        supportsSignIn = supportsSignIn,
        supportsLibrary = supportsLibrary,
        signedInUserName = signedInUserName
    )

    companion object {
        const val MANIFEST_NAME = "gungun-extension.json"
        const val DISPLAY_NAME = "Stealth"
        const val DEFAULT_SOURCE_ID = "saavn_music"
        const val YOUTUBE_SOURCE_ID = "youtube_music"
        const val SPOTIFY_SOURCE_ID = "spotify"
        const val SOURCE_RELEASE_BASE =
            "https://github.com/JAHYNGROUPOFTRADERS/Gungun-Sources/releases/latest/download"
        const val SPOTIFY_SOURCE_URL = "$SOURCE_RELEASE_BASE/spotify-source.eapk"
        private const val MAX_PACKAGE_BYTES = 50L * 1024L * 1024L
        private const val MAX_ARCHIVE_ENTRIES = 5_000
        private const val MAX_UNCOMPRESSED_BYTES = 200L * 1024L * 1024L
        private const val MAX_NATIVE_LIB_BYTES = 50L * 1024L * 1024L
        private const val MAX_MANIFEST_BYTES = 1L * 1024L * 1024L
    }
}
