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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gungun.music.R
import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.domain.model.Track
import com.gungun.music.ui.OnlineUiState
import com.gungun.music.ui.components.EmptyState
import com.gungun.music.ui.components.GlassButton
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.LoadingState
import com.gungun.music.ui.components.SectionHeader
import com.gungun.music.ui.components.SongListItem
import com.gungun.music.ui.theme.GungunRadii
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme

@Composable
fun SearchScreen(
    allTracks: List<Track>,
    onlineState: OnlineUiState,
    recentSearches: List<String>,
    favoriteIds: Set<String>,
    playback: PlaybackState,
    onOnlineSearchQueryChange: (String) -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onAddToQueue: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 160.dp)
) {
    val palette = GungunTheme.palette
    var query by rememberSaveable { mutableStateOf("") }

    val localResults = remember(query, allTracks) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else allTracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q) ||
                it.folderName.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Text(
            text = stringResource(R.string.search_title),
            style = MaterialTheme.typography.displayLarge,
            color = palette.primaryText,
            modifier = Modifier.padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.sm)
        )

        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                onOnlineSearchQueryChange(it)
            },
            placeholder = { Text(stringResource(R.string.search_placeholder), color = palette.secondaryText) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = {
                        query = ""
                        onOnlineSearchQueryChange("")
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear), tint = palette.secondaryText)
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

        Spacer(modifier = Modifier.height(GungunSpacing.sm))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = contentPadding
        ) {
            if (query.isBlank()) {
                if (recentSearches.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.search_recent_title),
                            actionLabel = stringResource(R.string.action_clear),
                            onActionClick = onClearRecentSearches
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = GungunSpacing.md, vertical = GungunSpacing.xs),
                            horizontalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
                        ) {
                            items(recentSearches) { item ->
                                GlassCard(
                                    shape = RoundedCornerShape(GungunRadii.pill),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    onClick = {
                                        query = item
                                        onOnlineSearchQueryChange(item)
                                    }
                                ) {
                                    Text(item, style = MaterialTheme.typography.labelMedium, color = palette.primaryText)
                                }
                            }
                        }
                    }
                }
                if (allTracks.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.Search,
                            title = stringResource(R.string.search_empty_offline_title),
                            message = stringResource(R.string.search_empty_offline_message)
                        )
                    }
                } else {
                    item {
                        SectionHeader(title = stringResource(R.string.search_offline_header, allTracks.size))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.xs),
                            horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                        ) {
                            GlassButton(
                                text = stringResource(R.string.action_play_all),
                                icon = Icons.Rounded.PlayArrow,
                                primary = true,
                                onClick = { onPlayTracks(allTracks, 0, false) },
                                modifier = Modifier.weight(1f)
                            )
                            GlassButton(
                                text = stringResource(R.string.action_shuffle),
                                icon = Icons.Rounded.Shuffle,
                                onClick = { onPlayTracks(allTracks, 0, true) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    itemsIndexed(allTracks, key = { _, t -> "off_${t.id}" }) { index, track ->
                        SongListItem(
                            track = track,
                            isCurrent = playback.currentTrack?.id == track.id,
                            isPlaying = playback.isPlaying,
                            isFavorite = track.id in favoriteIds,
                            onClick = { onPlayTracks(allTracks, index, false) },
                            onFavoriteClick = { onToggleFavorite(track.id) },
                            onAddToQueueClick = { onAddToQueue(track) },
                            onMoreClick = { onTrackMoreClick(track) }
                        )
                    }
                }
            } else {
                // Local section
                if (localResults.isNotEmpty()) {
                    item { SectionHeader(title = stringResource(R.string.search_device_header, localResults.size)) }
                    itemsIndexed(localResults, key = { _, t -> "sr_${t.id}" }) { index, track ->
                        SongListItem(
                            track = track,
                            isCurrent = playback.currentTrack?.id == track.id,
                            isPlaying = playback.isPlaying,
                            isFavorite = track.id in favoriteIds,
                            onClick = {
                                onAddRecentSearch(query)
                                onPlayTracks(localResults, index, false)
                            },
                            onFavoriteClick = { onToggleFavorite(track.id) },
                            onAddToQueueClick = { onAddToQueue(track) },
                            onMoreClick = { onTrackMoreClick(track) }
                        )
                    }
                }

                // Online section
                item {
                    SectionHeader(title = stringResource(R.string.search_online_header))
                }
                when {
                    onlineState.extensions.isEmpty() -> item {
                        Text(
                            text = stringResource(R.string.search_no_online_source),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryText,
                            modifier = Modifier.padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.xs)
                        )
                    }
                    onlineState.isSearching -> item { LoadingState(stringResource(R.string.label_searching)) }
                    onlineState.searchError != null -> item {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = GungunSpacing.md)
                        ) {
                            Text(
                                text = onlineState.searchError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.secondaryText
                            )
                        }
                    }
                    onlineState.searchTracks.isEmpty() -> item {
                        Text(
                            text = stringResource(R.string.search_no_online_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryText,
                            modifier = Modifier.padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.xs)
                        )
                    }
                    else -> {
                        itemsIndexed(onlineState.searchTracks, key = { _, t -> "osr_${t.id}" }) { index, track ->
                            SongListItem(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                isPlaying = playback.isPlaying,
                                isFavorite = track.id in favoriteIds,
                                onClick = {
                                    onAddRecentSearch(query)
                                    onPlayTracks(onlineState.searchTracks, index, false)
                                },
                                onFavoriteClick = { onToggleFavorite(track.id) },
                                onAddToQueueClick = { onAddToQueue(track) },
                                onDownloadClick = { onDownloadTrack(track) },
                                onMoreClick = { onTrackMoreClick(track) }
                            )
                        }
                    }
                }
            }
        }
    }
}
