package com.gungun.music.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks WHERE isAvailable = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 ORDER BY dateAddedSec DESC LIMIT :limit")
    fun observeRecentlyAdded(limit: Int = 30): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND lastPlayedAtMs IS NOT NULL ORDER BY lastPlayedAtMs DESC LIMIT :limit")
    fun observeRecentlyPlayed(limit: Int = 30): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND playCount > 0 ORDER BY playCount DESC LIMIT :limit")
    fun observeMostPlayed(limit: Int = 30): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND (title LIKE '%' || :q || '%' OR artist LIKE '%' || :q || '%' OR album LIKE '%' || :q || '%') ORDER BY title COLLATE NOCASE ASC")
    fun searchTracks(q: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE isAvailable = 1")
    suspend fun getAllAvailableTracks(): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTracksIgnore(tracks: List<TrackEntity>)

    @Query(
        """
        UPDATE tracks SET
            title = :title,
            artist = :artist,
            album = :album,
            artworkUri = :artworkUri,
            durationMs = :durationMs,
            mediaUri = :mediaUri,
            folderName = :folderName,
            genre = :genre,
            mimeType = :mimeType,
            dateAddedSec = :dateAddedSec,
            sizeBytes = :sizeBytes,
            isAvailable = 1
        WHERE id = :id
        """
    )
    suspend fun refreshMetadata(
        id: String,
        title: String,
        artist: String,
        album: String,
        artworkUri: String?,
        durationMs: Long,
        mediaUri: String,
        folderName: String,
        genre: String,
        mimeType: String,
        dateAddedSec: Long,
        sizeBytes: Long
    )

    @Query("UPDATE tracks SET isAvailable = 0 WHERE sourceType = 'LOCAL' AND id NOT IN (:activeIds)")
    suspend fun markMissingLocalTracks(activeIds: List<String>)

    @Query("UPDATE tracks SET isAvailable = 0 WHERE sourceType = 'LOCAL'")
    suspend fun markAllLocalTracksUnavailable()

    @Query("UPDATE tracks SET playCount = playCount + 1, lastPlayedAtMs = :playedAtMs WHERE id = :trackId")
    suspend fun recordPlay(trackId: String, playedAtMs: Long)

    @Query("UPDATE tracks SET skipCount = skipCount + 1, lastPlayedAtMs = :skippedAtMs WHERE id = :trackId")
    suspend fun recordSkip(trackId: String, skippedAtMs: Long)

    @Query("SELECT COUNT(*) FROM tracks WHERE isAvailable = 1")
    fun observeTrackCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM tracks WHERE isAvailable = 1")
    fun observeTotalSizeBytes(): Flow<Long>
}

@Dao
interface FavoriteDao {
    @Query("SELECT trackId FROM favorites")
    fun observeFavoriteIds(): Flow<List<String>>

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN favorites f ON f.trackId = t.id
        WHERE t.isAvailable = 1
        ORDER BY f.addedAtMs DESC
        """
    )
    fun observeFavoriteTracks(): Flow<List<TrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE trackId = :trackId")
    suspend fun removeFavorite(trackId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE trackId = :trackId)")
    suspend fun isFavorite(trackId: String): Boolean
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, description = :description WHERE id = :id")
    suspend fun updatePlaylist(id: Long, name: String, description: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN playlist_tracks pt ON pt.trackId = t.id
        WHERE pt.playlistId = :playlistId AND t.isAvailable = 1
        ORDER BY pt.position ASC
        """
    )
    fun observeTracksForPlaylist(playlistId: Long): Flow<List<TrackEntity>>

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getMaxPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTrackToPlaylist(entry: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(entries: List<PlaylistTrackEntity>)

    @Transaction
    suspend fun reorderPlaylistTracks(playlistId: Long, orderedTrackIds: List<String>) {
        clearPlaylistTracks(playlistId)
        val entries = orderedTrackIds.mapIndexed { idx, trackId ->
            PlaylistTrackEntity(playlistId = playlistId, trackId = trackId, position = idx)
        }
        insertPlaylistTracks(entries)
    }

    @Query("SELECT * FROM playlist_tracks")
    fun observeAllPlaylistRefs(): Flow<List<PlaylistTrackEntity>>
}

@Dao
interface HistoryDao {
    @Insert
    suspend fun insert(entry: ListeningHistoryEntity)

    @Query("DELETE FROM listening_history")
    suspend fun clearHistory()

    @Query("SELECT COUNT(*) FROM listening_history")
    fun observeHistoryCount(): Flow<Int>
}

@Dao
interface QueueDao {
    @Query("SELECT * FROM queue_entries ORDER BY position ASC")
    suspend fun getQueueEntries(): List<QueueEntryEntity>

    @Query("DELETE FROM queue_entries")
    suspend fun clearQueue()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueueEntries(entries: List<QueueEntryEntity>)

    @Transaction
    suspend fun replaceQueue(trackIds: List<String>) {
        clearQueue()
        insertQueueEntries(trackIds.mapIndexed { idx, id -> QueueEntryEntity(idx, id) })
    }
}

@Dao
interface ExtensionDao {
    @Query("SELECT * FROM extensions ORDER BY installedAtMs ASC")
    suspend fun getAll(): List<ExtensionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(extension: ExtensionEntity)

    @Query("DELETE FROM extensions WHERE id = :id")
    suspend fun delete(id: String)
}
