package com.gungun.music.player

import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.domain.model.ShuffleMode
import com.gungun.music.domain.model.Track
import com.gungun.music.domain.shuffle.ShuffleConfig
import kotlinx.coroutines.flow.StateFlow

/**
 * Platform-independent playback contract for Stereo.
 *
 * Phase 1 of the approved cross-platform plan (Kotlin Multiplatform +
 * Compose Multiplatform): the Android implementation is
 * GungunPlayerManager backed by Media3 ExoPlayer; the desktop
 * (Linux/Windows) implementation will be backed by libVLC/vlcj behind
 * this same interface. UI and ViewModel code should depend on this
 * interface, not on a platform player directly.
 */
interface StereoPlayer {
    val state: StateFlow<PlaybackState>

    /** Connect to the platform playback service/engine. Safe to call repeatedly. */
    fun connect()

    fun playTracks(
        tracks: List<Track>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        shuffleMode: ShuffleMode = ShuffleMode.SMART,
        favoriteIds: Set<String> = emptySet(),
        shuffleConfig: ShuffleConfig = ShuffleConfig()
    )

    fun togglePlayPause()
    fun seekTo(positionMs: Long)
    fun seekToNext()
    fun seekToPrevious()
    fun skipToQueueIndex(index: Int)
    fun cycleRepeatMode()

    fun applyShuffleMode(
        mode: ShuffleMode,
        favoriteIds: Set<String> = emptySet(),
        config: ShuffleConfig = ShuffleConfig(),
        enableShuffle: Boolean = true
    )

    fun addToQueue(track: Track)
    fun playNext(track: Track)
    fun removeFromQueue(index: Int)
    fun moveQueueItem(fromIndex: Int, toIndex: Int)
    fun clearQueue()
    fun setPlaybackSpeed(speed: Float)
    fun setSleepTimerMinutes(minutes: Int?)
    fun dismissError()

    /** Release platform resources. The player must not be used afterwards. */
    fun release()
}
