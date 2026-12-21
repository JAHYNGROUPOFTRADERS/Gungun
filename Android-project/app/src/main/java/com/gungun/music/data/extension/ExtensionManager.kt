package com.gungun.music.data.extension

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.gungun.music.data.local.db.ExtensionDao
import com.gungun.music.data.local.db.ExtensionEntity
import com.gungun.music.domain.model.OnlineErrorKind
import com.gungun.music.domain.model.OnlineResult
import com.gungun.music.domain.model.ResolvedStream
import com.gungun.music.domain.model.SourceCollection
import com.gungun.music.domain.model.SourceShelf
import com.gungun.music.domain.model.SourceType
import com.gungun.music.domain.model.StreamingResolver
import com.gungun.music.domain.model.Track
import com.gungun.music.extension.GungunMusicExtension
import com.gungun.music.security.NetworkSecurityPolicy
import dalvik.system.DexClassLoader
import dev.brahmkshatriya.echo.common.clients.DownloadClient
import dev.brahmkshatriya.echo.common.clients.ExtensionClient
import dev.brahmkshatriya.echo.common.clients.HomeFeedClient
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
import java.util.UUID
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
    val signedInUserName: String? = null
)

/**
 * Installs, loads and runs third-party Gungun online music extension packages.
 *
 * Package files are copied into app-private storage, their manifest is validated, and their
 * entry class is loaded at runtime with a DexClassLoader. Packages are untrusted code:
 * they run inside the Gungun process, so only install packages from sources you trust.
 */
class ExtensionManager(
    private val context: Context,
    private val dao: ExtensionDao
) : StreamingResolver {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val extDir = File(context.filesDir, "extensions").apply { mkdirs() }
    private val stagingDir = File(extDir, "staging").apply { mkdirs() }
    private val optRoot = File(context.codeCacheDir, "gungun_extensions").apply { mkdirs() }
    private val nativeLibRoot = File(context.filesDir, "ext_native_libs").apply { mkdirs() }

    private val stagedPackages = ConcurrentHashMap<String, Pair<File, ExtensionPreview>>()

    private val loaded = ConcurrentHashMap<String, GungunMusicExtension>()
    @Volatile
    private var downloadClient: DownloadClient? = null
    @Volatile
    private var downloadInitReady = CompletableDeferred<Boolean>()
    private val _downloadReady = MutableStateFlow(false)
    val downloadReady: StateFlow<Boolean> = _downloadReady.asStateFlow()

    private val httpClient = NetworkSecurityPolicy.createSecureOkHttpClient()

    private val _extensions = MutableStateFlow<List<InstalledExtension>>(emptyList())
    val extensions: StateFlow<List<InstalledExtension>> = _extensions.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    init {
        scope.launch { restoreInstalled() }
    }

    private suspend fun restoreInstalled() {
        try {
            cleanupStagedFiles()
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

    /** Removes any leftover unconfirmed extension files from the staging directory. */
    private fun cleanupStagedFiles() {
        stagedPackages.clear()
        runCatching {
            stagingDir.listFiles()?.forEach { file ->
                if (file.isFile) {
                    file.setWritable(true)
                    file.delete()
                }
            }
        }
    }

    /**
     * Copies a user-picked extension file to a staging area, validates archive structure,
     * path safety, size/decompression limits, and manifest metadata, and computes a SHA-256
     * integrity digest — WITHOUT loading or executing any extension code.
     *
     * Call [confirmInstall] only after explicit user consent.
     */
    suspend fun stageAndInspect(
        uri: Uri,
        sourceLabel: String = "Local file"
    ): Result<ExtensionPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val stagingId = UUID.randomUUID().toString()
            val stagedFile = File(stagingDir, "staged_$stagingId.pkg")
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: error("Cannot open the selected file.")
                input.use { source ->
                    stagedFile.outputStream().use { target ->
                        val buffer = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val read = source.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > ExtensionValidator.MAX_ARCHIVE_BYTES) {
                                error("Extension archive exceeds the ${ExtensionValidator.MAX_ARCHIVE_BYTES / (1024 * 1024)} MB size limit.")
                            }
                            target.write(buffer, 0, read)
                        }
                    }
                }
                val preview = ExtensionValidator.validate(
                    file = stagedFile,
                    stagingId = stagingId,
                    sourceLabel = sourceLabel
                )
                stagedPackages[stagingId] = stagedFile to preview
                preview
            } catch (t: Throwable) {
                if (stagedFile.exists()) {
                    stagedFile.setWritable(true)
                    stagedFile.delete()
                }
                throw t
            }
        }
    }

    /**
     * Completes installation of a previously staged extension AFTER the user has explicitly
     * reviewed and approved the consent screen.
     */
    suspend fun confirmInstall(stagingId: String): Result<InstalledExtension> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (stagedFile, preview) = stagedPackages.remove(stagingId)
                    ?: error("Pending extension package is no longer available.")
                try {
                    installValidatedFile(stagedFile, preview)
                } finally {
                    if (stagedFile.exists()) {
                        stagedFile.setWritable(true)
                        stagedFile.delete()
                    }
                }
            }
        }

    /** Cancels and deletes a staged extension package that the user declined to install. */
    suspend fun cancelStagedInstall(stagingId: String) = withContext(Dispatchers.IO) {
        val removed = stagedPackages.remove(stagingId)
        removed?.first?.let { file ->
            runCatching {
                if (file.exists()) {
                    file.setWritable(true)
                    file.delete()
                }
            }
        }
    }

    /**
     * Validates and installs (or replaces) an extension from a user-picked file URI.
     * Prefer the two-step [stageAndInspect] + [confirmInstall] flow in UI code so the user
     * always sees an explicit consent screen before any extension code executes.
     */
    suspend fun install(uri: Uri): Result<InstalledExtension> = withContext(Dispatchers.IO) {
        val preview = stageAndInspect(uri).getOrElse { return@withContext Result.failure(it) }
        confirmInstall(preview.stagingId)
    }

    private suspend fun installValidatedFile(
        sourceFile: File,
        preview: ExtensionPreview
    ): InstalledExtension {
        val id = preview.id
        if (loaded.containsKey(id)) unload(id)
        runCatching { dao.delete(id) }

        val fileName = "$id.pkg"
        val target = File(extDir, fileName)
        if (target.exists()) target.setWritable(true)
        sourceFile.copyTo(target, overwrite = true)
        target.setReadOnly()
        val entity = ExtensionEntity(
            id = id,
            name = preview.name,
            version = preview.version,
            entryClass = preview.entryClass,
            fileName = fileName,
            description = preview.description,
            enabled = true,
            installedAtMs = System.currentTimeMillis()
        )
        return try {
            ensureLoaded(entity, fresh = true)
            dao.upsert(entity)
            publish()
            entity.toInstalled()
        } catch (t: Throwable) {
            unload(id)
            if (target.exists()) {
                target.setWritable(true)
                target.delete()
            }
            runCatching { dao.delete(id) }
            publish()
            throw t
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
                    kind = OnlineErrorKind.UNAVAILABLE,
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
                    kind = OnlineErrorKind.UNAVAILABLE,
                    cause = lastError
                )
            } else {
                OnlineResult.Success(tracks.distinctBy { it.id }.take(limit))
            }
        }

    fun getWebViewLoginRequest(sourceId: String): WebViewRequest<List<User>>? {
        return (loaded[sourceId] as? EchoExtensionAdapter)?.getWebViewLoginRequest()
    }

    suspend fun completeLogin(sourceId: String, user: User) {
        withContext(Dispatchers.IO) {
            (loaded[sourceId] as? EchoExtensionAdapter)?.setLoginUser(user)
            publish()
        }
    }

    suspend fun signOut(sourceId: String) {
        withContext(Dispatchers.IO) {
            (loaded[sourceId] as? EchoExtensionAdapter)?.setLoginUser(null)
            publish()
        }
    }

    /**
     * Downloads an online track to `Music/Gungun/` using EchoDown when available,
     * falling back to a direct HTTP stream download so downloads always work.
     */
    suspend fun downloadTrack(track: Track): OnlineResult<String> = withContext(Dispatchers.IO) {
        val safeBase = "${track.artist} - ${track.title}"
            .replace(Regex("[^A-Za-z0-9._()\\- ]"), "_")
            .trim()
            .take(80)
            .ifBlank { "gungun_track" }

        // 1. Try EchoDown (DownloadClient) first when loaded and initialized.
        val extId = track.extensionId
        val adapter = if (extId != null) loaded[extId] as? EchoExtensionAdapter else null
        val dc = downloadClient
        if (dc != null && adapter != null) {
            runCatching { downloadInitReady.await() }
            val originalId = track.externalId ?: track.id.removePrefix(idPrefix(extId ?: ""))
            val originalTrack = track.copy(id = originalId, extensionId = null)
            val echoResult = runCatching {
                val (echoTrack, server) = adapter.resolveEchoTrackAndServer(originalTrack)
                    ?: error("No downloadable server media.")
                val progress = MutableStateFlow(Progress())
                val ctx = DownloadContext(
                    extensionId = extId!!,
                    track = echoTrack,
                    context = null
                )
                runCatching { dc.selectServer(ctx) }
                val sources = dc.selectSources(ctx, server)
                if (sources.isEmpty()) error("EchoDown returned no sources.")
                val files = sources.map { source -> dc.download(progress, ctx, source) }
                val merged = if (files.size > 1) dc.merge(progress, ctx, files) else files.first()
                val tagged = runCatching { dc.tag(progress, ctx, merged) }.getOrDefault(merged)
                val ext = tagged.extension.ifBlank { "m4a" }
                saveFileToMusicDir(tagged, "$safeBase.$ext", guessAudioMime(ext))
                tagged.name
            }
            if (echoResult.isSuccess) {
                return@withContext OnlineResult.Success("Downloaded \"${track.title}\" to Music/Gungun.")
            } else {
                android.util.Log.w("ExtensionManager", "EchoDown failed; falling back to direct HTTP", echoResult.exceptionOrNull())
            }
        }

        // 2. Direct HTTP download fallback via resolved stream URL + headers.
        when (val urlRes = resolveStream(track)) {
            is OnlineResult.Error -> urlRes
            is OnlineResult.Success -> {
                val stream = urlRes.data
                val url = stream.url
                runCatching {
                    val reqBuilder = Request.Builder().url(url)
                    stream.headers.forEach { (k, v) -> reqBuilder.header(k, v) }
                    val req = reqBuilder.build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("Download HTTP ${resp.code}")
                        val contentType = resp.header("Content-Type").orEmpty().lowercase()
                        val ext = when {
                            contentType.contains("mpeg") || url.contains(".mp3") -> "mp3"
                            contentType.contains("ogg") || url.contains(".ogg") -> "ogg"
                            contentType.contains("webm") || url.contains(".webm") -> "webm"
                            contentType.contains("flac") || url.contains(".flac") -> "flac"
                            else -> "m4a"
                        }
                        val temp = File(extDir, "dl_${System.currentTimeMillis()}.$ext")
                        try {
                            resp.body.byteStream().use { input ->
                                temp.outputStream().use { out -> input.copyTo(out) }
                            }
                            if (temp.length() == 0L) error("Downloaded file was empty.")
                            saveFileToMusicDir(temp, "$safeBase.$ext", guessAudioMime(ext))
                        } finally {
                            temp.delete()
                        }
                    }
                    "Downloaded \"${track.title}\" to Music/Gungun."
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
        }
    }

    private fun guessAudioMime(ext: String): String = when (ext.lowercase()) {
        "mp3" -> "audio/mpeg"
        "ogg", "opus" -> "audio/ogg"
        "flac" -> "audio/flac"
        "webm" -> "audio/webm"
        else -> "audio/mp4"
    }

    private fun saveFileToMusicDir(source: File, fileName: String, mimeType: String) {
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
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Gungun")
            dir.mkdirs()
            source.copyTo(File(dir, fileName), overwrite = true)
        }
    }

    private fun extractNativeLibs(file: File, extId: String): String? {
        val abis = Build.SUPPORTED_ABIS.orEmpty()
        if (abis.isEmpty()) return null
        val outDir = File(nativeLibRoot, extId)
        val outCanonical = outDir.canonicalPath
        var extracted = false
        ZipFile(file).use { zip ->
            for (abi in abis) {
                val prefix = "lib/$abi/"
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (!entry.isDirectory &&
                        ExtensionValidator.isSafeEntryName(entry.name) &&
                        entry.name.startsWith(prefix) &&
                        entry.name.endsWith(".so") &&
                        entry.size <= ExtensionValidator.MAX_SINGLE_ENTRY_BYTES
                    ) {
                        outDir.mkdirs()
                        val libName = entry.name.substringAfterLast('/')
                        val target = File(outDir, libName)
                        if (!target.canonicalPath.startsWith(outCanonical + File.separator)) {
                            continue
                        }
                        if (!target.exists() || target.length() != entry.size) {
                            zip.getInputStream(entry).use { input ->
                                target.outputStream().use { output -> input.copyTo(output) }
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
                when (val check = NetworkSecurityPolicy.validateStreamUrl(url)) {
                    is NetworkSecurityPolicy.UrlValidationResult.Allowed -> {
                        OnlineResult.Success(resolved.copy(url = check.normalizedUrl))
                    }
                    is NetworkSecurityPolicy.UrlValidationResult.Rejected -> {
                        OnlineResult.Error(
                            message = check.reason,
                            kind = OnlineErrorKind.UNAVAILABLE
                        )
                    }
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
                        kind = OnlineErrorKind.UNAVAILABLE,
                        cause = it
                    )
                }
            )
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
                runCatching {
                    dc.setSettings(EchoExtensionAdapter.SharedPreferencesEchoSettings.forExtension(context, entity.id))
                }
                val ready = CompletableDeferred<Boolean>()
                downloadInitReady = ready
                downloadClient = dc
                scope.launch {
                    runCatching { dc.onInitialize() }
                    runCatching { dc.onExtensionSelected() }
                    ready.complete(true)
                    _downloadReady.value = true
                }
                android.util.Log.i("ExtensionManager", "Loaded download helper: ${entity.id}")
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
                    signedInUserName = user?.name?.takeIf { it.isNotBlank() }
                )
            }
    }

    private fun ExtensionEntity.toInstalled(
        supportsSignIn: Boolean = false,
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
        signedInUserName = signedInUserName
    )

    companion object {
        const val MANIFEST_NAME = ExtensionValidator.MANIFEST_NAME
        const val DEFAULT_SOURCE_ID = ""
        @Deprecated("Bundled scraping extensions have been removed.")
        const val YOUTUBE_SOURCE_ID = "youtube_music"
    }
}
