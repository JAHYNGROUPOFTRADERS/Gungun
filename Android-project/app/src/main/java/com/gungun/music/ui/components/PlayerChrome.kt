package com.gungun.music.ui.components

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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
    val glass = GungunTheme.glassIntensity
    val isClear = GungunTheme.glassStyle == GungunGlassStyle.CLEAR
    val topAlpha = if (isClear) 0.16f + 0.12f * glass else 0.56f + 0.24f * (1f - glass)
    val bottomAlpha = if (isClear) 0.08f + 0.10f * glass else 0.42f + 0.28f * (1f - glass)
    val containerBrush = if (palette.isDark) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (isClear) 0.12f else 0.16f).compositeOverSafe(palette.surfaceHigh.copy(alpha = topAlpha)),
                palette.surfaceCard.copy(alpha = bottomAlpha)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (isClear) (0.28f + 0.18f * glass) else (topAlpha + 0.18f).coerceAtMost(0.92f)),
                Color.White.copy(alpha = bottomAlpha)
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
                        elevation = 18.dp,
                        shape = shape,
                        ambientColor = palette.orbPrimary.copy(alpha = 0.28f),
                        spotColor = palette.orbSecondary.copy(alpha = 0.32f)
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
                .padding(horizontal = GungunSpacing.sm, vertical = GungunSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AlbumArtwork(
                artworkUri = track.artworkUri,
                contentDescription = track.album,
                modifier = Modifier.size(44.dp),
                cornerRadius = GungunRadii.sm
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
                    .size(44.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = CircleShape,
                        ambientColor = palette.accent.copy(alpha = 0.45f),
                        spotColor = palette.accent.copy(alpha = 0.55f)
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
                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
            ) {
                Icon(
                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playback.isPlaying) "Pause" else "Play",
                    tint = palette.onAccent,
                    modifier = Modifier.size(22.dp)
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
        LinearProgressIndicator(
            progress = { progress },
            color = palette.accent,
            trackColor = palette.divider.copy(alpha = 0.4f),
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
        )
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
        if (isClear) Color.White.copy(alpha = 0.08f + 0.08f * glass) else Color(0xFF1F2340).copy(alpha = 0.54f + 0.28f * (1f - glass))
    } else {
        if (isClear) Color.White.copy(alpha = 0.26f + 0.16f * glass) else Color.White.copy(alpha = 0.56f + 0.30f * (1f - glass))
    }
    val navBottom = if (palette.isDark) {
        if (isClear) Color.Black.copy(alpha = 0.14f + 0.12f * glass) else Color(0xFF111322).copy(alpha = 0.46f + 0.34f * (1f - glass))
    } else {
        if (isClear) Color.White.copy(alpha = 0.10f + 0.14f * glass) else Color.White.copy(alpha = 0.38f + 0.34f * (1f - glass))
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
                            elevation = 20.dp,
                            shape = shape,
                            ambientColor = palette.orbPrimary.copy(alpha = 0.28f),
                            spotColor = palette.orbSecondary.copy(alpha = 0.32f)
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(shape)
                .background(Brush.linearGradient(listOf(navTop, navBottom)))
                .border(1.25.dp, navBorder, shape)
                .padding(horizontal = GungunSpacing.xs, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GungunTab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                val tint = if (selected) {
                    if (palette.isDark) palette.onAccent else palette.accent
                } else {
                    palette.secondaryText
                }
                val activeBrush = if (selected) {
                    if (palette.isDark) {
                        Brush.linearGradient(listOf(palette.accent, palette.orbSecondary))
                    } else {
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.85f),
                                palette.accent.copy(alpha = 0.16f)
                            )
                        )
                    }
                } else {
                    Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(GungunRadii.pill))
                        .background(activeBrush)
                        .then(
                            if (selected) {
                                Modifier.border(
                                    1.dp,
                                    Color.White.copy(alpha = if (palette.isDark) 0.38f else 0.78f),
                                    RoundedCornerShape(GungunRadii.pill)
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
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

private fun Color.compositeOverSafe(background: Color): Color {
    val a = this.alpha
    val inv = 1f - a
    return Color(
        red = this.red * a + background.red * inv,
        green = this.green * a + background.green * inv,
        blue = this.blue * a + background.blue * inv,
        alpha = (a + background.alpha * inv).coerceIn(0f, 1f)
    )
}
