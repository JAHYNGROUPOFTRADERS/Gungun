package com.gungun.music.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.gungun.music.data.repository.LibraryRepository
import com.gungun.music.domain.model.OnlineResult
import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.domain.model.RepeatMode
import com.gungun.music.domain.model.ShuffleMode
import com.gungun.music.domain.model.StreamingResolver
import com.gungun.music.domain.model.Track
import com.gungun.music.domain.shuffle.ShuffleConfig
import com.gungun.music.domain.shuffle.ShuffleTrack
import com.gungun.music.domain.shuffle.SmartShuffleEngine
import com.gungun.music.player.StereoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GungunPlayerManager(
    private val context: Context,
    private val repository: LibraryRepository,
    private val streamingResolver: StreamingResolver? = null,
    private val shuffleEngine: SmartShuffleEngine = SmartShuffleEngine()
) : StereoPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var resolveJob: Job? = null
    private var prefetchJob: Job? = null
    private var playTapStartMs: Long = 0L
    private var awaitingFirstReady: Boolean = false

    private var originalQueue: List<Track> = emptyList()
    private val trackById = HashMap<String, Track>()
    private var lastRecordedPlayTrackId: String? = null
    private var lastRetriedOnlineTrackId: String? = null

    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startProgressLoop()
                val cur = _state.value.currentTrack
                if (cur != null && cur.id != lastRecordedPlayTrackId && !cur.isOnline) {
                    lastRecordedPlayTrackId = cur.id
                    scope.launch { repository.recordPlay(cur.id) }
                }
            } else {
                stopProgressLoop()
                syncSnapshot()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY && awaitingFirstReady) {
                awaitingFirstReady = false
                val elapsed = SystemClock.elapsedRealtime() - playTapStartMs
                val title = _state.value.currentTrack?.title ?: "?"
                Log.d("GungunPerf", "tap -> STATE_READY took $elapsed ms for \"$title\"")
            }
            _state.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    errorMessage = if (playbackState == Player.STATE_READY) null else it.errorMessage
                )
            }
            if (playbackState == Player.STATE_ENDED) {
                val nextIdx = _state.value.currentIndex + 1
                if (nextIdx in _state.value.queue.indices) {
                    playQueueIndex(nextIdx)
                }
            }
            syncSnapshot()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) {
                val prev = _state.value.currentTrack
                if (prev != null && !prev.isOnline && _state.value.positionMs < 15_000L && _state.value.durationMs > 30_000L) {
                    scope.launch { repository.recordSkip(prev.id) }
                }
            }
            syncSnapshot()
        }

        override fun onPlayerError(error: PlaybackException) {
            val cur = _state.value.currentTrack
            val cause = error.cause
            val httpCode = (cause as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)?.responseCode
            Log.e(
                "GungunPlayer",
                "Playback error code=${error.errorCodeName} http=$httpCode track=\"${cur?.title}\" ext=${cur?.extensionId} msg=${error.message}",
                error
            )
            // On online stream error (e.g., expired YouTube URL / 403), clear cache and retry once with a fresh resolve
            if (cur?.isOnline == true && cur.id != lastRetriedOnlineTrackId && streamingResolver != null) {
                lastRetriedOnlineTrackId = cur.id
                (streamingResolver as? com.gungun.music.data.extension.ExtensionManager)?.invalidateStreamCache(cur)
                Log.w("GungunPlayer", "Retrying online track \"${cur.title}\" with fresh stream URL...")
                playQueueIndex(_state.value.currentIndex)
                return
            }
            val msg = if (cur?.isOnline == true) {
                if (httpCode != null) {
                    "Stream error (HTTP $httpCode). Please try again."
                } else {
                    "Online stream error (${error.errorCodeName}). Check your internet connection or try again."
                }
            } else {
                "Unable to play this track. File may be moved or unsupported."
            }
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = msg
                )
            }
        }
    }

    override fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, GungunPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val mc = future.get()
                    controller = mc
                    mc.addListener(playerListener)
                    syncSnapshot()
                    if (mc.isPlaying) startProgressLoop()
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    override fun playTracks(
        tracks: List<Track>,
        startIndex: Int,
        shuffle: Boolean,
        shuffleMode: ShuffleMode,
        favoriteIds: Set<String>,
        shuffleConfig: ShuffleConfig
    ) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        originalQueue = tracks
        tracks.forEach { trackById[it.id] = it }

        val targetQueue = if (shuffle) {
            val currentId = tracks[safeIndex].id
            val shuffledIds = shuffleEngine.generateQueue(
                tracks = tracks.map { it.toShuffleTrack(it.id in favoriteIds) },
                mode = shuffleMode,
                currentTrackId = currentId,
                config = shuffleConfig
            ).map { it.id }
            val map = tracks.associateBy { it.id }
            shuffledIds.mapNotNull { map[it] }
        } else {
            tracks
        }

        val queueStartIndex = if (shuffle) 0 else safeIndex
        _state.update {
            it.copy(
                queue = targetQueue,
                currentIndex = queueStartIndex,
                currentTrack = targetQueue.getOrNull(queueStartIndex),
                shuffleEnabled = shuffle,
                shuffleMode = shuffleMode,
                positionMs = 0L,
                durationMs = targetQueue.getOrNull(queueStartIndex)?.durationMs ?: 0L,
                errorMessage = null
            )
        }

        // Persist only LOCAL track IDs so expiring online stream URLs are never stored as permanent paths
        val localIds = targetQueue.filter { !it.isOnline }.map { it.id }
        scope.launch { repository.saveQueue(localIds) }

        val hasOnline = targetQueue.any { it.isOnline }
        if (!hasOnline) {
            val mc = controller
            if (mc != null) {
                mc.setMediaItems(targetQueue.map { toMediaItem(it, it.mediaUri) }, queueStartIndex, 0L)
                mc.prepare()
                mc.play()
            }
        } else {
            playQueueIndex(queueStartIndex)
        }
    }

    private fun playQueueIndex(index: Int) {
        val queue = _state.value.queue
        val track = queue.getOrNull(index) ?: return
        resolveJob?.cancel()

        _state.update {
            it.copy(
                currentIndex = index,
                currentTrack = track,
                positionMs = 0L,
                durationMs = track.durationMs,
                isBuffering = track.isOnline,
                errorMessage = null
            )
        }

        if (track.isOnline) {
            val resolver = streamingResolver
            if (resolver == null) {
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = "Online streaming resolver is not available."
                    )
                }
                return
            }
            resolveJob = scope.launch {
                playTapStartMs = SystemClock.elapsedRealtime()
                awaitingFirstReady = true
                when (val result = resolver.resolveStream(track)) {
                    is OnlineResult.Success -> {
                        val resolveMs = SystemClock.elapsedRealtime() - playTapStartMs
                        Log.d(
                            "GungunPerf",
                            "resolveStream took $resolveMs ms (headers=${result.data.headers.size}) for \"${track.title}\""
                        )
                        GungunPlaybackService.putStreamHeaders(result.data.url, result.data.headers)
                        val mc = controller
                        if (mc != null) {
                            mc.setMediaItem(toMediaItem(track, result.data.url), 0L)
                            mc.prepare()
                            mc.play()
                        }
                        prefetchNextOnlineTrack(index + 1, resolver)
                    }
                    is OnlineResult.Error -> {
                        awaitingFirstReady = false
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = result.message
                            )
                        }
                    }
                }
            }
        } else {
            awaitingFirstReady = false
            val mc = controller
            if (mc != null) {
                mc.setMediaItem(toMediaItem(track, track.mediaUri), 0L)
                mc.prepare()
                mc.play()
            }
        }
    }

    private fun prefetchNextOnlineTrack(nextIndex: Int, resolver: StreamingResolver) {
        val nextTrack = _state.value.queue.getOrNull(nextIndex) ?: return
        if (!nextTrack.isOnline) return
        prefetchJob?.cancel()
        prefetchJob = scope.launch {
            runCatching {
                when (val res = resolver.resolveStream(nextTrack)) {
                    is OnlineResult.Success -> {
                        GungunPlaybackService.putStreamHeaders(res.data.url, res.data.headers)
                        Log.d("GungunPerf", "prefetched next track \"${nextTrack.title}\"")
                    }
                    is OnlineResult.Error -> Unit
                }
            }
        }
    }

    override fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) {
            mc.pause()
        } else {
            if (mc.playbackState == Player.STATE_ENDED || mc.mediaItemCount == 0) {
                val cur = _state.value.currentTrack
                if (cur != null) {
                    playQueueIndex(_state.value.currentIndex.coerceAtLeast(0))
                    return
                }
            }
            mc.play()
        }
    }

    override fun seekTo(positionMs: Long) {
        val mc = controller ?: return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        mc.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    override fun seekToNext() {
        val queue = _state.value.queue
        if (queue.isEmpty()) return
        val prev = _state.value.currentTrack
        if (prev != null && !prev.isOnline && _state.value.positionMs < 20_000L && _state.value.durationMs > 30_000L) {
            scope.launch { repository.recordSkip(prev.id) }
        }
        val nextIdx = if (_state.value.currentIndex + 1 < queue.size) {
            _state.value.currentIndex + 1
        } else {
            0
        }
        playQueueIndex(nextIdx)
    }

    override fun seekToPrevious() {
        val mc = controller
        if (mc != null && mc.currentPosition > 4_000L) {
            mc.seekTo(0L)
            _state.update { it.copy(positionMs = 0L) }
            return
        }
        val prevIdx = _state.value.currentIndex - 1
        if (prevIdx >= 0) {
            playQueueIndex(prevIdx)
        }
    }

    override fun skipToQueueIndex(index: Int) {
        if (index in _state.value.queue.indices) {
            playQueueIndex(index)
        }
    }

    override fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        controller?.repeatMode = when (next) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
        _state.update { it.copy(repeatMode = next) }
    }

    override fun applyShuffleMode(
        mode: ShuffleMode,
        favoriteIds: Set<String>,
        config: ShuffleConfig,
        enableShuffle: Boolean
    ) {
        val currentQueue = _state.value.queue
        if (currentQueue.isEmpty()) {
            _state.update { it.copy(shuffleMode = mode, shuffleEnabled = enableShuffle) }
            return
        }
        if (!enableShuffle) {
            val currentId = _state.value.currentTrack?.id
            val restored = if (originalQueue.isNotEmpty()) originalQueue else currentQueue
            val idx = restored.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
            _state.update { it.copy(queue = restored, currentIndex = idx, shuffleEnabled = false, shuffleMode = mode) }
            return
        }

        val currentId = _state.value.currentTrack?.id
        val shuffledIds = shuffleEngine.generateQueue(
            tracks = currentQueue.map { it.toShuffleTrack(it.id in favoriteIds) },
            mode = mode,
            currentTrackId = currentId,
            config = config
        ).map { it.id }
        val map = currentQueue.associateBy { it.id }
        val shuffled = shuffledIds.mapNotNull { map[it] }
        val newIdx = shuffled.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        _state.update {
            it.copy(
                queue = shuffled,
                currentIndex = newIdx,
                shuffleEnabled = true,
                shuffleMode = mode
            )
        }
        scope.launch { repository.saveQueue(shuffled.filter { !it.isOnline }.map { it.id }) }
    }

    override fun addToQueue(track: Track) {
        trackById[track.id] = track
        if (_state.value.queue.isEmpty()) {
            playTracks(listOf(track), 0, shuffleMode = _state.value.shuffleMode)
            return
        }
        val updated = _state.value.queue + track
        _state.update { it.copy(queue = updated) }
        val mc = controller
        if (mc != null && !track.isOnline && updated.none { it.isOnline }) {
            mc.addMediaItem(toMediaItem(track, track.mediaUri))
        }
        scope.launch { repository.saveQueue(updated.filter { !it.isOnline }.map { it.id }) }
    }

    override fun playNext(track: Track) {
        trackById[track.id] = track
        val currentIdx = _state.value.currentIndex
        if (_state.value.queue.isEmpty() || currentIdx < 0) {
            playTracks(listOf(track), 0, shuffleMode = _state.value.shuffleMode)
            return
        }
        val insertAt = (currentIdx + 1).coerceAtMost(_state.value.queue.size)
        val updated = _state.value.queue.toMutableList().apply { add(insertAt, track) }
        _state.update { it.copy(queue = updated) }
        val mc = controller
        if (mc != null && !track.isOnline && updated.none { it.isOnline } && insertAt <= mc.mediaItemCount) {
            mc.addMediaItem(insertAt, toMediaItem(track, track.mediaUri))
        }
        scope.launch { repository.saveQueue(updated.filter { !it.isOnline }.map { it.id }) }
    }

    override fun removeFromQueue(index: Int) {
        val current = _state.value.queue
        if (index !in current.indices) return
        val wasCurrent = index == _state.value.currentIndex
        val updated = current.toMutableList().apply { removeAt(index) }
        val newIdx = when {
            updated.isEmpty() -> -1
            index < _state.value.currentIndex -> _state.value.currentIndex - 1
            wasCurrent -> _state.value.currentIndex.coerceAtMost(updated.lastIndex)
            else -> _state.value.currentIndex
        }
        _state.update {
            it.copy(
                queue = updated,
                currentIndex = newIdx,
                currentTrack = updated.getOrNull(newIdx)
            )
        }
        val mc = controller
        if (mc != null && index < mc.mediaItemCount && updated.none { it.isOnline }) {
            mc.removeMediaItem(index)
        } else if (wasCurrent && newIdx in updated.indices) {
            playQueueIndex(newIdx)
        } else if (updated.isEmpty()) {
            mc?.clearMediaItems()
        }
        scope.launch { repository.saveQueue(updated.filter { !it.isOnline }.map { it.id }) }
    }

    override fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val current = _state.value.queue
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val updated = current.toMutableList()
        val item = updated.removeAt(fromIndex)
        updated.add(toIndex, item)
        val curId = _state.value.currentTrack?.id
        val newIdx = updated.indexOfFirst { it.id == curId }
        _state.update { it.copy(queue = updated, currentIndex = newIdx) }
        val mc = controller
        if (mc != null && fromIndex < mc.mediaItemCount && toIndex < mc.mediaItemCount && updated.none { it.isOnline }) {
            mc.moveMediaItem(fromIndex, toIndex)
        }
        scope.launch { repository.saveQueue(updated.filter { !it.isOnline }.map { it.id }) }
    }

    override fun clearQueue() {
        resolveJob?.cancel()
        controller?.clearMediaItems()
        _state.update {
            PlaybackState(
                shuffleMode = it.shuffleMode,
                repeatMode = it.repeatMode,
                playbackSpeed = it.playbackSpeed
            )
        }
        scope.launch { repository.saveQueue(emptyList()) }
    }

    override fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        controller?.setPlaybackSpeed(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    override fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingMs = null) }
            return
        }
        var remaining = minutes * 60_000L
        _state.update { it.copy(sleepTimerRemainingMs = remaining) }
        sleepTimerJob = scope.launch {
            while (remaining > 0L && isActive) {
                delay(1_000L)
                remaining -= 1_000L
                _state.update { it.copy(sleepTimerRemainingMs = remaining.coerceAtLeast(0L)) }
            }
            if (isActive) {
                controller?.pause()
                _state.update { it.copy(sleepTimerRemainingMs = null) }
            }
        }
    }

    override fun dismissError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun startProgressLoop() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                syncSnapshot()
                delay(500L)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun syncSnapshot() {
        val mc = controller ?: return
        val cur = _state.value.currentTrack
        val duration = mc.duration.takeIf { it > 0L } ?: cur?.durationMs ?: 0L
        _state.update {
            it.copy(
                isPlaying = mc.isPlaying,
                positionMs = mc.currentPosition.coerceAtLeast(0L),
                durationMs = duration
            )
        }
    }

    private fun toMediaItem(track: Track, playableUri: String): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setArtworkUri(track.artworkUri?.let(Uri::parse))
            .build()
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(Uri.parse(playableUri))
            .setMediaMetadata(metadata)
            .build()
    }

    private fun Track.toShuffleTrack(isFavorite: Boolean) = ShuffleTrack(
        id = id,
        artist = artist,
        album = album,
        playCount = playCount,
        skipCount = skipCount,
        isFavorite = isFavorite,
        lastPlayedAtMs = lastPlayedAtMs
    )

    override fun release() {
        resolveJob?.cancel()
        stopProgressLoop()
        sleepTimerJob?.cancel()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }
}
