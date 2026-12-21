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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gungun.music.R
import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.domain.model.PlaylistInfo
import com.gungun.music.domain.model.Track
import com.gungun.music.ui.components.AlbumArtwork
import com.gungun.music.ui.components.EmptyState
import com.gungun.music.ui.components.GlassButton
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.GlassIconButton
import com.gungun.music.ui.components.GungunBackground
import com.gungun.music.ui.components.SongListItem
import com.gungun.music.ui.components.formatDurationMs
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme
import kotlinx.coroutines.flow.Flow

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistInfo>,
    favoriteIds: Set<String>,
    playback: PlaybackState,
    observeTracks: (Long) -> Flow<List<Track>>,
    onBack: () -> Unit,
    onCreatePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveTrack: (Long, String) -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    val palette = GungunTheme.palette
    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedPlaylist by remember { mutableStateOf<PlaylistInfo?>(null) }
    var deleteConfirmPlaylist by remember { mutableStateOf<PlaylistInfo?>(null) }

    GungunBackground {
        val detail = selectedPlaylist
        if (detail != null) {
            val tracks by remember(detail.id) { observeTracks(detail.id) }.collectAsState(initial = emptyList())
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
                    GlassIconButton(Icons.Rounded.ArrowBack, stringResource(R.string.action_back), onClick = { selectedPlaylist = null })
                    Text(
                        text = detail.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = GungunSpacing.sm)
                    )
                    GlassIconButton(
                        Icons.Rounded.Delete,
                        stringResource(R.string.playlists_delete_cd),
                        tint = palette.error,
                        onClick = { deleteConfirmPlaylist = detail }
                    )
                }

                if (tracks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.xs),
                        horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                    ) {
                        GlassButton(
                            text = stringResource(R.string.action_play_all),
                            icon = Icons.Rounded.PlayArrow,
                            primary = true,
                            onClick = { onPlayTracks(tracks, 0, false) },
                            modifier = Modifier.weight(1f)
                        )
                        GlassButton(
                            text = stringResource(R.string.action_shuffle),
                            icon = Icons.Rounded.Shuffle,
                            onClick = { onPlayTracks(tracks, 0, true) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (tracks.isEmpty()) {
                    EmptyState(
                        icon = Icons.Rounded.QueueMusic,
                        title = stringResource(R.string.playlists_detail_empty_title),
                        message = stringResource(R.string.playlists_detail_empty_message),
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 120.dp)
                    ) {
                        itemsIndexed(tracks, key = { _, t -> "pd_${t.id}" }) { index, track ->
                            SongListItem(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                isPlaying = playback.isPlaying,
                                isFavorite = track.id in favoriteIds,
                                onClick = { onPlayTracks(tracks, index, false) },
                                onFavoriteClick = { onToggleFavorite(track.id) },
                                onMoreClick = { onRemoveTrack(detail.id, track.id) }
                            )
                        }
                    }
                }
            }
        } else {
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
                    GlassIconButton(Icons.Rounded.ArrowBack, stringResource(R.string.action_back), onClick = onBack)
                    Text(stringResource(R.string.playlists_title), style = MaterialTheme.typography.headlineLarge, color = palette.primaryText)
                    GlassIconButton(Icons.Rounded.Add, stringResource(R.string.playlists_new_cd), onClick = { showCreateDialog = true })
                }

                if (playlists.isEmpty()) {
                    EmptyState(
                        icon = Icons.Rounded.QueueMusic,
                        title = stringResource(R.string.playlists_empty_title),
                        message = stringResource(R.string.playlists_empty_message),
                        actionLabel = stringResource(R.string.playlists_new),
                        onActionClick = { showCreateDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = GungunSpacing.md, vertical = GungunSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
                    ) {
                        items(playlists, key = { "pl_${it.id}" }) { pl ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { selectedPlaylist = pl }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AlbumArtwork(
                                        artworkUri = pl.artworkUri,
                                        contentDescription = pl.name,
                                        modifier = Modifier.size(56.dp)
                                    )
                                    Spacer(modifier = Modifier.width(GungunSpacing.sm))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.name, style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                                        Text(
                                            stringResource(R.string.playlists_meta, pl.trackCount, formatDurationMs(pl.totalDurationMs)),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.secondaryText
                                        )
                                    }
                                    IconButton(onClick = { deleteConfirmPlaylist = pl }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = palette.secondaryText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(stringResource(R.string.playlists_new)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.playlists_name_label)) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(stringResource(R.string.playlists_desc_label)) },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreatePlaylist(name, desc)
                    showCreateDialog = false
                }) { Text(stringResource(R.string.action_create)) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    deleteConfirmPlaylist?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmPlaylist = null },
            title = { Text(stringResource(R.string.playlists_delete_title, target.name)) },
            text = { Text(stringResource(R.string.playlists_delete_message)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePlaylist(target.id)
                    if (selectedPlaylist?.id == target.id) selectedPlaylist = null
                    deleteConfirmPlaylist = null
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmPlaylist = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}
