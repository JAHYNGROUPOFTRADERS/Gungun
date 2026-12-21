package com.gungun.music.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gungun.music.R
import com.gungun.music.domain.model.AppSettings
import com.gungun.music.domain.model.ShuffleMode
import com.gungun.music.ui.components.GlassButton
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.GlassIconButton
import com.gungun.music.ui.components.GungunBackground
import com.gungun.music.ui.theme.GungunMonoStyle
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme

@Composable
fun SmartShuffleScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onSelectMode: (ShuffleMode) -> Unit,
    onSetAvoidRecentHours: (Int) -> Unit,
    onSetArtistSpacing: (Boolean) -> Unit,
    onSetFavoriteBoost: (Boolean) -> Unit,
    onSetSkipPenalty: (Boolean) -> Unit,
    onApplyToQueue: (ShuffleMode) -> Unit
) {
    val palette = GungunTheme.palette
    GungunBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(GungunSpacing.md),
            verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                ) {
                    GlassIconButton(Icons.Rounded.ArrowBack, stringResource(R.string.action_back), onClick = onBack)
                    Column {
                        Text(stringResource(R.string.shuffle_title), style = MaterialTheme.typography.headlineLarge, color = palette.primaryText)
                        Text(stringResource(R.string.shuffle_subtitle), style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                    }
                }
            }

            item {
                ShuffleModeCard(
                    title = stringResource(R.string.shuffle_mode_smart_title),
                    subtitle = stringResource(R.string.shuffle_mode_smart_desc),
                    selected = settings.shuffleMode == ShuffleMode.SMART,
                    onClick = { onSelectMode(ShuffleMode.SMART) }
                )
            }
            item {
                ShuffleModeCard(
                    title = stringResource(R.string.shuffle_mode_pure_title),
                    subtitle = stringResource(R.string.shuffle_mode_pure_desc),
                    selected = settings.shuffleMode == ShuffleMode.PURE,
                    onClick = { onSelectMode(ShuffleMode.PURE) }
                )
            }
            item {
                ShuffleModeCard(
                    title = stringResource(R.string.shuffle_mode_discovery_title),
                    subtitle = stringResource(R.string.shuffle_mode_discovery_desc),
                    selected = settings.shuffleMode == ShuffleMode.DISCOVERY,
                    onClick = { onSelectMode(ShuffleMode.DISCOVERY) }
                )
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)) {
                        Text(stringResource(R.string.shuffle_tuning_title), style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(stringResource(R.string.shuffle_avoid_recent), style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
                                Text(stringResource(R.string.shuffle_hours_value, settings.avoidRecentHours), style = GungunMonoStyle, color = palette.accent)
                            }
                            Slider(
                                value = settings.avoidRecentHours.toFloat(),
                                onValueChange = { onSetAvoidRecentHours(it.toInt()) },
                                valueRange = 1f..72f,
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.accent,
                                    activeTrackColor = palette.accent
                                )
                            )
                        }
                        SettingSwitchRow(stringResource(R.string.shuffle_artist_spacing), settings.artistSpacingEnabled, onSetArtistSpacing)
                        SettingSwitchRow(stringResource(R.string.shuffle_favorite_boost), settings.favoriteBoostEnabled, onSetFavoriteBoost)
                        SettingSwitchRow(stringResource(R.string.shuffle_skip_penalty), settings.skipPenaltyEnabled, onSetSkipPenalty)
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(GungunSpacing.xs))
                GlassButton(
                    text = stringResource(R.string.shuffle_apply_queue),
                    icon = Icons.Rounded.AutoAwesome,
                    primary = true,
                    onClick = {
                        onApplyToQueue(settings.shuffleMode)
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ShuffleModeCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = GungunTheme.palette
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = selected,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = GungunSpacing.sm)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) palette.accent else palette.primaryText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
            }
            if (selected) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = stringResource(R.string.label_selected), tint = palette.accent)
            }
        }
    }
}

@Composable
fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = GungunTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.primaryText,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
