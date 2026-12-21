package com.gungun.music.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.gungun.music.domain.model.SourceType
import com.gungun.music.domain.model.Track

@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["title"]),
        Index(value = ["artist"]),
        Index(value = ["album"]),
        Index(value = ["dateAddedSec"])
    ]
)
data class TrackEntity(
    @PrimaryKey val id: String,
    val sourceType: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUri: String?,
    val durationMs: Long,
    val mediaUri: String,
    val folderName: String,
    val genre: String,
    val mimeType: String,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastPlayedAtMs: Long? = null,
    val isAvailable: Boolean = true
) {
    fun toDomain(): Track = Track(
        id = id,
        sourceType = runCatching { SourceType.valueOf(sourceType) }.getOrDefault(SourceType.LOCAL),
        title = title,
        artist = artist,
        album = album,
        artworkUri = artworkUri,
        durationMs = durationMs,
        mediaUri = mediaUri,
        folderName = folderName,
        genre = genre,
        mimeType = mimeType,
        dateAddedSec = dateAddedSec,
        sizeBytes = sizeBytes,
        playCount = playCount,
        skipCount = skipCount,
        lastPlayedAtMs = lastPlayedAtMs,
        isAvailable = isAvailable
    )

    companion object {
        fun fromDomain(track: Track): TrackEntity = TrackEntity(
            id = track.id,
            sourceType = track.sourceType.name,
            title = track.title,
            artist = track.artist,
            album = track.album,
            artworkUri = track.artworkUri,
            durationMs = track.durationMs,
            mediaUri = track.mediaUri,
            folderName = track.folderName,
            genre = track.genre,
            mimeType = track.mimeType,
            dateAddedSec = track.dateAddedSec,
            sizeBytes = track.sizeBytes,
            playCount = track.playCount,
            skipCount = track.skipCount,
            lastPlayedAtMs = track.lastPlayedAtMs,
            isAvailable = track.isAvailable
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["playlistId", "position"]),
        Index(value = ["trackId"])
    ]
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: String,
    val position: Int,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "favorites",
    foreignKeys = [
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class FavoriteEntity(
    @PrimaryKey val trackId: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "listening_history",
    indices = [Index(value = ["playedAtMs"]), Index(value = ["trackId"])]
)
data class ListeningHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: String,
    val playedAtMs: Long,
    val completed: Boolean = true
)

@Entity(
    tableName = "queue_entries",
    indices = [Index(value = ["position"])]
)
data class QueueEntryEntity(
    @PrimaryKey val position: Int,
    val trackId: String
)

@Entity(tableName = "extensions")
data class ExtensionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: String,
    val entryClass: String,
    val fileName: String,
    val description: String? = null,
    val enabled: Boolean = true,
    val installedAtMs: Long = System.currentTimeMillis()
)
