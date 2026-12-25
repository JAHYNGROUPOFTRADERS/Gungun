package com.gungun.music.domain.model

import com.gungun.music.ui.theme.GungunAccentPreset
import com.gungun.music.ui.theme.GungunGlassStyle
import com.gungun.music.ui.theme.GungunThemeMode

enum class SourceType {
    LOCAL,
    EXTENSION
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class ShuffleMode {
    PURE,
    SMART,
    DISCOVERY
}

data class Track(
    val id: String,
    val sourceType: SourceType = SourceType.LOCAL,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUri: String? = null,
    val durationMs: Long = 0L,
    val mediaUri: String,
    val folderName: String = "Music",
    val genre: String = "Unknown",
    val mimeType: String = "audio/mpeg",
    val dateAddedSec: Long = 0L,
    val sizeBytes: Long = 0L,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastPlayedAtMs: Long? = null,
    val isAvailable: Boolean = true,
    val isStreamable: Boolean = true,
    val isGated: Boolean = false,
    val mood: String? = null,
    val canonicalUrl: String? = null,
    val externalId: String? = null,
    val extensionId: String? = null
) {
    val isOnline: Boolean
        get() = sourceType == SourceType.EXTENSION
}

sealed class OnlineResult<out T> {
    data class Success<T>(val data: T) : OnlineResult<T>()
    data class Error(
        val message: String,
        val kind: OnlineErrorKind = OnlineErrorKind.UNKNOWN,
        val cause: Throwable? = null
    ) : OnlineResult<Nothing>()
}

enum class OnlineErrorKind {
    OFFLINE,
    TIMEOUT,
    RATE_LIMITED,
    UNAUTHORIZED,
    NOT_FOUND,
    GATED_OR_PREMIUM,
    UNAVAILABLE,
    UNKNOWN
}

data class AlbumInfo(
    val name: String,
    val artist: String,
    val artworkUri: String?,
    val trackCount: Int,
    val totalDurationMs: Long
)

data class ArtistInfo(
    val name: String,
    val trackCount: Int,
    val albumCount: Int,
    val artworkUri: String?
)

data class FolderInfo(
    val name: String,
    val trackCount: Int,
    val totalSizeBytes: Long
)

data class PlaylistInfo(
    val id: Long,
    val name: String,
    val description: String = "",
    val trackCount: Int = 0,
    val totalDurationMs: Long = 0L,
    val artworkUri: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class PlaybackState(
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val shuffleEnabled: Boolean = false,
    val shuffleMode: ShuffleMode = ShuffleMode.SMART,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingMs: Long? = null,
    val errorMessage: String? = null
)

data class AppSettings(
    val themeMode: GungunThemeMode = GungunThemeMode.DARK,
    val accentPreset: GungunAccentPreset = GungunAccentPreset.CHAMPAGNE,
    val glassIntensity: Float = 0.7f,
    val glassStyle: GungunGlassStyle = GungunGlassStyle.FROSTED,
    val reducedMotion: Boolean = false,
    val glassTexture: Boolean = true,
    val sliderSections: Boolean = true,
    val keepScreenOn: Boolean = true,
    val dynamicAlbumTint: Boolean = true,
    val shuffleMode: ShuffleMode = ShuffleMode.SMART,
    val avoidRecentHours: Int = 24,
    val artistSpacingEnabled: Boolean = true,
    val favoriteBoostEnabled: Boolean = true,
    val skipPenaltyEnabled: Boolean = true,
    val gaplessPlayback: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val recentSearches: List<String> = emptyList(),
    val userName: String = "",
    val userAge: String = "",
    val userBio: String = "",
    val onboardingCompleted: Boolean = false,
    val activeSourceId: String = "saavn_music"
)

data class ResolvedStream(
    val url: String,
    val headers: Map<String, String> = emptyMap()
)

data class SourceCollection(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val artworkUri: String? = null,
    val isPlaylist: Boolean = true,
    val extensionId: String
)

data class SourceShelf(
    val id: String,
    val title: String,
    val tracks: List<Track> = emptyList(),
    val collections: List<SourceCollection> = emptyList()
)

interface StreamingResolver {
    suspend fun resolveStreamUrl(track: Track): OnlineResult<String>
    suspend fun resolveStream(track: Track): OnlineResult<ResolvedStream> =
        when (val res = resolveStreamUrl(track)) {
            is OnlineResult.Success -> OnlineResult.Success(ResolvedStream(res.data))
            is OnlineResult.Error -> res
        }
}
