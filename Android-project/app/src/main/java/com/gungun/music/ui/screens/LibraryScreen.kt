package com.gungun.music.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gungun.music.domain.model.AlbumInfo
import com.gungun.music.domain.model.ArtistInfo
import com.gungun.music.domain.model.FolderInfo
import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.domain.model.PlaylistInfo
import com.gungun.music.domain.model.Track
import com.gungun.music.ui.components.AlbumArtwork
import com.gungun.music.ui.components.EmptyState
import com.gungun.music.ui.components.GlassButton
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.GlassIconButton
import com.gungun.music.ui.components.LoadingState
import com.gungun.music.ui.components.SongListItem
import com.gungun.music.ui.components.formatDurationMs
import com.gungun.music.ui.theme.GungunMonoStyle
import com.gungun.music.ui.theme.GungunRadii
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme
import java.util.Locale

private val libraryTabs = listOf("Songs", "Albums", "Artists", "Playlists", "Folders")

@Composable
fun LibraryScreen(
    allTracks: List<Track>,
    albums: List<AlbumInfo>,
    artists: List<ArtistInfo>,
    playlists: List<PlaylistInfo>,
    folders: List<FolderInfo>,
    favoriteIds: Set<String>,
    totalSizeBytes: Long,
    playback: PlaybackState,
    isScanning: Boolean,
    hasAudioPermission: Boolean,
    onRequestPermission: () -> Unit,
    onScanLibrary: () -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    onOpenPlaylists: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 160.dp)
) {
    val palette = GungunTheme.palette
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.displayLarge,
                    color = palette.primaryText
                )
                Text(
                    text = "${allTracks.size} tracks · ${formatBytes(totalSizeBytes)} local",
                    style = GungunMonoStyle,
                    color = palette.secondaryText
                )
            }
            GlassIconButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Rescan library",
                onClick = { if (hasAudioPermission) onScanLibrary() else onRequestPermission() }
            )
        }

        // Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = GungunSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
        ) {
            itemsIndexed(libraryTabs) { index, label ->
                val selected = selectedTab == index
                GlassCard(
                    shape = RoundedCornerShape(GungunRadii.pill),
                    elevated = selected,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    onClick = { selectedTab = index }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) palette.accent else palette.secondaryText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(GungunSpacing.sm))

        if (!hasAudioPermission) {
            EmptyState(
                icon = Icons.Rounded.LibraryMusic,
                title = "Audio permission required",
                message = "Grant permission so Stealth can scan songs, albums, artists, and folders on your phone.",
                actionLabel = "Grant Permission",
                onActionClick = onRequestPermission,
                modifier = Modifier.weight(1f)
            )
            return@Column
        }

        if (isScanning && allTracks.isEmpty()) {
            LoadingState("Scanning device audio…", modifier = Modifier.weight(1f))
            return@Column
        }

        if (allTracks.isEmpty() && selectedTab != 3) {
            EmptyState(
                icon = Icons.Rounded.LibraryMusic,
                title = "No songs found",
                message = "Copy MP3, FLAC, M4A, or WAV files onto your phone and tap scan.",
                actionLabel = "Scan Again",
                onActionClick = onScanLibrary,
                modifier = Modifier.weight(1f)
            )
            return@Column
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.xs),
                            horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                        ) {
                            GlassButton(
                                text = "Shuffle All",
                                icon = Icons.Rounded.Shuffle,
                                primary = true,
                                onClick = { onPlayTracks(allTracks, 0, true) },
                                modifier = Modifier.weight(1f)
                            )
                            GlassButton(
                                text = "Playlists",
                                icon = Icons.Rounded.QueueMusic,
                                onClick = onOpenPlaylists,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    itemsIndexed(allTracks, key = { _, t -> t.id }) { index, track ->
                        SongListItem(
                            track = track,
                            isCurrent = playback.currentTrack?.id == track.id,
                            isPlaying = playback.isPlaying,
                            isFavorite = track.id in favoriteIds,
                            onClick = { onPlayTracks(allTracks, index, false) },
                            onFavoriteClick = { onToggleFavorite(track.id) },
                            onMoreClick = { onTrackMoreClick(track) }
                        )
                    }
                }
                1 -> {
                    items(albums, key = { "alb_${it.name}" }) { album ->
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = GungunSpacing.md, vertical = 4.dp),
                            onClick = {
                                val tracks = allTracks.filter { it.album == album.name }
                                if (tracks.isNotEmpty()) onPlayTracks(tracks, 0, false)
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AlbumArtwork(
                                    artworkUri = album.artworkUri,
                                    contentDescription = album.name,
                                    modifier = Modifier.size(56.dp),
                                    cornerRadius = GungunRadii.sm
                                )
                                Spacer(modifier = Modifier.width(GungunSpacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = album.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${album.artist} · ${album.trackCount} songs · ${formatDurationMs(album.totalDurationMs)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Rounded.Album, contentDescription = null, tint = palette.accent)
                            }
                        }
                    }
                }
                2 -> {
                    items(artists, key = { "art_${it.name}" }) { artist ->
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = GungunSpacing.md, vertical = 4.dp),
                            onClick = {
                                val tracks = allTracks.filter { it.artist == artist.name }
                                if (tracks.isNotEmpty()) onPlayTracks(tracks, 0, false)
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.width(GungunSpacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = artist.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${artist.trackCount} songs · ${artist.albumCount} albums",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.secondaryText
                                    )
                                }
                            }
                        }
                    }
                }
                3 -> {
                    item {
                        GlassButton(
                            text = "Manage Playlists",
                            icon = Icons.Rounded.QueueMusic,
                            primary = true,
                            onClick = onOpenPlaylists,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.xs)
                        )
                    }
                    items(playlists, key = { "pl_${it.id}" }) { pl ->
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = GungunSpacing.md, vertical = 4.dp),
                            onClick = onOpenPlaylists
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AlbumArtwork(
                                    artworkUri = pl.artworkUri,
                                    contentDescription = pl.name,
                                    modifier = Modifier.size(52.dp)
                                )
                                Spacer(modifier = Modifier.width(GungunSpacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                                    Text(
                                        "${pl.trackCount} tracks · ${formatDurationMs(pl.totalDurationMs)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.secondaryText
                                    )
                                }
                            }
                        }
                    }
                }
                4 -> {
                    items(folders, key = { "fld_${it.name}" }) { folder ->
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = GungunSpacing.md, vertical = 4.dp),
                            onClick = {
                                val tracks = allTracks.filter { it.folderName == folder.name }
                                if (tracks.isNotEmpty()) onPlayTracks(tracks, 0, false)
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(modifier = Modifier.width(GungunSpacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.name, style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                                    Text(
                                        "${folder.trackCount} tracks · ${formatBytes(folder.totalSizeBytes)}",
                                        style = GungunMonoStyle,
                                        color = palette.secondaryText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}
