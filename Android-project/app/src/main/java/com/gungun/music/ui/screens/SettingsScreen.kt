package com.gungun.music.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.gungun.music.domain.model.AppSettings
import com.gungun.music.ui.components.GlassButton
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.LiquidGlassSlider
import com.gungun.music.ui.theme.GungunAccentPreset
import com.gungun.music.ui.theme.GungunGlassStyle
import com.gungun.music.ui.theme.GungunMonoStyle
import com.gungun.music.ui.theme.GungunRadii
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme
import com.gungun.music.ui.theme.GungunThemeMode

private const val GUNGUN_SOURCES_RELEASES_URL =
    "https://github.com/JAHYNGROUPOFTRADERS/Gungun-Sources/releases"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    trackCount: Int,
    totalSizeBytes: Long,
    onSetThemeMode: (GungunThemeMode) -> Unit,
    onSetAccentPreset: (GungunAccentPreset) -> Unit,
    onSetGlassIntensity: (Float) -> Unit,
    onSetGlassStyle: (GungunGlassStyle) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetGlassTexture: (Boolean) -> Unit,
    onSetSliderSections: (Boolean) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetDynamicAlbumTint: (Boolean) -> Unit,
    onSetGaplessPlayback: (Boolean) -> Unit,
    onScanLibrary: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenSmartShuffle: () -> Unit,
    onOpenLicenses: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 160.dp)
) {
    val palette = GungunTheme.palette
    val uriHandler = LocalUriHandler.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = GungunSpacing.md,
            end = GungunSpacing.md,
            top = GungunSpacing.sm,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(GungunSpacing.md)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displayLarge,
                    color = palette.primaryText
                )
                Text(
                    text = "Shape the glass, sound and library.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
            }
        }

        // Appearance
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium, color = palette.accent)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
                    ) {
                        GungunThemeMode.entries.forEach { mode ->
                            val selected = settings.themeMode == mode
                            val label = when (mode) {
                                GungunThemeMode.SYSTEM -> "Auto"
                                GungunThemeMode.DARK -> "Dark"
                                GungunThemeMode.LIGHT -> "Light"
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(GungunRadii.pill))
                                    .background(if (selected) palette.accent else palette.surfaceGlassElevated)
                                    .border(
                                        1.dp,
                                        if (selected) Color.Transparent else palette.glassBorder,
                                        RoundedCornerShape(GungunRadii.pill)
                                    )
                                    .clickable { onSetThemeMode(mode) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.onAccent else palette.primaryText
                                )
                            }
                        }
                    }

                    Text("Accent Color", style = MaterialTheme.typography.labelMedium, color = palette.secondaryText)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GungunSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                    ) {
                        GungunAccentPreset.entries.forEach { preset ->
                            val selected = settings.accentPreset == preset
                            val swatch = if (palette.isDark) preset.darkColor else preset.lightColor
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(64.dp)
                                    .clickable { onSetAccentPreset(preset) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) palette.primaryText else Color.Transparent,
                                            shape = CircleShape
                                        )
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = preset.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) palette.primaryText else palette.secondaryText,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    SettingSwitchRow("Dynamic album tint", settings.dynamicAlbumTint, onSetDynamicAlbumTint)
                    SettingSwitchRow("Reduced motion", settings.reducedMotion, onSetReducedMotion)
                    SettingSwitchRow("Glass grain texture", settings.glassTexture, onSetGlassTexture)
                    SettingSwitchRow("4-section slider marks", settings.sliderSections, onSetSliderSections)
                }
            }
        }

        // Liquid Glass Controls
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Liquid Glass", style = MaterialTheme.typography.titleMedium, color = palette.accent)
                        Text(
                            text = "${(settings.glassIntensity * 100).toInt()}%",
                            style = GungunMonoStyle,
                            color = palette.onAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(GungunRadii.pill))
                                .background(palette.accent)
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                    // Live glass preview
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(GungunRadii.lg))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.14f + 0.14f * settings.glassIntensity),
                                        palette.surfaceGlassElevated
                                    )
                                )
                            )
                            .border(1.dp, palette.glassBorderStrong, RoundedCornerShape(GungunRadii.lg))
                            .padding(horizontal = GungunSpacing.sm, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(palette.accent, palette.orbSecondary)))
                                .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Liquid Glass preview", style = MaterialTheme.typography.labelLarge, color = palette.primaryText)
                            Text("Frosted depth, specular light and soft glow.", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                        }
                    }
                    Text(
                        text = "Choose Frosted or full Transparent Liquid Glass for both black and white themes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
                    ) {
                        val styles = listOf(
                            GungunGlassStyle.FROSTED to "Frosted",
                            GungunGlassStyle.CLEAR to "Transparent"
                        )
                        styles.forEach { (style, label) ->
                            val selected = settings.glassStyle == style
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(GungunRadii.pill))
                                    .background(if (selected) palette.accent else palette.surfaceGlassElevated)
                                    .border(
                                        1.dp,
                                        if (selected) Color.Transparent else palette.glassBorder,
                                        RoundedCornerShape(GungunRadii.pill)
                                    )
                                    .clickable { onSetGlassStyle(style) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.onAccent else palette.primaryText
                                )
                            }
                        }
                    }
                    LiquidGlassSlider(
                        value = settings.glassIntensity,
                        onValueChange = onSetGlassIntensity,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
                    ) {
                        val presets = listOf(
                            "Clear" to 0.15f,
                            "Balanced" to 0.55f,
                            "Rich" to 0.95f
                        )
                        presets.forEach { (label, value) ->
                            val selected = kotlin.math.abs(settings.glassIntensity - value) < 0.12f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(GungunRadii.pill))
                                    .background(if (selected) palette.accent else palette.surfaceGlassElevated)
                                    .border(
                                        1.dp,
                                        if (selected) Color.Transparent else palette.glassBorder,
                                        RoundedCornerShape(GungunRadii.pill)
                                    )
                                    .clickable { onSetGlassIntensity(value) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.onAccent else palette.primaryText
                                )
                            }
                        }
                    }
                }
            }
        }

        // Playback
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)) {
                    Text("Playback", style = MaterialTheme.typography.titleMedium, color = palette.accent)
                    SettingSwitchRow("Gapless playback", settings.gaplessPlayback, onSetGaplessPlayback)
                    SettingSwitchRow("Keep screen on while playing", settings.keepScreenOn, onSetKeepScreenOn)
                    GlassButton(
                        text = "Configure Smart Shuffle (${settings.shuffleMode.name.lowercase().replaceFirstChar { it.uppercase() }})",
                        onClick = onOpenSmartShuffle,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Library & Storage
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)) {
                    Text("Library & Storage", style = MaterialTheme.typography.titleMedium, color = palette.accent)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Indexed local tracks", style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                        Text("$trackCount tracks", style = GungunMonoStyle, color = palette.primaryText)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Device audio size", style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                        Text(formatBytes(totalSizeBytes), style = GungunMonoStyle, color = palette.primaryText)
                    }
                    GlassButton(
                        text = "Rescan Device Music",
                        icon = Icons.Rounded.Refresh,
                        primary = true,
                        onClick = onScanLibrary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Privacy
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)) {
                    Text("Privacy", style = MaterialTheme.typography.titleMedium, color = palette.accent)
                    Text(
                        text = "No advertisements. No tracking SDKs. No forced account. All listening history stays locally in Room on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText
                    )
                    GlassButton(
                        text = "Clear Listening History",
                        icon = Icons.Rounded.DeleteOutline,
                        onClick = onClearHistory,
                        modifier = Modifier.fillMaxWidth()
                    )
                    GlassButton(
                        text = "Open Source Licenses",
                        onClick = onOpenLicenses,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Sources Guide
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)) {
                    Text("Sources Guide", style = MaterialTheme.typography.titleMedium, color = palette.accent)
                    Text(
                        text = "Download Stealth extension sources (.eapk) from the Gungun-Sources GitHub releases page, then install them in the Explore tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText
                    )
                    GlassButton(
                        text = "Guide",
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        primary = true,
                        onClick = {
                            runCatching { uriHandler.openUri(GUNGUN_SOURCES_RELEASES_URL) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

    }
}
