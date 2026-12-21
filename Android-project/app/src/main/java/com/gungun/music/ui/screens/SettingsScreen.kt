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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gungun.music.R
import com.gungun.music.domain.model.AppSettings
import com.gungun.music.ui.components.GlassButton
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.GungunBackground
import com.gungun.music.ui.localization.AppLanguage
import com.gungun.music.ui.theme.GungunAccentPreset
import com.gungun.music.ui.theme.GungunMonoStyle
import com.gungun.music.ui.theme.GungunRadii
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme
import com.gungun.music.ui.theme.GungunThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    trackCount: Int,
    totalSizeBytes: Long,
    isCrashEndpointConfigured: Boolean = false,
    onSetThemeMode: (GungunThemeMode) -> Unit,
    onSetAccentPreset: (GungunAccentPreset) -> Unit,
    onSetAppLanguage: (AppLanguage) -> Unit = {},
    onSetGlassIntensity: (Float) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetDynamicAlbumTint: (Boolean) -> Unit,
    onSetGaplessPlayback: (Boolean) -> Unit,
    onSetCrashReportingEnabled: (Boolean) -> Unit = {},
    onScanLibrary: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenSmartShuffle: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 160.dp)
) {
    val palette = GungunTheme.palette
    var showOpenSourceLicenses by rememberSaveable { mutableStateOf(false) }

    if (showOpenSourceLicenses) {
        Dialog(
            onDismissRequest = { showOpenSourceLicenses = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            GungunBackground {
                OpenSourceLicensesScreen(
                    onBack = { showOpenSourceLicenses = false }
                )
            }
        }
    }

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
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.displayLarge,
                color = palette.primaryText
            )
        }

        // Appearance
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)) {
                    Text(stringResource(R.string.settings_appearance), style = MaterialTheme.typography.titleMedium, color = palette.accent)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
                    ) {
                        GungunThemeMode.entries.forEach { mode ->
                            val selected = settings.themeMode == mode
                            val modeLabel = when (mode) {
                                GungunThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                                GungunThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                                GungunThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(GungunRadii.pill))
                                    .background(if (selected) palette.accent else palette.surfaceGlassElevated)
                                    .clickable { onSetThemeMode(mode) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = modeLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.onAccent else palette.primaryText
                                )
                            }
                        }
                    }

                    Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.labelMedium, color = palette.secondaryText)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = settings.appLanguage == lang
                            val langLabel = if (lang == AppLanguage.SYSTEM) {
                                stringResource(R.string.settings_language_system)
                            } else {
                                lang.nativeLabel
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(GungunRadii.pill))
                                    .background(if (selected) palette.accent else palette.surfaceGlassElevated)
                                    .clickable { onSetAppLanguage(lang) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = langLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.onAccent else palette.primaryText
                                )
                            }
                        }
                    }

                    Text(stringResource(R.string.settings_accent_color), style = MaterialTheme.typography.labelMedium, color = palette.secondaryText)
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

                    SettingSwitchRow(stringResource(R.string.settings_dynamic_tint), settings.dynamicAlbumTint, onSetDynamicAlbumTint)
                    SettingSwitchRow(stringResource(R.string.settings_reduced_motion), settings.reducedMotion, onSetReducedMotion)
                }
            }
        }

        // Liquid Glass Controls
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.settings_liquid_glass), style = MaterialTheme.typography.titleMedium, color = palette.accent)
                        Text(
                            text = "${(settings.glassIntensity * 100).toInt()}%",
                            style = GungunMonoStyle,
                            color = palette.primaryText
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_liquid_glass_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText
                    )
                    Slider(
                        value = settings.glassIntensity,
                        onValueChange = onSetGlassIntensity,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.divider
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
                    ) {
                        val presets = listOf(
                            stringResource(R.string.settings_glass_subtle) to 0.2f,
                            stringResource(R.string.settings_glass_balanced) to 0.55f,
                            stringResource(R.string.settings_glass_rich) to 0.95f
                        )
                        presets.forEach { (label, value) ->
                            val selected = kotlin.math.abs(settings.glassIntensity - value) < 0.12f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(GungunRadii.pill))
                                    .background(if (selected) palette.accent else palette.surfaceGlassElevated)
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
                    Text(stringResource(R.string.settings_playback), style = MaterialTheme.typography.titleMedium, color = palette.accent)
                    SettingSwitchRow(stringResource(R.string.settings_gapless), settings.gaplessPlayback, onSetGaplessPlayback)
                    GlassButton(
                        text = stringResource(
                            R.string.settings_configure_shuffle,
                            settings.shuffleMode.name.lowercase().replaceFirstChar { it.uppercase() }
                        ),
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
                    Text(stringResource(R.string.settings_library_storage), style = MaterialTheme.typography.titleMedium, color = palette.accent)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.settings_indexed_tracks), style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                        Text(stringResource(R.string.label_tracks_count, trackCount), style = GungunMonoStyle, color = palette.primaryText)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.settings_device_audio_size), style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                        Text(formatBytes(totalSizeBytes), style = GungunMonoStyle, color = palette.primaryText)
                    }
                    GlassButton(
                        text = stringResource(R.string.settings_rescan_music),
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
                    Text(stringResource(R.string.settings_privacy), style = MaterialTheme.typography.titleMedium, color = palette.accent)
                    Text(
                        text = stringResource(R.string.settings_privacy_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText
                    )
                    SettingSwitchRow(
                        label = stringResource(R.string.settings_crash_reporting),
                        checked = settings.crashReportingEnabled,
                        onCheckedChange = onSetCrashReportingEnabled
                    )
                    Text(
                        text = stringResource(R.string.settings_crash_reporting_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                    Text(
                        text = stringResource(
                            if (isCrashEndpointConfigured) R.string.settings_crash_endpoint_ready
                            else R.string.settings_crash_endpoint_missing
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCrashEndpointConfigured) palette.success else palette.warning
                    )
                    GlassButton(
                        text = stringResource(R.string.settings_clear_history),
                        icon = Icons.Rounded.DeleteOutline,
                        onClick = onClearHistory,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // About & Legal
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)) {
                    Text(
                        text = stringResource(R.string.licenses_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.accent
                    )
                    Text(
                        text = stringResource(R.string.licenses_entry_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText
                    )
                    GlassButton(
                        text = stringResource(R.string.licenses_entry_title),
                        icon = Icons.Rounded.Policy,
                        onClick = { showOpenSourceLicenses = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

    }
}
