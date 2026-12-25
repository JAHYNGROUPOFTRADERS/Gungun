package com.gungun.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.ui.theme.GungunGlassStyle
import com.gungun.music.ui.theme.GungunRadii
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme

enum class GungunTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    EXPLORE("explore", "Explore", Icons.Rounded.Explore),
    SEARCH("search", "Search", Icons.Rounded.Search),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings),
    ACCOUNT("account", "Account", Icons.Rounded.Person)
}

@Composable
fun GungunMiniPlayer(
    playback: PlaybackState,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playback.currentTrack ?: return
    val palette = GungunTheme.palette
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val shape = RoundedCornerShape(GungunRadii.xl)
    val showSections = GungunTheme.sliderSections
    val glass = GungunTheme.glassIntensity
    val isClear = GungunTheme.glassStyle == GungunGlassStyle.CLEAR
    val topAlpha = if (isClear) 0.16f + 0.12f * glass else 0.62f + 0.20f * (1f - glass)
    val bottomAlpha = if (isClear) 0.08f + 0.10f * glass else 0.48f + 0.24f * (1f - glass)
    val containerBrush = if (palette.isDark) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (isClear) 0.12f else 0.17f).compositeOverSafe(palette.surfaceHigh.copy(alpha = topAlpha)),
                palette.surfaceCard.copy(alpha = bottomAlpha)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (isClear) (0.28f + 0.18f * glass) else (0.72f + 0.16f * glass).coerceAtMost(0.95f)),
                Color.White.copy(alpha = 0.55f + 0.20f * (1f - glass))
            )
        )
    }
    val borderBrush = Brush.linearGradient(
        listOf(
            palette.glassBorderStrong,
            palette.glassBorder.copy(alpha = palette.glassBorder.alpha * 0.3f),
            palette.glassBorder.copy(alpha = palette.glassBorder.alpha * 0.7f)
        )
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = GungunSpacing.md)
            .then(
                if (!isClear) {
                    Modifier.shadow(
                        elevation = 20.dp,
                        shape = shape,
                        ambientColor = palette.orbPrimary.copy(alpha = 0.30f),
                        spotColor = palette.orbSecondary.copy(alpha = 0.34f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(containerBrush)
            .border(1.2.dp, borderBrush, shape)
            .clickable(onClick = onOpenPlayer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = GungunSpacing.sm, end = GungunSpacing.sm, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AlbumArtwork(
                artworkUri = track.artworkUri,
                contentDescription = track.album,
                modifier = Modifier.size(46.dp),
                cornerRadius = 14.dp
            )
            Spacer(modifier = Modifier.width(GungunSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText,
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
            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier
                    .size(46.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = CircleShape,
                        ambientColor = palette.accent.copy(alpha = 0.50f),
                        spotColor = palette.accent.copy(alpha = 0.60f)
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                palette.accent,
                                palette.orbSecondary.copy(alpha = 0.85f).compositeOverSafe(palette.accent)
                            )
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.50f), CircleShape)
            ) {
                Icon(
                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playback.isPlaying) "Pause" else "Play",
                    tint = palette.onAccent,
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(
                onClick = onNext,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next track",
                    tint = palette.primaryText,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        // Liquid glass progress bar
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = GungunSpacing.sm)
                .height(5.dp)
                .padding(bottom = 1.dp)
        ) {
            val h = size.height
            val radius = CornerRadius(h / 2f, h / 2f)
            drawRoundRect(
                color = palette.divider.copy(alpha = 0.55f),
                topLeft = Offset.Zero,
                size = Size(size.width, h),
                cornerRadius = radius
            )
            val fillW = (size.width * progress).coerceAtLeast(0f)
            if (fillW > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(palette.accent, palette.orbSecondary)
                    ),
                    topLeft = Offset.Zero,
                    size = Size(fillW.coerceAtLeast(h), h),
                    cornerRadius = radius
                )
            }
            if (showSections) {
                for (i in 1..3) {
                    val x = size.width * (i / 4f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.40f),
                        topLeft = Offset(x - 0.5.dp.toPx(), 0f),
                        size = Size(1.dp.toPx(), h),
                        cornerRadius = CornerRadius(0.5.dp.toPx(), 0.5.dp.toPx())
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
fun GungunBottomNavBar(
    currentRoute: String?,
    onSelectTab: (GungunTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = GungunTheme.palette
    val glass = GungunTheme.glassIntensity
    val isClear = GungunTheme.glassStyle == GungunGlassStyle.CLEAR
    val shape = RoundedCornerShape(GungunRadii.pill)
    val navTop = if (palette.isDark) {
        if (isClear) Color.White.copy(alpha = 0.08f + 0.08f * glass) else Color(0xFF1E2129).copy(alpha = 0.58f + 0.26f * (1f - glass))
    } else {
        if (isClear) Color.White.copy(alpha = 0.26f + 0.16f * glass) else Color.White.copy(alpha = 0.60f + 0.28f * (1f - glass))
    }
    val navBottom = if (palette.isDark) {
        if (isClear) Color.Black.copy(alpha = 0.14f + 0.12f * glass) else Color(0xFF111318).copy(alpha = 0.50f + 0.32f * (1f - glass))
    } else {
        if (isClear) Color.White.copy(alpha = 0.10f + 0.14f * glass) else Color.White.copy(alpha = 0.42f + 0.32f * (1f - glass))
    }
    val navBorder = Brush.linearGradient(
        listOf(
            palette.glassBorderStrong,
            palette.glassBorder.copy(alpha = palette.glassBorder.alpha * 0.3f),
            palette.glassBorder.copy(alpha = palette.glassBorder.alpha * 0.7f)
        )
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.sm)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .then(
                    if (!isClear) {
                        Modifier.shadow(
                            elevation = 22.dp,
                            shape = shape,
                            ambientColor = palette.orbPrimary.copy(alpha = 0.30f),
                            spotColor = palette.orbSecondary.copy(alpha = 0.34f)
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(shape)
                .background(Brush.linearGradient(listOf(navTop, navBottom)))
                .border(1.25.dp, navBorder, shape)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GungunTab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                val tint by animateColorAsState(
                    targetValue = if (selected) {
                        if (palette.isDark) palette.onAccent else palette.accent
                    } else {
                        palette.secondaryText
                    },
                    animationSpec = tween(220),
                    label = "navTint"
                )
                val activeScale by animateFloatAsState(
                    targetValue = if (selected) 1f else 0.94f,
                    animationSpec = tween(200),
                    label = "navScale"
                )
                val activeBrush = if (selected) {
                    if (palette.isDark) {
                        Brush.linearGradient(listOf(palette.accent, palette.orbSecondary))
                    } else {
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.90f),
                                palette.accent.copy(alpha = 0.18f)
                            )
                        )
                    }
                } else {
                    Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(RoundedCornerShape(GungunRadii.pill))
                        .background(activeBrush)
                        .then(
                            if (selected) {
                                Modifier.border(
                                    1.dp,
                                    Color.White.copy(alpha = if (palette.isDark) 0.42f else 0.85f),
                                    RoundedCornerShape(GungunRadii.pill)
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size((22 * activeScale).dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
