package com.gungun.music.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.gungun.music.R
import com.gungun.music.domain.model.SourceType
import com.gungun.music.domain.model.Track
import com.gungun.music.ui.theme.GungunMonoStyle
import com.gungun.music.ui.theme.GungunRadii
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme
import java.util.Locale

@Composable
fun GungunBackground(
    modifier: Modifier = Modifier,
    ambientTint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = GungunTheme.palette
    val glass = GungunTheme.glassIntensity
    val baseAlpha = if (palette.isDark) 0.10f + 0.18f * glass else 0.06f + 0.14f * glass
    val primaryGlow = (ambientTint ?: palette.accent).copy(alpha = baseAlpha)
    val secondaryGlow = palette.accentContainer.copy(alpha = baseAlpha * 0.75f)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.backgroundSecondary,
                        palette.background,
                        palette.background
                    )
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(primaryGlow, Color.Transparent),
                    radius = 950f
                )
            )
            .background(
                Brush.linearGradient(
                    colors = listOf(Color.Transparent, secondaryGlow, Color.Transparent)
                )
            ),
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(GungunRadii.md),
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(GungunSpacing.md),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = GungunTheme.palette
    val glass = GungunTheme.glassIntensity
    val reducedMotion = GungunTheme.reducedMotion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed && !reducedMotion) 0.97f else 1f,
        animationSpec = tween(durationMillis = 110),
        label = "glassCardScale"
    )
    val topSheen = if (palette.isDark) {
        Color.White.copy(alpha = 0.06f + 0.14f * glass)
    } else {
        Color.White.copy(alpha = 0.72f + 0.25f * glass)
    }
    val bottomFill = if (elevated) palette.surfaceGlassElevated else palette.surfaceGlass
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            if (elevated) palette.glassBorderStrong else palette.glassBorder.copy(alpha = (palette.glassBorder.alpha * 1.4f).coerceAtMost(0.6f)),
            palette.glassBorder.copy(alpha = palette.glassBorder.alpha * 0.45f)
        )
    )

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        if (elevated) topSheen else bottomFill.copy(alpha = (bottomFill.alpha + 0.03f * glass).coerceAtMost(0.95f)),
                        bottomFill
                    )
                )
            )
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false
) {
    val palette = GungunTheme.palette
    val reducedMotion = GungunTheme.reducedMotion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.97f else 1f,
        animationSpec = tween(110),
        label = "glassButtonScale"
    )
    val shape = RoundedCornerShape(GungunRadii.pill)
    val bg = if (primary) palette.accent else palette.surfaceGlassElevated
    val fg = if (primary) palette.onAccent else palette.primaryText
    val border = if (primary) Color.Transparent else palette.glassBorderStrong

    Row(
        modifier = modifier
            .scale(scale)
            .height(GungunSpacing.minTouch)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = GungunSpacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(GungunSpacing.xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    size: Dp = 48.dp,
    filled: Boolean = false
) {
    val palette = GungunTheme.palette
    val bg = if (filled) palette.surfaceGlassElevated else palette.surfaceGlass
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, palette.glassBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint ?: palette.primaryText,
            modifier = Modifier.size(size * 0.46f)
        )
    }
}

@Composable
fun AlbumArtwork(
    artworkUri: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = GungunRadii.sm
) {
    val palette = GungunTheme.palette
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.surfaceHigh, palette.surfaceCard)
                )
            )
            .border(1.dp, palette.glassBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = palette.accent.copy(alpha = 0.65f),
            modifier = Modifier.size(24.dp)
        )
        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = artworkUri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun SourceIndicator(
    source: SourceType,
    modifier: Modifier = Modifier
) {
    val palette = GungunTheme.palette
    val label = when (source) {
        SourceType.LOCAL -> stringResource(R.string.label_source_local)
        SourceType.EXTENSION -> stringResource(R.string.label_source_online)
    }
    Text(
        text = label.uppercase(Locale.getDefault()),
        style = GungunMonoStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
        color = palette.accent,
        modifier = modifier
            .clip(RoundedCornerShape(GungunRadii.pill))
            .background(palette.accent.copy(alpha = 0.14f))
            .border(1.dp, palette.accent.copy(alpha = 0.30f), RoundedCornerShape(GungunRadii.pill))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val palette = GungunTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = palette.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(GungunRadii.pill))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = GungunSpacing.xs, vertical = GungunSpacing.xxs)
            )
        }
    }
}

@Composable
fun SongListItem(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onMoreClick: (() -> Unit)? = null,
    onDownloadClick: (() -> Unit)? = null,
    onAddToQueueClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = GungunTheme.palette
    val bgColor = if (isCurrent) palette.accent.copy(alpha = 0.10f) else Color.Transparent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(GungunRadii.sm))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(52.dp)) {
            AlbumArtwork(
                artworkUri = track.artworkUri,
                contentDescription = track.album,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = GungunRadii.sm
            )
            if (isCurrent && isPlaying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(GungunRadii.sm))
                        .background(Color.Black.copy(alpha = 0.48f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = stringResource(R.string.label_playing),
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(GungunSpacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (isCurrent) palette.accent else palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${track.artist} · ${track.album}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(GungunSpacing.xs))
        Text(
            text = formatDurationMs(track.durationMs),
            style = GungunMonoStyle,
            color = palette.secondaryText
        )
        IconButton(
            onClick = onFavoriteClick,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(
                    if (isFavorite) R.string.label_remove_favorite else R.string.label_add_favorite
                ),
                tint = if (isFavorite) palette.accent else palette.secondaryText,
                modifier = Modifier.size(20.dp)
            )
        }
        if (onAddToQueueClick != null) {
            IconButton(
                onClick = onAddToQueueClick,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = stringResource(R.string.action_add_to_queue),
                    tint = palette.secondaryText,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        if (onDownloadClick != null && track.isOnline) {
            IconButton(
                onClick = onDownloadClick,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = stringResource(R.string.action_download),
                    tint = palette.accent,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        if (onMoreClick != null) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.action_more_options),
                    tint = palette.secondaryText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val palette = GungunTheme.palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(GungunSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(palette.surfaceGlassElevated)
                .border(1.dp, palette.glassBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(GungunSpacing.md))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.primaryText,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(GungunSpacing.xs))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondaryText,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(GungunSpacing.lg))
            GlassButton(text = actionLabel, onClick = onActionClick, primary = true)
        }
    }
}

@Composable
fun ErrorState(
    title: String,
    message: String,
    onRetry: () -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    EmptyState(
        icon = icon,
        title = title,
        message = message,
        actionLabel = stringResource(R.string.action_retry),
        onActionClick = onRetry,
        modifier = modifier
    )
}

@Composable
fun LoadingState(
    message: String = stringResource(R.string.label_loading),
    modifier: Modifier = Modifier
) {
    val palette = GungunTheme.palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(GungunSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            color = palette.accent,
            trackColor = palette.surfaceHigh,
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.height(GungunSpacing.sm))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondaryText
        )
    }
}

fun formatDurationMs(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
