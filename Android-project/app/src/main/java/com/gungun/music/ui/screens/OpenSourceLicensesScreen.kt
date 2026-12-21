package com.gungun.music.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gungun.music.R
import com.gungun.music.ui.components.EmptyState
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.GlassIconButton
import com.gungun.music.ui.licenses.DependencyDistribution
import com.gungun.music.ui.licenses.LicenseEntry
import com.gungun.music.ui.licenses.LicenseTexts
import com.gungun.music.ui.licenses.OpenSourceLicensesCatalog
import com.gungun.music.ui.theme.GungunMonoStyle
import com.gungun.music.ui.theme.GungunRadii
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme

@Composable
fun OpenSourceLicensesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = GungunTheme.palette
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }

    val filtered = remember(query) { OpenSourceLicensesCatalog.filter(query) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.licenses_back_cd),
                onClick = onBack
            )
            Spacer(modifier = Modifier.width(GungunSpacing.sm))
            Text(
                text = stringResource(R.string.licenses_screen_title),
                style = MaterialTheme.typography.headlineMedium,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text(
                    text = stringResource(R.string.licenses_search_placeholder),
                    color = palette.secondaryText
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.licenses_clear_search_cd),
                            tint = palette.secondaryText
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(GungunRadii.pill),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.glassBorderStrong,
                focusedContainerColor = palette.surfaceGlassElevated,
                unfocusedContainerColor = palette.surfaceGlass,
                focusedTextColor = palette.primaryText,
                unfocusedTextColor = palette.primaryText
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = GungunSpacing.md)
        )

        Spacer(modifier = Modifier.height(GungunSpacing.xs))

        Text(
            text = stringResource(R.string.licenses_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondaryText,
            modifier = Modifier.padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.xs)
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = GungunSpacing.md,
                end = GungunSpacing.md,
                top = GungunSpacing.xs,
                bottom = GungunSpacing.xl
            ),
            verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Policy,
                        title = stringResource(R.string.licenses_empty_title),
                        message = stringResource(R.string.licenses_empty_message)
                    )
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    LicenseEntryCard(
                        entry = entry,
                        expanded = expandedId == entry.id,
                        onToggleExpanded = {
                            expandedId = if (expandedId == entry.id) null else entry.id
                        },
                        onOpenUrl = { url ->
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                context.startActivity(intent)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LicenseEntryCard(
    entry: LicenseEntry,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val palette = GungunTheme.palette
    val licenseText = remember(entry.licenseTextKey) {
        LicenseTexts.resolve(entry.licenseTextKey)
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = entry.id == "echo-common-android"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText
                    )
                    Text(
                        text = entry.developer,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                }
                Spacer(modifier = Modifier.width(GungunSpacing.xs))
                Text(
                    text = entry.version,
                    style = GungunMonoStyle,
                    color = palette.accent
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(GungunSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(GungunRadii.pill))
                        .background(palette.surfaceGlassElevated)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = entry.licenseId,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primaryText
                    )
                }
                val distColor = when (entry.distribution) {
                    DependencyDistribution.REMOVED_EXTENSION -> palette.secondaryText
                    else -> palette.accent
                }
                Text(
                    text = entry.distribution.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = distColor
                )
            }

            Text(
                text = entry.licenseName,
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText
            )

            entry.notes?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.primaryText
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(GungunRadii.sm))
                        .clickable { onOpenUrl(entry.sourceUrl) }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = palette.accent
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.licenses_source_label),
                        style = MaterialTheme.typography.labelMedium.copy(
                            textDecoration = TextDecoration.Underline
                        ),
                        color = palette.accent
                    )
                }

                TextButton(onClick = onToggleExpanded) {
                    Text(
                        text = stringResource(
                            if (expanded) R.string.licenses_hide_text else R.string.licenses_view_text
                        ),
                        color = palette.accent
                    )
                }
            }

            if (expanded) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(GungunRadii.sm))
                        .background(palette.surfaceGlassElevated)
                        .padding(GungunSpacing.sm)
                ) {
                    Text(
                        text = licenseText,
                        style = GungunMonoStyle,
                        color = palette.secondaryText
                    )
                }
            }
        }
    }
}
