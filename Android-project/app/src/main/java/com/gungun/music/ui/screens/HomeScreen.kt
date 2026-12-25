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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.domain.model.PlaylistInfo
import com.gungun.music.domain.model.Track
import com.gungun.music.ui.components.AlbumArtwork
import com.gungun.music.ui.components.EmptyState
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.GlassIconButton
import com.gungun.music.ui.components.SectionHeader
import com.gungun.music.ui.components.SongListItem
import com.gungun.music.ui.theme.GungunRadii
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme
import java.util.Calendar

@Composable
fun HomeScreen(
    allTracks: List<Track>,
    recentlyPlayed: List<Track>,
    recentlyAdded: List<Track>,
    favoriteTracks: List<Track>,
    playlists: List<PlaylistInfo>,
    favoriteIds: Set<String>,
    playback: PlaybackState,
    hasAudioPermission: Boolean,
    onRequestPermission: () -> Unit,
    onScanLibrary: () -> Unit,
    onPlayTrack: (List<Track>, Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSmartShuffleClick: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenQueue: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 160.dp)
) {
    val palette = GungunTheme.palette
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Late night listening"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(GungunSpacing.md)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.displayLarge,
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Your Music. Your Mood. Your Rules.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Scan library",
                    onClick = { if (hasAudioPermission) onScanLibrary() else onRequestPermission() }
                )
            }
        }

        // Quick Pills
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = GungunSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
            ) {
                item {
                    QuickPill(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "Smart Shuffle",
                        onClick = onSmartShuffleClick
                    )
                }
                item {
                    QuickPill(
                        icon = Icons.Rounded.OfflinePin,
                        label = "Offline Ready (${allTracks.size})",
                        onClick = onOpenLibrary
                    )
                }
                item {
                    QuickPill(
                        icon = Icons.Rounded.QueueMusic,
                        label = "Playlists (${playlists.size})",
                        onClick = onOpenPlaylists
                    )
                }
                item {
                    QuickPill(
                        icon = Icons.Rounded.Favorite,
                        label = "Favorites (${favoriteTracks.size})",
                        onClick = onOpenLibrary
                    )
                }
            }
        }

        if (!hasAudioPermission) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = GungunSpacing.md),
                    elevated = true
                ) {
                    EmptyState(
                        icon = Icons.Rounded.LibraryMusic,
                        title = "Audio permission needed",
                        message = "Allow Stealth to discover songs stored on your device. No internet or account required.",
                        actionLabel = "Allow Audio Access",
                        onActionClick = onRequestPermission
                    )
                }
            }
        } else if (allTracks.isEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = GungunSpacing.md)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.LibraryMusic,
                        title = "Your library is quiet",
                        message = "No local audio files found yet. Add music to your device and scan again.",
                        actionLabel = "Scan Device",
                        onActionClick = onScanLibrary
                    )
                }
            }
        }

        // Recently Played Carousel
        if (recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(title = "Recently Played", actionLabel = "Queue", onActionClick = onOpenQueue)
                Spacer(modifier = Modifier.height(GungunSpacing.xs))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = GungunSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                ) {
                    itemsIndexed(recentlyPlayed.take(12), key = { _, t -> "rp_${t.id}" }) { index, track ->
                        TrackHeroCard(
                            track = track,
                            onClick = { onPlayTrack(recentlyPlayed, index) }
                        )
                    }
                }
            }
        }

        // Playlists row
        if (playlists.isNotEmpty()) {
            item {
                SectionHeader(title = "Your Playlists", actionLabel = "All", onActionClick = onOpenPlaylists)
                Spacer(modifier = Modifier.height(GungunSpacing.xs))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = GungunSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                ) {
                    items(playlists, key = { "pl_${it.id}" }) { pl ->
                        GlassCard(
                            modifier = Modifier.width(156.dp),
                            shape = RoundedCornerShape(GungunRadii.md),
                            contentPadding = PaddingValues(GungunSpacing.sm),
                            onClick = onOpenPlaylists
                        ) {
                            Column {
                                AlbumArtwork(
                                    artworkUri = pl.artworkUri,
                                    contentDescription = pl.name,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp),
                                    cornerRadius = GungunRadii.sm
                                )
                                Spacer(modifier = Modifier.height(GungunSpacing.xs))
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${pl.trackCount} tracks",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.secondaryText,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recently Added / Rotation list
        val rotation = if (recentlyAdded.isNotEmpty()) recentlyAdded.take(10) else allTracks.take(10)
        if (rotation.isNotEmpty()) {
            item {
                SectionHeader(
                    title = if (recentlyAdded.isNotEmpty()) "Recently Added" else "Your Rotation",
                    actionLabel = "See all",
                    onActionClick = onOpenLibrary
                )
            }
            itemsIndexed(rotation, key = { _, t -> "rot_${t.id}" }) { index, track ->
                SongListItem(
                    track = track,
                    isCurrent = playback.currentTrack?.id == track.id,
                    isPlaying = playback.isPlaying,
                    isFavorite = track.id in favoriteIds,
                    onClick = { onPlayTrack(rotation, index) },
                    onFavoriteClick = { onToggleFavorite(track.id) }
                )
            }
        }
    }
}

@Composable
private fun QuickPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val palette = GungunTheme.palette
    GlassCard(
        shape = RoundedCornerShape(GungunRadii.pill),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.primaryText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TrackHeroCard(
    track: Track,
    onClick: () -> Unit
) {
    val palette = GungunTheme.palette
    GlassCard(
        modifier = Modifier.width(156.dp),
        shape = RoundedCornerShape(GungunRadii.md),
        contentPadding = PaddingValues(GungunSpacing.xs),
        onClick = onClick
    ) {
        Column {
            AlbumArtwork(
                artworkUri = track.artworkUri,
                contentDescription = track.album,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                cornerRadius = GungunRadii.sm
            )
            Spacer(modifier = Modifier.height(GungunSpacing.xs))
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}
