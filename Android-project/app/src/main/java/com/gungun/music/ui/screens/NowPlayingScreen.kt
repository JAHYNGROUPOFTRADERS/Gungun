package com.gungun.music.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.domain.model.RepeatMode
import com.gungun.music.ui.components.AlbumArtwork
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.GlassIconButton
import com.gungun.music.ui.components.GungunBackground
import com.gungun.music.ui.components.LiquidGlassSlider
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
    downloadAvailable: Boolean,
    onDownloadCurrent: () -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit
) {
    val palette = GungunTheme.palette
    val reducedMotion = GungunTheme.reducedMotion
    val track = playback.currentTrack
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var showTimerMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }

    val duration = playback.durationMs.coerceAtLeast(1L)
    val currentFraction = if (isDragging) {
        dragFraction
    } else {
        (playback.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }
    val displayedPositionMs = (currentFraction * duration).toLong()

    val artworkScale by animateFloatAsState(
        targetValue = if (playback.isPlaying || reducedMotion) 1f else 0.93f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "artworkScale"
    )

    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (playPressed && !reducedMotion) 0.91f else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "playOrbScale"
    )

    GungunBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = GungunSpacing.lg, vertical = GungunSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // OS 26 Sheet Drag Handle + Header
            Box(
                modifier = Modifier
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(palette.primaryText.copy(alpha = if (palette.isDark) 0.28f else 0.18f))
            )
            Spacer(modifier = Modifier.height(GungunSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassIconButton(
                    icon = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize player",
                    onClick = onDismiss,
                    size = 46.dp
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Now Playing",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.primaryText
                    )
                    if (track != null) {
                        Spacer(modifier = Modifier.height(3.dp))
                        SourceIndicator(source = track.sourceType)
                    }
                }
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Open queue",
                    onClick = onOpenQueue,
                    size = 46.dp
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Luminous Floating Artwork Showcase
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                // Soft glowing halo behind artwork
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(artworkScale * 1.06f)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    palette.orbPrimary.copy(alpha = if (palette.isDark) 0.42f else 0.36f),
                                    palette.orbSecondary.copy(alpha = if (palette.isDark) 0.22f else 0.20f),
                                    Color.Transparent
                                )
                            ),
                            shape = RoundedCornerShape(36.dp)
                        )
                )
                AlbumArtwork(
                    artworkUri = track?.artworkUri,
                    contentDescription = track?.album,
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(artworkScale)
                        .shadow(
                            elevation = if (playback.isPlaying) 28.dp else 14.dp,
                            shape = RoundedCornerShape(28.dp),
                            ambientColor = palette.orbPrimary.copy(alpha = 0.45f),
                            spotColor = palette.orbSecondary.copy(alpha = 0.50f)
                        )
                        .border(
                            width = 1.5.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (palette.isDark) 0.46f else 0.85f),
                                    palette.glassBorder.copy(alpha = 0.18f),
                                    palette.accent.copy(alpha = 0.35f)
                                )
                            ),
                            shape = RoundedCornerShape(28.dp)
                        ),
                    cornerRadius = 28.dp
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Error banner if any
            // Local capture: errorMessage is a public API property in :core,
            // so smart cast on playback.errorMessage is not possible here.
            val errorMessage = playback.errorMessage
            if (errorMessage != null) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = GungunSpacing.sm),
                    contentPadding = PaddingValues(GungunSpacing.sm)
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.error
                    )
                }
            }

            // Track info + frosted heart button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: "Nothing playing",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = track?.let {
                            if (it.album.isNotBlank()) "${it.artist} · ${it.album}" else it.artist
                        } ?: "Choose a song from your library",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (track?.isOnline == true) {
                    Spacer(modifier = Modifier.width(GungunSpacing.xs))
                    GlassIconButton(
                        icon = Icons.Rounded.Download,
                        contentDescription = if (downloadAvailable) "Download track" else "Add download source to save",
                        onClick = onDownloadCurrent,
                        tint = if (downloadAvailable) palette.accent else palette.secondaryText,
                        size = 48.dp,
                        filled = downloadAvailable
                    )
                }
                Spacer(modifier = Modifier.width(GungunSpacing.xs))
                GlassIconButton(
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                    onClick = onToggleFavorite,
                    tint = if (isFavorite) palette.accent else palette.primaryText,
                    size = 48.dp,
                    filled = isFavorite
                )
            }

            // Quality & timer pills
            if (track != null) {
                Spacer(modifier = Modifier.height(GungunSpacing.xs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
                ) {
                    GlassPillBadge(
                        text = track.mimeType.substringAfter('/').uppercase().ifBlank { "AUDIO" },
                        color = palette.accent
                    )
                    if (playback.playbackSpeed != 1.0f) {
                        GlassPillBadge(
                            text = "${playback.playbackSpeed}x",
                            color = palette.primaryText
                        )
                    }
                    val sleepTimerRemainingMs = playback.sleepTimerRemainingMs
                    if (sleepTimerRemainingMs != null) {
                        GlassPillBadge(
                            text = "Sleep ${formatDurationMs(sleepTimerRemainingMs)}",
                            color = palette.warning
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(GungunSpacing.md))

            // Liquid Glass Seek Bar
            LiquidGlassSlider(
                value = if (isDragging) dragFraction else currentFraction,
                onValueChange = { f ->
                    isDragging = true
                    dragFraction = f
                },
                onValueChangeFinished = {
                    onSeek((dragFraction * duration).toLong())
                    isDragging = false
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(4.dp))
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
                    text = formatDurationMs(duration),
                    style = GungunMonoStyle,
                    color = palette.secondaryText
                )
            }

            Spacer(modifier = Modifier.height(GungunSpacing.md))

            // Sculpted Liquid Glass Transport Deck
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(GungunRadii.pill))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = if (palette.isDark) 0.10f else 0.55f),
                                palette.surfaceGlass
                            )
                        )
                    )
                    .border(1.dp, palette.glassBorderStrong, RoundedCornerShape(GungunRadii.pill))
                    .padding(horizontal = GungunSpacing.xs, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TransportToggleButton(
                    icon = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    active = playback.shuffleEnabled,
                    onClick = onToggleShuffle
                )
                GlassIconButton(
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    onClick = onPrevious,
                    size = 56.dp,
                    filled = true
                )
                // Primary Glossy Play/Pause Orb
                Box(
                    modifier = Modifier
                        .scale(playScale)
                        .size(80.dp)
                        .shadow(
                            elevation = 22.dp,
                            shape = CircleShape,
                            ambientColor = palette.accent.copy(alpha = 0.55f),
                            spotColor = palette.orbSecondary.copy(alpha = 0.65f)
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = if (palette.isDark) {
                                    listOf(
                                        Color.White.copy(alpha = 0.96f),
                                        palette.accent.copy(alpha = 0.92f)
                                    )
                                } else {
                                    listOf(
                                        palette.accent,
                                        palette.orbSecondary.copy(alpha = 0.95f)
                                    )
                                }
                            )
                        )
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.92f),
                                    palette.accent.copy(alpha = 0.45f)
                                )
                            ),
                            shape = CircleShape
                        )
                        .clickable(
                            interactionSource = playInteraction,
                            indication = null,
                            onClick = onTogglePlayPause
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playback.isPlaying) "Pause" else "Play",
                        tint = if (palette.isDark) Color(0xFF151226) else Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    onClick = onNext,
                    size = 56.dp,
                    filled = true
                )
                TransportToggleButton(
                    icon = if (playback.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat mode",
                    active = playback.repeatMode != RepeatMode.OFF,
                    onClick = onCycleRepeat
                )
            }

            Spacer(modifier = Modifier.height(GungunSpacing.lg))

            // Frosted Utility Dock (Queue / Smart / Sleep / Speed / Save)
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(GungunRadii.xl),
                elevated = true,
                contentPadding = PaddingValues(horizontal = GungunSpacing.xs, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DockActionItem(
                        icon = Icons.Rounded.AutoAwesome,
                        label = playback.shuffleMode.name.lowercase().replaceFirstChar { it.uppercase() },
                        onClick = onOpenSmartShuffle
                    )
                    Box {
                        DockActionItem(
                            icon = Icons.Rounded.Bedtime,
                            label = if (playback.sleepTimerRemainingMs != null) "Timer On" else "Sleep",
                            active = playback.sleepTimerRemainingMs != null,
                            onClick = { showTimerMenu = true }
                        )
                        DropdownMenu(expanded = showTimerMenu, onDismissRequest = { showTimerMenu = false }) {
                            listOf(null to "Off", 15 to "15 min", 30 to "30 min", 45 to "45 min", 60 to "60 min").forEach { (min, label) ->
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
                        DockActionItem(
                            icon = Icons.Rounded.Speed,
                            label = "${playback.playbackSpeed}x",
                            active = playback.playbackSpeed != 1.0f,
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
                    DockActionItem(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        label = "Queue",
                        onClick = onOpenQueue
                    )
                }
            }
            Spacer(modifier = Modifier.height(GungunSpacing.xs))
        }
    }
}

@Composable
private fun GlassPillBadge(
    text: String,
    color: Color
) {
    val palette = GungunTheme.palette
    Text(
        text = text,
        style = GungunMonoStyle,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(GungunRadii.pill))
            .background(palette.surfaceGlassElevated)
            .border(1.dp, palette.glassBorder, RoundedCornerShape(GungunRadii.pill))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun GlassProgressBar(
    fraction: Float,
    onSeekChange: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    accentStart: Color,
    accentEnd: Color,
    trackInactive: Color,
    thumbGlow: Color,
    modifier: Modifier = Modifier
) {
    var latestFraction by remember { mutableFloatStateOf(fraction) }
    Box(
        modifier = modifier
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    latestFraction = f
                    onSeekChange(f)
                    onSeekCommit(f)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latestFraction = f
                        onSeekChange(f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val f = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latestFraction = f
                        onSeekChange(f)
                    },
                    onDragEnd = { onSeekCommit(latestFraction) },
                    onDragCancel = { onSeekCommit(latestFraction) }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
        ) {
            val trackHeight = 4.5.dp.toPx()
            val y = (size.height - trackHeight) / 2f
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            val thumbX = (fraction.coerceIn(0f, 1f) * size.width).coerceIn(7.dp.toPx(), size.width - 7.dp.toPx())
            val centerY = size.height / 2f

            // Inactive frosted track
            drawRoundRect(
                color = trackInactive,
                topLeft = Offset(0f, y),
                size = Size(size.width, trackHeight),
                cornerRadius = corner
            )
            // Active luminous gradient track
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(accentStart, accentEnd)),
                topLeft = Offset(0f, y),
                size = Size(thumbX.coerceAtLeast(trackHeight), trackHeight),
                cornerRadius = corner
            )
            // Thumb outer glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(thumbGlow.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(thumbX, centerY),
                    radius = 13.dp.toPx()
                ),
                radius = 13.dp.toPx(),
                center = Offset(thumbX, centerY)
            )
            // Thumb core
            drawCircle(
                color = Color.White,
                radius = 6.5.dp.toPx(),
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = accentEnd,
                radius = 3.dp.toPx(),
                center = Offset(thumbX, centerY)
            )
        }
    }
}

@Composable
private fun TransportToggleButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val palette = GungunTheme.palette
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(GungunRadii.pill))
            .background(if (active) palette.accent.copy(alpha = 0.16f) else Color.Transparent)
            .then(
                if (active) {
                    Modifier.border(1.dp, palette.accent.copy(alpha = 0.40f), RoundedCornerShape(GungunRadii.pill))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) palette.accent else palette.secondaryText,
            modifier = Modifier.size(24.dp)
        )
        if (active) {
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            )
        }
    }
}

@Composable
private fun DockActionItem(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val palette = GungunTheme.palette
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(GungunRadii.md))
            .background(if (active) palette.accent.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) palette.accent else palette.primaryText,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) palette.accent else palette.secondaryText,
            maxLines = 1
        )
    }
}
