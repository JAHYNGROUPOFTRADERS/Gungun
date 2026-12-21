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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gungun.music.R
import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.ui.theme.GungunRadii
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme

enum class GungunTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
) {
    EXPLORE("explore", R.string.tab_explore, Icons.Rounded.Explore),
    SEARCH("search", R.string.tab_search, Icons.Rounded.Search),
    SETTINGS("settings", R.string.tab_settings, Icons.Rounded.Settings),
    ACCOUNT("account", R.string.tab_account, Icons.Rounded.Person)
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
    val topAlpha = if (palette.isDark) 0.72f + 0.22f * (1f - glass) else 0.78f + 0.18f * (1f - glass)
    val bottomAlpha = if (palette.isDark) 0.58f + 0.30f * (1f - glass) else 0.66f + 0.26f * (1f - glass)
    val containerBrush = if (palette.isDark) {
        Brush.verticalGradient(
            listOf(
                palette.surfaceHigh.copy(alpha = topAlpha),
                palette.surfaceCard.copy(alpha = bottomAlpha)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = topAlpha),
                Color.White.copy(alpha = bottomAlpha)
            )
        )
    }
    val borderBrush = Brush.verticalGradient(
        listOf(palette.glassBorderStrong, palette.glassBorder.copy(alpha = palette.glassBorder.alpha * 0.4f))
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = GungunSpacing.md)
            .clip(shape)
            .background(containerBrush)
            .border(1.dp, borderBrush, shape)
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
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            ) {
                Icon(
                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (playback.isPlaying) R.string.action_pause else R.string.action_play
                    ),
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
                    contentDescription = stringResource(R.string.label_next_track),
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
    val shape = RoundedCornerShape(GungunRadii.pill)
    val navTop = if (palette.isDark) {
        Color(0xFF1A1D26).copy(alpha = 0.66f + 0.28f * (1f - glass))
    } else {
        Color.White.copy(alpha = 0.72f + 0.24f * (1f - glass))
    }
    val navBottom = if (palette.isDark) {
        Color(0xFF0E1016).copy(alpha = 0.52f + 0.36f * (1f - glass))
    } else {
        Color.White.copy(alpha = 0.58f + 0.32f * (1f - glass))
    }
    val navBorder = Brush.verticalGradient(
        listOf(palette.glassBorderStrong, palette.glassBorder.copy(alpha = palette.glassBorder.alpha * 0.4f))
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
                .height(64.dp)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(navTop, navBottom)))
                .border(1.dp, navBorder, shape)
                .padding(horizontal = GungunSpacing.xs),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GungunTab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                val tint = if (selected) palette.accent else palette.secondaryText
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(GungunRadii.pill))
                        .background(
                            if (selected) palette.accent.copy(alpha = 0.14f) else Color.Transparent
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val tabLabel = stringResource(tab.labelRes)
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tabLabel,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tabLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
