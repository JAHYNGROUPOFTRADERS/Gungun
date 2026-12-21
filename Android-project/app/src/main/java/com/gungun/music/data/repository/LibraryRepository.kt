package com.gungun.music.data.repository

import com.gungun.music.data.local.db.FavoriteEntity
import com.gungun.music.data.local.db.GungunDatabase
import com.gungun.music.data.local.db.ListeningHistoryEntity
import com.gungun.music.data.local.db.PlaylistEntity
import com.gungun.music.data.local.db.PlaylistTrackEntity
import com.gungun.music.data.local.db.TrackEntity
import com.gungun.music.data.local.media.MediaStoreScanner
import com.gungun.music.domain.model.PlaylistInfo
import com.gungun.music.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LibraryRepository(
    private val database: GungunDatabase,
    private val scanner: MediaStoreScanner
) {
    private val trackDao = database.trackDao()
    private val favoriteDao = database.favoriteDao()
    private val playlistDao = database.playlistDao()
    private val historyDao = database.historyDao()
    private val queueDao = database.queueDao()

    val allTracks: Flow<List<Track>> =
        trackDao.observeAllTracks().map { list -> list.map(TrackEntity::toDomain) }

    val recentlyAdded: Flow<List<Track>> =
        trackDao.observeRecentlyAdded().map { list -> list.map(TrackEntity::toDomain) }

    val recentlyPlayed: Flow<List<Track>> =
        trackDao.observeRecentlyPlayed().map { list -> list.map(TrackEntity::toDomain) }

    val mostPlayed: Flow<List<Track>> =
        trackDao.observeMostPlayed().map { list -> list.map(TrackEntity::toDomain) }

    val favoriteIds: Flow<Set<String>> =
        favoriteDao.observeFavoriteIds().map { it.toSet() }

    val favoriteTracks: Flow<List<Track>> =
        favoriteDao.observeFavoriteTracks().map { list -> list.map(TrackEntity::toDomain) }

    val totalSizeBytes: Flow<Long> = trackDao.observeTotalSizeBytes()
    val trackCount: Flow<Int> = trackDao.observeTrackCount()

    val playlists: Flow<List<PlaylistInfo>> = combine(
        playlistDao.observePlaylists(),
        playlistDao.observeAllPlaylistRefs(),
        allTracks
    ) { playlistEntities, refs, tracks ->
        val trackMap = tracks.associateBy { it.id }
        val refsByPlaylist = refs.groupBy { it.playlistId }
        playlistEntities.map { pl ->
            val plTracks = refsByPlaylist[pl.id]
                .orEmpty()
                .sortedBy { it.position }
                .mapNotNull { trackMap[it.trackId] }
            PlaylistInfo(
                id = pl.id,
                name = pl.name,
                description = pl.description,
                trackCount = plTracks.size,
                totalDurationMs = plTracks.sumOf { it.durationMs },
                artworkUri = plTracks.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
                createdAtMs = pl.createdAtMs
            )
        }
    }

    fun observeTracksForPlaylist(playlistId: Long): Flow<List<Track>> =
        playlistDao.observeTracksForPlaylist(playlistId).map { list -> list.map(TrackEntity::toDomain) }

    fun searchLocalTracks(query: String): Flow<List<Track>> =
        trackDao.searchTracks(query.trim()).map { list -> list.map(TrackEntity::toDomain) }

    suspend fun scanAndSyncLocalMusic(): Int = withContext(Dispatchers.IO) {
        val scanned = scanner.scanLocalAudio()
        if (scanned.isEmpty()) {
            trackDao.markAllLocalTracksUnavailable()
            return@withContext 0
        }
        val entities = scanned.map(TrackEntity::fromDomain)
        trackDao.insertTracksIgnore(entities)
        for (t in entities) {
            trackDao.refreshMetadata(
                id = t.id,
                title = t.title,
                artist = t.artist,
                album = t.album,
                artworkUri = t.artworkUri,
                durationMs = t.durationMs,
                mediaUri = t.mediaUri,
                folderName = t.folderName,
                genre = t.genre,
                mimeType = t.mimeType,
                dateAddedSec = t.dateAddedSec,
                sizeBytes = t.sizeBytes
            )
        }
        trackDao.markMissingLocalTracks(scanned.map { it.id })
        scanned.size
    }

    suspend fun toggleFavorite(trackId: String) = withContext(Dispatchers.IO) {
        if (favoriteDao.isFavorite(trackId)) {
            favoriteDao.removeFavorite(trackId)
        } else {
            favoriteDao.addFavorite(FavoriteEntity(trackId))
        }
    }

    suspend fun createPlaylist(name: String, description: String = ""): Long =
        withContext(Dispatchers.IO) {
            playlistDao.createPlaylist(
                PlaylistEntity(
                    name = name.trim().ifEmpty { "New Playlist" },
                    description = description.trim()
                )
            )
        }

    suspend fun renamePlaylist(id: Long, name: String, description: String = "") =
        withContext(Dispatchers.IO) {
            playlistDao.updatePlaylist(id, name.trim().ifEmpty { "Playlist" }, description.trim())
        }

    suspend fun deletePlaylist(id: Long) = withContext(Dispatchers.IO) {
        playlistDao.deletePlaylist(id)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: String) =
        withContext(Dispatchers.IO) {
            val nextPos = playlistDao.getMaxPosition(playlistId) + 1
            playlistDao.addTrackToPlaylist(
                PlaylistTrackEntity(playlistId = playlistId, trackId = trackId, position = nextPos)
            )
        }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) =
        withContext(Dispatchers.IO) {
            playlistDao.removeTrackFromPlaylist(playlistId, trackId)
        }

    suspend fun reorderPlaylist(playlistId: Long, orderedTrackIds: List<String>) =
        withContext(Dispatchers.IO) {
            playlistDao.reorderPlaylistTracks(playlistId, orderedTrackIds)
        }

    suspend fun recordPlay(trackId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        trackDao.recordPlay(trackId, now)
        historyDao.insert(ListeningHistoryEntity(trackId = trackId, playedAtMs = now, completed = true))
    }

    suspend fun recordSkip(trackId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        trackDao.recordSkip(trackId, now)
        historyDao.insert(ListeningHistoryEntity(trackId = trackId, playedAtMs = now, completed = false))
    }

    suspend fun clearListeningHistory() = withContext(Dispatchers.IO) {
        historyDao.clearHistory()
    }

    suspend fun saveQueue(trackIds: List<String>) = withContext(Dispatchers.IO) {
        queueDao.replaceQueue(trackIds)
    }

    suspend fun loadSavedQueue(): List<Track> = withContext(Dispatchers.IO) {
        val entries = queueDao.getQueueEntries()
        if (entries.isEmpty()) return@withContext emptyList()
        val allMap = trackDao.getAllAvailableTracks().associateBy { it.id }
        entries.mapNotNull { allMap[it.trackId]?.toDomain() }
    }
}
