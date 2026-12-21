package com.gungun.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gungun.music.R
import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.domain.model.RepeatMode
import com.gungun.music.ui.components.AlbumArtwork
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.GlassIconButton
import com.gungun.music.ui.components.GungunBackground
import com.gungun.music.ui.components.SourceIndicator
import com.gungun.music.ui.components.formatDurationMs
import com.gungun.music.ui.theme.GungunMonoStyle
import com.gungun.music.ui.theme.GungunRadii
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme

@Composable
fun NowPlayingScreen(
    playback: PlaybackState,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSmartShuffle: () -> Unit,
    onDownloadCurrent: () -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit
) {
    val palette = GungunTheme.palette
    val track = playback.currentTrack
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var showTimerMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }

    val duration = playback.durationMs.coerceAtLeast(1L)
    val currentFraction = if (isDragging) dragFraction else (playback.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val displayedPositionMs = (currentFraction * duration).toLong()

    GungunBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = GungunSpacing.lg, vertical = GungunSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassIconButton(
                    icon = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.label_minimize_player),
                    onClick = onDismiss
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.now_playing_header),
                        style = GungunMonoStyle,
                        color = palette.secondaryText
                    )
                    if (track != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        SourceIndicator(source = track.sourceType)
                    }
                }
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = stringResource(R.string.label_open_queue),
                    onClick = onOpenQueue
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Large album artwork
            AlbumArtwork(
                artworkUri = track?.artworkUri,
                contentDescription = track?.album,
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .aspectRatio(1f),
                cornerRadius = GungunRadii.xl
            )

            Spacer(modifier = Modifier.weight(1f))

            // Error banner if any
            if (playback.errorMessage != null) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = GungunSpacing.sm),
                    contentPadding = PaddingValues(GungunSpacing.sm)
                ) {
                    Text(
                        text = playback.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.error
                    )
                }
            }

            // Track info + favorite
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: stringResource(R.string.now_playing_nothing),
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = track?.let { "${it.artist} · ${it.album}" } ?: stringResource(R.string.now_playing_choose_song),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(R.string.label_toggle_favorite),
                        tint = if (isFavorite) palette.accent else palette.secondaryText,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            // Quality pill
            if (track != null) {
                Spacer(modifier = Modifier.height(GungunSpacing.xs))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = track.mimeType.substringAfter('/').uppercase(),
                        style = GungunMonoStyle,
                        color = palette.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(GungunRadii.pill))
                            .background(palette.surfaceGlassElevated)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                    if (playback.sleepTimerRemainingMs != null) {
                        Spacer(modifier = Modifier.width(GungunSpacing.xs))
                        Text(
                            text = stringResource(R.string.now_playing_timer_pill, formatDurationMs(playback.sleepTimerRemainingMs)),
                            style = GungunMonoStyle,
                            color = palette.warning,
                            modifier = Modifier
                                .clip(RoundedCornerShape(GungunRadii.pill))
                                .background(palette.surfaceGlassElevated)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(GungunSpacing.md))

            // Seekbar
            Slider(
                value = currentFraction,
                onValueChange = {
                    isDragging = true
                    dragFraction = it
                },
                onValueChangeFinished = {
                    onSeek((dragFraction * duration).toLong())
                    isDragging = false
                },
                colors = SliderDefaults.colors(
                    thumbColor = palette.accent,
                    activeTrackColor = palette.accent,
                    inactiveTrackColor = palette.divider
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDurationMs(displayedPositionMs),
                    style = GungunMonoStyle,
                    color = palette.secondaryText
                )
                Text(
                    text = "-${formatDurationMs((duration - displayedPositionMs).coerceAtLeast(0L))}",
                    style = GungunMonoStyle,
                    color = palette.secondaryText
                )
            }

            Spacer(modifier = Modifier.height(GungunSpacing.md))

            // Main Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.action_shuffle),
                        tint = if (playback.shuffleEnabled) palette.accent else palette.secondaryText,
                        modifier = Modifier.size(26.dp)
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(R.string.label_previous_track),
                    onClick = onPrevious,
                    size = 56.dp,
                    filled = true
                )
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (playback.isPlaying) R.string.action_pause else R.string.action_play),
                        tint = palette.onAccent,
                        modifier = Modifier.size(38.dp)
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.label_next_track),
                    onClick = onNext,
                    size = 56.dp,
                    filled = true
                )
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = if (playback.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = stringResource(R.string.label_repeat_mode),
                        tint = if (playback.repeatMode != RepeatMode.OFF) palette.accent else palette.secondaryText,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(GungunSpacing.lg))

            // Secondary Actions Row (including Download on music control side)
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(GungunRadii.pill),
                contentPadding = PaddingValues(horizontal = GungunSpacing.sm, vertical = GungunSpacing.xs)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (track?.isOnline == true) {
                        ActionChip(
                            icon = Icons.Rounded.Download,
                            label = stringResource(R.string.action_save),
                            onClick = onDownloadCurrent
                        )
                    }
                    ActionChip(
                        icon = Icons.Rounded.AutoAwesome,
                        label = playback.shuffleMode.name.lowercase().replaceFirstChar { it.uppercase() },
                        onClick = onOpenSmartShuffle
                    )
                    Box {
                        ActionChip(
                            icon = Icons.Rounded.Bedtime,
                            label = stringResource(
                                if (playback.sleepTimerRemainingMs != null) R.string.now_playing_timer_on
                                else R.string.now_playing_sleep
                            ),
                            onClick = { showTimerMenu = true }
                        )
                        DropdownMenu(expanded = showTimerMenu, onDismissRequest = { showTimerMenu = false }) {
                            val offLabel = stringResource(R.string.now_playing_sleep_off)
                            listOf(null to offLabel, 15 to stringResource(R.string.now_playing_sleep_minutes, 15), 30 to stringResource(R.string.now_playing_sleep_minutes, 30), 45 to stringResource(R.string.now_playing_sleep_minutes, 45), 60 to stringResource(R.string.now_playing_sleep_minutes, 60)).forEach { (min, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        onSetSleepTimer(min)
                                        showTimerMenu = false
                                    }
                                )
                            }
                        }
                    }
                    Box {
                        ActionChip(
                            icon = Icons.Rounded.Speed,
                            label = "${playback.playbackSpeed}x",
                            onClick = { showSpeedMenu = true }
                        )
                        DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                            listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                                DropdownMenuItem(
                                    text = { Text("${sp}x") },
                                    onClick = {
                                        onSetPlaybackSpeed(sp)
                                        showSpeedMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(GungunSpacing.sm))
        }
    }
}

@Composable
private fun ActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val palette = GungunTheme.palette
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(GungunRadii.pill))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.primaryText,
            textAlign = TextAlign.Center
        )
    }
}
