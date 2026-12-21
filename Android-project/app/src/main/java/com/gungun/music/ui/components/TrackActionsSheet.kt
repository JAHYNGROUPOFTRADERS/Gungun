package com.gungun.music.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gungun.music.R
import com.gungun.music.domain.model.PlaylistInfo
import com.gungun.music.domain.model.Track
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionsSheet(
    track: Track,
    playlists: List<PlaylistInfo>,
    onDismiss: () -> Unit,
    onDownload: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Long, String) -> Unit
) {
    val palette = GungunTheme.palette
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.primaryText
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText
            )
            Spacer(modifier = Modifier.height(GungunSpacing.xs))
            if (track.isOnline) {
                SheetActionRow(
                    icon = Icons.Rounded.Download,
                    label = stringResource(R.string.action_download)
                ) {
                    onDownload(track)
                    onDismiss()
                }
            }
            SheetActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                label = stringResource(R.string.action_play_next)
            ) {
                onPlayNext(track)
                onDismiss()
            }
            SheetActionRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = stringResource(R.string.action_add_to_queue)
            ) {
                onAddToQueue(track)
                onDismiss()
            }
            playlists.forEach { pl ->
                SheetActionRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    label = stringResource(R.string.action_add_to_playlist, pl.name)
                ) {
                    onAddToPlaylist(pl.id, track.id)
                    onDismiss()
                }
            }
            Spacer(modifier = Modifier.height(GungunSpacing.md))
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val palette = GungunTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = palette.accent)
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = palette.primaryText)
    }
}
