package com.gungun.music.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.gungun.music.domain.model.SourceType
import com.gungun.music.domain.model.Track
import com.gungun.music.ui.theme.GungunGlassStyle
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
    val isClear = GungunTheme.glassStyle == GungunGlassStyle.CLEAR
    val orbAlpha = if (isClear) {
        if (palette.isDark) 0.10f + 0.14f * glass else 0.14f + 0.16f * glass
    } else {
        if (palette.isDark) 0.16f + 0.24f * glass else 0.26f + 0.30f * glass
    }
    val useGrain = GungunTheme.glassTexture
    val primaryOrb = (ambientTint ?: palette.orbPrimary).copy(alpha = orbAlpha)
    val secondaryOrb = palette.orbSecondary.copy(alpha = orbAlpha * 0.85f)
    val tertiaryOrb = palette.orbTertiary.copy(alpha = orbAlpha * 0.65f)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        palette.backgroundSecondary,
                        palette.background,
                        palette.backgroundSecondary.copy(alpha = 0.92f)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryOrb, Color.Transparent),
                    center = Offset(w * 0.18f, h * 0.14f),
                    radius = w * 0.92f
                ),
                radius = w * 0.92f,
                center = Offset(w * 0.18f, h * 0.14f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryOrb, Color.Transparent),
                    center = Offset(w * 0.92f, h * 0.42f),
                    radius = w * 0.88f
                ),
                radius = w * 0.88f,
                center = Offset(w * 0.92f, h * 0.42f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tertiaryOrb, Color.Transparent),
                    center = Offset(w * 0.24f, h * 0.84f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.24f, h * 0.84f)
            )
            // Vignette: deepens edges so glass panels and text pop
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        (if (palette.isDark) Color.Black else palette.backgroundSecondary)
                            .copy(alpha = if (palette.isDark) 0.34f else 0.20f)
                    ),
                    center = Offset(w * 0.5f, h * 0.42f),
                    radius = maxOf(w, h) * 0.78f
                ),
                topLeft = Offset.Zero,
                size = size
            )
            // Soft diagonal glass light streak
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (palette.isDark) 0.045f else 0.12f),
                        Color.Transparent
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.85f, h * 0.55f)
                ),
                topLeft = Offset.Zero,
                size = size
            )
            // Bottom vignette for depth
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        (if (palette.isDark) Color.Black else Color(0xFF15161A)).copy(
                            alpha = if (palette.isDark) 0.34f else 0.07f
                        )
                    ),
                    startY = h * 0.55f,
                    endY = h
                ),
                topLeft = Offset(0f, 0f),
                size = size
            )
        }
        // Fine grain texture that gives the liquid glass surface a real material feel
        if (useGrain) {
            GlassGrainOverlay(modifier = Modifier.fillMaxSize(), alpha = 0.85f)
        }
        content()
    }
}

/**
 * Draws a fine, deterministic grain over a glass surface. The dots read as frosted
 * glass texture and scale with the Liquid Glass intensity.
 */
@Composable
fun GlassGrainOverlay(
    modifier: Modifier = Modifier,
    alpha: Float = 1f
) {
    val palette = GungunTheme.palette
    val glass = GungunTheme.glassIntensity
    Canvas(modifier = modifier) {
        val count = ((size.width * size.height) / 240f).toInt().coerceIn(60, 1100)
        var seed = 0x1F3D5B79
        val dotRadius = 0.9.dp.toPx()
        val base = if (palette.isDark) Color.White else Color(0xFF15161A)
        val strength = (0.55f + 0.45f * glass) * alpha
        repeat(count) {
            seed = seed * 1103515245 + 12345
            val rx = ((seed ushr 8) and 0xFFFF) / 65535f
            seed = seed * 1103515245 + 12345
            val ry = ((seed ushr 8) and 0xFFFF) / 65535f
            seed = seed * 1103515245 + 12345
            val tone = ((seed ushr 4) and 0x1F) / 31f
            val dotAlpha = ((if (tone > 0.5f) 0.10f else 0.045f) * strength).coerceIn(0f, 0.4f)
            drawCircle(
                color = base.copy(alpha = dotAlpha),
                radius = dotRadius,
                center = Offset(rx * size.width, ry * size.height)
            )
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(GungunRadii.lg),
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(GungunSpacing.md),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = GungunTheme.palette
    val glass = GungunTheme.glassIntensity
    val isClear = GungunTheme.glassStyle == GungunGlassStyle.CLEAR
    val reducedMotion = GungunTheme.reducedMotion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed && !reducedMotion) 0.97f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "glassCardScale"
    )
    val topSheen = if (isClear) {
        if (palette.isDark) {
            Color.White.copy(alpha = (if (elevated) 0.10f else 0.055f) + 0.05f * glass)
        } else {
            Color.White.copy(alpha = (if (elevated) 0.36f else 0.24f) + 0.18f * glass)
        }
    } else {
        if (palette.isDark) {
            Color.White.copy(alpha = (if (elevated) 0.16f else 0.09f) + 0.12f * glass)
        } else {
            Color.White.copy(alpha = (if (elevated) 0.66f else 0.46f) + 0.26f * glass)
        }
    }
    val bottomFill = if (elevated) palette.surfaceGlassElevated else palette.surfaceGlass
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            if (elevated) palette.glassBorderStrong else palette.glassBorder.copy(alpha = (palette.glassBorder.alpha * 1.35f).coerceAtMost(0.9f)),
            palette.glassBorder.copy(alpha = palette.glassBorder.alpha * 0.28f),
            palette.glassBorder.copy(alpha = palette.glassBorder.alpha * 0.65f)
        )
    )
    val specularAlpha = if (palette.isDark) {
        (if (elevated) 0.16f else 0.10f) + 0.06f * glass
    } else {
        (if (elevated) 0.55f else 0.38f) + 0.12f * glass
    }

    Box(
        modifier = modifier
            .scale(scale)
            .then(
                if (elevated && !isClear) {
                    Modifier.shadow(
                        elevation = 18.dp,
                        shape = shape,
                        ambientColor = palette.orbPrimary.copy(alpha = if (palette.isDark) 0.30f else 0.22f),
                        spotColor = palette.orbSecondary.copy(alpha = if (palette.isDark) 0.32f else 0.24f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        topSheen,
                        bottomFill,
                        bottomFill.copy(alpha = (bottomFill.alpha * 0.80f).coerceAtLeast(if (isClear) 0.015f else 0.04f))
                    )
                )
            )
            .border(width = if (elevated) 1.25.dp else 1.dp, brush = borderBrush, shape = shape)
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
    ) {
        // Top-left specular sheen that gives the panel a real glass feel
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = specularAlpha),
                            Color.Transparent,
                            Color.Transparent
                        ),
                        start = Offset.Zero,
                        end = Offset(900f, 620f)
                    )
                )
        )
        // Inner top rim light, like light catching the edge of thick glass
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (palette.isDark) 0.34f else 0.85f),
                            Color.White.copy(alpha = 0.10f),
                            Color.Transparent
                        )
                    )
                )
        )
        // Bottom refraction rim: light bending through the lower glass edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.accent.copy(alpha = if (palette.isDark) 0.28f else 0.18f),
                            Color.Transparent
                        )
                    )
                )
        )
        // Pressed state: brief sheen lift so taps feel like touching real glass
        if (pressed && onClick != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.White.copy(alpha = if (palette.isDark) 0.06f else 0.10f))
            )
        }
        if (GungunTheme.glassTexture) {
            GlassGrainOverlay(
                modifier = Modifier.matchParentSize(),
                alpha = if (isClear) 0.65f else 0.9f
            )
        }
        Box(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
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
    val bgBrush = if (primary) {
        Brush.linearGradient(
            colors = listOf(palette.accent, palette.orbSecondary.copy(alpha = 0.92f).compositeOverSafe(palette.accent))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.62f).compositeOverSafe(palette.surfaceGlassElevated),
                palette.surfaceGlassElevated
            )
        )
    }
    val fg = if (primary) palette.onAccent else palette.primaryText
    val border = if (primary) Color.White.copy(alpha = 0.42f) else palette.glassBorderStrong

    Row(
        modifier = modifier
            .scale(scale)
            .height(GungunSpacing.minTouch)
            .then(
                if (primary) {
                    Modifier.shadow(
                        elevation = 10.dp,
                        shape = shape,
                        ambientColor = palette.accent.copy(alpha = 0.45f),
                        spotColor = palette.orbSecondary.copy(alpha = 0.50f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(bgBrush)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (primary) 0.22f else if (palette.isDark) 0.10f else 0.35f),
                        Color.Transparent
                    )
                )
            )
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
    val isClear = GungunTheme.glassStyle == GungunGlassStyle.CLEAR
    val reducedMotion = GungunTheme.reducedMotion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.90f else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "glassIconScale"
    )
    val bgBrush = Brush.linearGradient(
        colors = if (filled) {
            listOf(
                Color.White.copy(alpha = if (palette.isDark) { if (isClear) 0.14f else 0.22f } else { if (isClear) 0.36f else 0.72f }),
                palette.surfaceGlassElevated
            )
        } else {
            listOf(
                Color.White.copy(alpha = if (palette.isDark) { if (isClear) 0.08f else 0.14f } else { if (isClear) 0.24f else 0.56f }),
                palette.surfaceGlass
            )
        }
    )
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            palette.glassBorderStrong,
            palette.glassBorder.copy(alpha = palette.glassBorder.alpha * 0.35f),
            palette.glassBorder.copy(alpha = palette.glassBorder.alpha * 0.75f)
        )
    )
    Box(
        modifier = modifier
            .scale(scale)
            .size(size)
            .then(
                if (filled) {
                    Modifier.shadow(
                        elevation = 10.dp,
                        shape = CircleShape,
                        ambientColor = palette.orbPrimary.copy(alpha = 0.28f),
                        spotColor = palette.orbSecondary.copy(alpha = 0.32f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(bgBrush)
            .border(if (filled) 1.25.dp else 1.dp, rimBrush, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint ?: palette.primaryText,
            modifier = Modifier.size(size * 0.48f)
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
                    colors = listOf(
                        palette.accent.copy(alpha = 0.22f),
                        palette.surfaceHigh,
                        palette.surfaceCard
                    )
                )
            )
            .border(1.dp, palette.glassBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = palette.accent.copy(alpha = 0.70f),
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
        SourceType.LOCAL -> "Local"
        SourceType.EXTENSION -> "Online"
    }
    Text(
        text = label.uppercase(LocalLocale.current.platformLocale),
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
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(GungunRadii.pill))
                    .background(
                        Brush.verticalGradient(
                            listOf(palette.accent, palette.orbSecondary)
                        )
                    )
            )
            Spacer(modifier = Modifier.width(GungunSpacing.xs))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = palette.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(GungunRadii.pill))
                    .background(palette.accent.copy(alpha = 0.10f))
                    .border(1.dp, palette.accent.copy(alpha = 0.22f), RoundedCornerShape(GungunRadii.pill))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = GungunSpacing.sm, vertical = 4.dp)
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
    val shape = RoundedCornerShape(GungunRadii.md)
    val bgBrush = if (isCurrent) {
        Brush.linearGradient(
            listOf(
                palette.accent.copy(alpha = if (palette.isDark) 0.22f else 0.16f),
                palette.surfaceGlassElevated
            )
        )
    } else {
        Brush.linearGradient(listOf(palette.surfaceGlass, palette.surfaceGlass.copy(alpha = 0.55f)))
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = GungunSpacing.xs, vertical = 3.dp)
            .clip(shape)
            .background(bgBrush)
            .border(
                width = if (isCurrent) 1.dp else 0.8.dp,
                color = if (isCurrent) palette.accent.copy(alpha = 0.48f) else palette.glassBorder.copy(alpha = palette.glassBorder.alpha * 0.65f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = GungunSpacing.sm, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(54.dp)) {
            AlbumArtwork(
                artworkUri = track.artworkUri,
                contentDescription = track.album,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 14.dp
            )
            if (isCurrent && isPlaying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.50f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Playing",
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
                text = if (track.album.isNotBlank()) "${track.artist} · ${track.album}" else track.artist,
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
                contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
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
                    contentDescription = "Add to queue",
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
                    contentDescription = "Download",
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
                    contentDescription = "More options",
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
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            palette.accent.copy(alpha = 0.20f),
                            palette.surfaceGlassElevated
                        )
                    )
                )
                .border(1.dp, palette.glassBorderStrong, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(GungunSpacing.md))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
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
        actionLabel = "Retry",
        onActionClick = onRetry,
        modifier = modifier
    )
}

@Composable
fun LoadingState(
    message: String = "Loading…",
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

internal fun Color.compositeOverSafe(background: Color): Color {
    val a = this.alpha
    val inv = 1f - a
    return Color(
        red = this.red * a + background.red * inv,
        green = this.green * a + background.green * inv,
        blue = this.blue * a + background.blue * inv,
        alpha = (a + background.alpha * inv).coerceIn(0f, 1f)
    )
}
