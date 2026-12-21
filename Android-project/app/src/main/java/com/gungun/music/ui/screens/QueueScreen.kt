package com.gungun.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gungun.music.R
import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.ui.components.AlbumArtwork
import com.gungun.music.ui.components.EmptyState
import com.gungun.music.ui.components.GlassButton
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.GlassIconButton
import com.gungun.music.ui.components.GungunBackground
import com.gungun.music.ui.theme.GungunMonoStyle
import com.gungun.music.ui.theme.GungunRadii
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme

@Composable
fun QueueScreen(
    playback: PlaybackState,
    onBack: () -> Unit,
    onSkipToIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onShuffleQueue: () -> Unit,
    onOpenSmartShuffle: () -> Unit
) {
    val palette = GungunTheme.palette
    GungunBackground {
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
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.queue_title), style = MaterialTheme.typography.titleLarge, color = palette.primaryText)
                    Text(stringResource(R.string.label_tracks_count, playback.queue.size), style = GungunMonoStyle, color = palette.secondaryText)
                }
                GlassIconButton(
                    icon = Icons.Rounded.DeleteSweep,
                    contentDescription = stringResource(R.string.queue_clear),
                    onClick = onClearQueue
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
            ) {
                GlassButton(
                    text = stringResource(R.string.queue_smart_mode, playback.shuffleMode.name.lowercase().replaceFirstChar { it.uppercase() }),
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = onOpenSmartShuffle,
                    primary = true,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = stringResource(R.string.action_shuffle),
                    icon = Icons.Rounded.Shuffle,
                    onClick = onShuffleQueue
                )
            }

            if (playback.queue.isEmpty()) {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    title = stringResource(R.string.queue_empty_title),
                    message = stringResource(R.string.queue_empty_message),
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 48.dp, top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(playback.queue, key = { idx, t -> "${idx}_${t.id}" }) { index, track ->
                        val isCurrent = index == playback.currentIndex
                        val isUpNext = index == playback.currentIndex + 1
                        GlassCard(
                            modifier = Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .padding(horizontal = GungunSpacing.md),
                            elevated = isCurrent,
                            contentPadding = PaddingValues(horizontal = GungunSpacing.sm, vertical = GungunSpacing.xs),
                            onClick = { onSkipToIndex(index) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AlbumArtwork(
                                    artworkUri = track.artworkUri,
                                    contentDescription = track.album,
                                    modifier = Modifier.size(44.dp),
                                    cornerRadius = GungunRadii.sm
                                )
                                Spacer(modifier = Modifier.width(GungunSpacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    if (isCurrent || isUpNext) {
                                        Text(
                                            text = stringResource(if (isCurrent) R.string.now_playing_header else R.string.queue_up_next),
                                            style = GungunMonoStyle,
                                            color = if (isCurrent) palette.accent else palette.secondaryText,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(GungunRadii.pill))
                                                .background(palette.surfaceGlassElevated)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isCurrent) palette.accent else palette.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = track.artist,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (index > playback.currentIndex + 1) {
                                    IconButton(
                                        onClick = {
                                            val target = (playback.currentIndex + 1).coerceIn(0, playback.queue.lastIndex)
                                            onMoveItem(index, target)
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.VerticalAlignTop,
                                            contentDescription = stringResource(R.string.action_play_next),
                                            tint = palette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (index > 0) {
                                    IconButton(
                                        onClick = { onMoveItem(index, index - 1) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(R.string.label_move_up), tint = palette.secondaryText, modifier = Modifier.size(18.dp))
                                    }
                                }
                                if (index < playback.queue.lastIndex) {
                                    IconButton(
                                        onClick = { onMoveItem(index, index + 1) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = stringResource(R.string.label_move_down), tint = palette.secondaryText, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(
                                    onClick = { onRemoveItem(index) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_remove), tint = palette.secondaryText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
