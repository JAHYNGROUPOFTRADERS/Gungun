package com.gungun.music.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import com.gungun.music.R
import com.gungun.music.data.extension.ExtensionPreview
import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.domain.model.SourceCollection
import com.gungun.music.domain.model.Track
import com.gungun.music.ui.GungunViewModel
import com.gungun.music.ui.OnlineUiState
import com.gungun.music.ui.components.AlbumArtwork
import com.gungun.music.ui.components.EchoWebViewLoginDialog
import com.gungun.music.ui.components.EmptyState
import com.gungun.music.ui.components.ErrorState
import com.gungun.music.ui.components.GlassButton
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.GlassIconButton
import com.gungun.music.ui.components.LoadingState
import com.gungun.music.ui.components.SectionHeader
import com.gungun.music.ui.components.SongListItem
import com.gungun.music.ui.theme.GungunMonoStyle
import com.gungun.music.ui.theme.GungunRadii
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme
import dev.brahmkshatriya.echo.common.helpers.WebViewRequest
import dev.brahmkshatriya.echo.common.models.User

private enum class YtFilterChip(val labelRes: Int) {
    ALL(R.string.explore_chip_all),
    PLAYLISTS(R.string.explore_chip_library),
    TRENDING(R.string.explore_chip_trending),
    HISTORY(R.string.explore_chip_history)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    onlineState: OnlineUiState,
    playback: PlaybackState,
    recentlyPlayed: List<Track>,
    mostPlayed: List<Track>,
    favoriteIds: Set<String>,
    onRetryTrending: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onInstallExtension: (Uri) -> Unit,
    onSelectSource: (String) -> Unit,
    onGetLoginRequest: (String) -> WebViewRequest<List<User>>?,
    onCompleteLogin: (String, User) -> Unit,
    onSignOutSource: (String) -> Unit,
    onOpenCollection: (SourceCollection) -> Unit,
    onCloseCollection: () -> Unit,
    onDismissMessage: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 160.dp),
    onConfirmExtensionInstall: (() -> Unit)? = null,
    onCancelExtensionInstall: (() -> Unit)? = null
) {
    val palette = GungunTheme.palette
    val context = LocalContext.current
    val activityVm = remember(context) {
        (context as? ViewModelStoreOwner)?.let {
            runCatching { ViewModelProvider(it)[GungunViewModel::class.java] }.getOrNull()
        }
    }
    val hasSources = onlineState.extensions.isNotEmpty()
    val activeSource = onlineState.extensions.firstOrNull { it.id == onlineState.activeSourceId }
        ?: onlineState.extensions.firstOrNull()
    val isYouTubeMode = false

    var showMenu by remember { mutableStateOf(false) }
    var showManageDialog by remember { mutableStateOf(false) }
    var ytFilter by remember { mutableStateOf(YtFilterChip.ALL) }
    var loginRequest by remember { mutableStateOf<Pair<String, WebViewRequest<List<User>>>?>(null) }
    var loginError by remember { mutableStateOf<String?>(null) }

    val installLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onInstallExtension(uri)
    }

    // Explicit user consent dialog shown before ANY user-provided extension code is loaded.
    onlineState.pendingExtensionConsent?.let { preview ->
        ExtensionInstallConsentDialog(
            preview = preview,
            onConfirm = {
                if (onConfirmExtensionInstall != null) onConfirmExtensionInstall()
                else activityVm?.confirmExtensionInstall()
            },
            onCancel = {
                if (onCancelExtensionInstall != null) onCancelExtensionInstall()
                else activityVm?.cancelExtensionInstall()
            }
        )
    }

    // WebView login dialog for sources implementing LoginClient.WebView.
    loginRequest?.let { (sourceId, req) ->
        val label = onlineState.extensions.firstOrNull { it.id == sourceId }?.name
            ?: stringResource(R.string.account_title)
        EchoWebViewLoginDialog(
            title = stringResource(R.string.explore_sign_in_to, label),
            request = req,
            onSuccess = { user ->
                loginRequest = null
                onCompleteLogin(sourceId, user)
            },
            onDismiss = { loginRequest = null },
            onError = { msg ->
                loginRequest = null
                loginError = msg
            }
        )
    }

    loginError?.let { msg ->
        AlertDialog(
            onDismissRequest = { loginError = null },
            containerColor = palette.surfaceHigh,
            title = { Text(stringResource(R.string.explore_sign_in_issue), color = palette.primaryText) },
            text = { Text(msg, color = palette.secondaryText) },
            confirmButton = {
                TextButton(onClick = { loginError = null }) {
                    Text(stringResource(R.string.action_ok), color = palette.accent)
                }
            }
        )
    }

    // Playlist / Album detail bottom sheet when tapping a collection card.
    onlineState.selectedCollection?.let { col ->
        ModalBottomSheet(
            onDismissRequest = onCloseCollection,
            containerColor = palette.surfaceCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = GungunSpacing.lg)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumArtwork(
                        artworkUri = col.artworkUri,
                        contentDescription = col.title,
                        modifier = Modifier.size(64.dp),
                        cornerRadius = GungunRadii.md
                    )
                    Spacer(modifier = Modifier.width(GungunSpacing.sm))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = col.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        col.subtitle?.let { sub ->
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (onlineState.collectionTracks.isNotEmpty()) {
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
                            onClick = {
                                onPlayTracks(onlineState.collectionTracks, 0, false)
                                onCloseCollection()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        GlassButton(
                            text = stringResource(R.string.action_shuffle),
                            icon = Icons.Rounded.Shuffle,
                            onClick = {
                                onPlayTracks(onlineState.collectionTracks, 0, true)
                                onCloseCollection()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                when {
                    onlineState.isLoadingCollection -> LoadingState(stringResource(R.string.explore_loading_tracks))
                    onlineState.collectionTracks.isEmpty() -> EmptyState(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        title = stringResource(R.string.explore_no_tracks_loaded),
                        message = stringResource(R.string.explore_no_playable_items)
                    )
                    else -> LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        itemsIndexed(onlineState.collectionTracks, key = { _, t -> "col_${t.id}" }) { idx, track ->
                            SongListItem(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                isPlaying = playback.isPlaying,
                                isFavorite = track.id in favoriteIds,
                                onClick = { onPlayTracks(onlineState.collectionTracks, idx, false) },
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

    // Manage sources dialog — radio selection only (no Delete button).
    if (showManageDialog) {
        AlertDialog(
            onDismissRequest = { showManageDialog = false },
            containerColor = palette.surfaceHigh,
            title = {
                Text(
                    text = stringResource(R.string.explore_music_sources),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.primaryText
                )
            },
            text = {
                if (onlineState.extensions.isEmpty()) {
                    Text(
                        text = stringResource(R.string.explore_no_sources_dialog),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
                    ) {
                        items(onlineState.extensions, key = { "dlg_${it.id}" }) { ext ->
                            val selected = ext.id == activeSource?.id
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                elevated = selected,
                                contentPadding = PaddingValues(GungunSpacing.sm),
                                onClick = {
                                    onSelectSource(ext.id)
                                    showManageDialog = false
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = {
                                            onSelectSource(ext.id)
                                            showManageDialog = false
                                        },
                                        colors = RadioButtonDefaults.colors(
                                            selectedColor = palette.accent,
                                            unselectedColor = palette.secondaryText
                                        )
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ext.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (selected) palette.accent else palette.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        ext.description?.let { desc ->
                                            Text(
                                                text = desc,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.secondaryText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        val statusText = buildString {
                                            append(ext.version)
                                            if (ext.signedInUserName != null) {
                                                append(" · ")
                                                append(ext.signedInUserName)
                                            }
                                        }
                                        Text(
                                            text = statusText,
                                            style = GungunMonoStyle,
                                            color = palette.secondaryText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showManageDialog = false
                    installLauncher.launch(arrayOf("*/*"))
                }) {
                    Text(stringResource(R.string.action_add), color = palette.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showManageDialog = false }) {
                    Text(stringResource(R.string.action_close), color = palette.secondaryText)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(if (isYouTubeMode) R.string.explore_youtube_title else R.string.explore_title),
                        style = MaterialTheme.typography.displayLarge,
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeSource != null) {
                        val signInNotReadyMsg = stringResource(R.string.explore_sign_in_not_ready)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = activeSource.signedInUserName ?: activeSource.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                            if (activeSource.supportsSignIn && activeSource.signedInUserName == null) {
                                Text(
                                    text = stringResource(R.string.explore_sign_in_dot),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.primaryText,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(GungunRadii.pill))
                                        .background(palette.surfaceGlassElevated)
                                        .clickable {
                                            val req = onGetLoginRequest(activeSource.id)
                                            if (req != null) loginRequest = activeSource.id to req
                                            else loginError = signInNotReadyMsg
                                        }
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasSources) {
                        GlassIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            onClick = onRetryTrending
                        )
                        Spacer(modifier = Modifier.width(GungunSpacing.xs))
                    }
                    Box {
                        val signInNotReadyMenuMsg = stringResource(R.string.explore_sign_in_not_ready)
                        GlassIconButton(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.action_more_options),
                            onClick = { showMenu = true }
                        )
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.explore_manage_sources)) },
                                leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    showManageDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.explore_add_source)) },
                                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    installLauncher.launch(arrayOf("*/*"))
                                }
                            )
                            if (activeSource?.supportsSignIn == true) {
                                if (activeSource.signedInUserName == null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.explore_sign_in_to, activeSource.name)) },
                                        leadingIcon = { Icon(Icons.Rounded.AccountCircle, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            val req = onGetLoginRequest(activeSource.id)
                                            if (req != null) {
                                                loginRequest = activeSource.id to req
                                            } else {
                                                loginError = signInNotReadyMenuMsg
                                            }
                                        }
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_sign_out_user, activeSource.signedInUserName)) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            onSignOutSource(activeSource.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Status message card
        onlineState.message?.let { message ->
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = GungunSpacing.md),
                    elevated = true
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.primaryText,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissMessage) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_dismiss), tint = palette.secondaryText)
                        }
                    }
                }
            }
        }

        // Search field
        if (hasSources) {
            item {
                OutlinedTextField(
                    value = onlineState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            "Search ${activeSource?.name ?: "source"}",
                            color = palette.secondaryText
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent) },
                    trailingIcon = {
                        if (onlineState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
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
            }
        }

        // Active search results
        if (onlineState.searchQuery.isNotBlank()) {
            when {
                onlineState.isSearching -> item { LoadingState(stringResource(R.string.label_searching)) }
                onlineState.searchError != null -> item {
                    ErrorState(
                        title = stringResource(R.string.explore_search_unavailable),
                        message = onlineState.searchError,
                        icon = Icons.Rounded.WifiOff,
                        onRetry = { onSearchQueryChange(onlineState.searchQuery) }
                    )
                }
                onlineState.searchTracks.isEmpty() -> item {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = stringResource(R.string.explore_no_tracks_found),
                        message = stringResource(R.string.explore_no_results_for, onlineState.searchQuery)
                    )
                }
                else -> {
                    item { SectionHeader(title = stringResource(R.string.explore_results_count, onlineState.searchTracks.size)) }
                    itemsIndexed(onlineState.searchTracks, key = { _, t -> "st_${t.id}" }) { index, track ->
                        SongListItem(
                            track = track,
                            isCurrent = playback.currentTrack?.id == track.id,
                            isPlaying = playback.isPlaying,
                            isFavorite = track.id in favoriteIds,
                            onClick = { onPlayTracks(onlineState.searchTracks, index, false) },
                            onFavoriteClick = { onToggleFavorite(track.id) },
                            onAddToQueueClick = { onAddToQueue(track) },
                            onDownloadClick = { onDownloadTrack(track) },
                            onMoreClick = { onTrackMoreClick(track) }
                        )
                    }
                }
            }
            return@LazyColumn
        }

        if (!hasSources) {
            item {
                EmptyState(
                    icon = Icons.Rounded.MusicNote,
                    title = stringResource(R.string.explore_nothing_here_title),
                    message = stringResource(R.string.explore_nothing_here_message)
                )
            }
            return@LazyColumn
        }

        // ------------------------------------------------------------------
        // TWO DISTINCT DESIGNS BASED ON ACTIVE SOURCE
        // ------------------------------------------------------------------
        if (isYouTubeMode) {
            // === YOUTUBE MUSIC DESIGN (Built from scratch) ===
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = GungunSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
                ) {
                    items(YtFilterChip.entries) { chip ->
                        val selected = ytFilter == chip
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(GungunRadii.pill))
                                .background(if (selected) palette.accent else palette.surfaceGlassElevated)
                                .border(
                                    1.dp,
                                    if (selected) palette.accent else palette.glassBorder,
                                    RoundedCornerShape(GungunRadii.pill)
                                )
                                .clickable { ytFilter = chip }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = stringResource(chip.labelRes),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.onAccent else palette.primaryText
                            )
                        }
                    }
                }
            }

            if (activeSource?.supportsSignIn == true && activeSource.signedInUserName == null && ytFilter == YtFilterChip.ALL) {
                item {
                    val connectNotReadyMsg = stringResource(R.string.explore_sign_in_not_ready)
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = GungunSpacing.md),
                        elevated = true
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(34.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.explore_connect_youtube), style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                                Text(stringResource(R.string.explore_connect_youtube_desc), style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                            }
                            GlassButton(
                                text = stringResource(R.string.action_sign_in),
                                primary = true,
                                onClick = {
                                    val req = onGetLoginRequest(activeSource.id)
                                    if (req != null) loginRequest = activeSource.id to req
                                    else loginError = connectNotReadyMsg
                                }
                            )
                        }
                    }
                }
            }

            // Your Playlists & Library (from LibraryFeedClient when signed in)
            if (ytFilter == YtFilterChip.ALL || ytFilter == YtFilterChip.PLAYLISTS) {
                onlineState.libraryShelves.forEach { libShelf ->
                    if (libShelf.collections.isNotEmpty()) {
                        item { SectionHeader(title = libShelf.title.ifBlank { stringResource(R.string.explore_your_playlists) }) }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = GungunSpacing.md),
                                horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                            ) {
                                items(libShelf.collections, key = { "yt_lib_${libShelf.id}_${it.id}" }) { col ->
                                    CollectionSquareCard(
                                        collection = col,
                                        onClick = { onOpenCollection(col) }
                                    )
                                }
                            }
                        }
                    }
                    if (libShelf.tracks.isNotEmpty()) {
                        item { SectionHeader(title = libShelf.title.ifBlank { stringResource(R.string.explore_liked_saved) }) }
                        itemsIndexed(libShelf.tracks.take(8), key = { _, t -> "yt_libtr_${libShelf.id}_${t.id}" }) { idx, track ->
                            SongListItem(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                isPlaying = playback.isPlaying,
                                isFavorite = track.id in favoriteIds,
                                onClick = { onPlayTracks(libShelf.tracks, idx, false) },
                                onFavoriteClick = { onToggleFavorite(track.id) },
                                onAddToQueueClick = { onAddToQueue(track) },
                                onDownloadClick = { onDownloadTrack(track) },
                                onMoreClick = { onTrackMoreClick(track) }
                            )
                        }
                    }
                }
            }

            // Recently Played + Most Played
            if (ytFilter == YtFilterChip.ALL || ytFilter == YtFilterChip.HISTORY) {
                if (recentlyPlayed.isNotEmpty()) {
                    item { SectionHeader(title = stringResource(R.string.explore_recently_played)) }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = GungunSpacing.md),
                            horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                        ) {
                            itemsIndexed(recentlyPlayed.take(12), key = { _, t -> "yt_rp_${t.id}" }) { index, track ->
                                YouTubeSquareCard(
                                    track = track,
                                    isCurrent = playback.currentTrack?.id == track.id,
                                    onClick = { onPlayTracks(recentlyPlayed, index, false) }
                                )
                            }
                        }
                    }
                }

                if (mostPlayed.isNotEmpty()) {
                    item { SectionHeader(title = stringResource(R.string.explore_most_played)) }
                    itemsIndexed(mostPlayed.take(5), key = { _, t -> "yt_mp_${t.id}" }) { index, track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = GungunSpacing.md, end = GungunSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = GungunMonoStyle.copy(fontWeight = FontWeight.Bold),
                                color = palette.accent,
                                modifier = Modifier.width(22.dp)
                            )
                            SongListItem(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                isPlaying = playback.isPlaying,
                                isFavorite = track.id in favoriteIds,
                                onClick = { onPlayTracks(mostPlayed, index, false) },
                                onFavoriteClick = { onToggleFavorite(track.id) },
                                onAddToQueueClick = { onAddToQueue(track) },
                                onDownloadClick = { onDownloadTrack(track) },
                                onMoreClick = { onTrackMoreClick(track) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Home Shelves + Trending / Quick Picks
            if (ytFilter == YtFilterChip.ALL || ytFilter == YtFilterChip.TRENDING) {
                when {
                    onlineState.isLoadingTrending -> item { LoadingState(stringResource(R.string.explore_loading_youtube)) }
                    onlineState.trendingError != null -> item {
                        ErrorState(
                            title = stringResource(R.string.explore_could_not_load),
                            message = onlineState.trendingError,
                            icon = Icons.Rounded.WifiOff,
                            onRetry = onRetryTrending
                        )
                    }
                    onlineState.homeShelves.isEmpty() && onlineState.trendingTracks.isEmpty() -> item {
                        EmptyState(
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            title = stringResource(R.string.explore_no_picks_title),
                            message = stringResource(R.string.explore_no_picks_message)
                        )
                    }
                    onlineState.homeShelves.isNotEmpty() -> {
                        onlineState.homeShelves.forEach { shelf ->
                            if (shelf.collections.isNotEmpty()) {
                                item { SectionHeader(title = shelf.title) }
                                item {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = GungunSpacing.md),
                                        horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                                    ) {
                                        items(shelf.collections, key = { "yt_col_${shelf.id}_${it.id}" }) { col ->
                                            CollectionSquareCard(
                                                collection = col,
                                                onClick = { onOpenCollection(col) }
                                            )
                                        }
                                    }
                                }
                            }
                            if (shelf.tracks.isNotEmpty()) {
                                item {
                                    SectionHeader(
                                        title = shelf.title,
                                        actionLabel = stringResource(R.string.action_play_all),
                                        onActionClick = { onPlayTracks(shelf.tracks, 0, false) }
                                    )
                                }
                                itemsIndexed(shelf.tracks.take(10), key = { _, t -> "yt_sh_${shelf.id}_${t.id}" }) { idx, track ->
                                    SongListItem(
                                        track = track,
                                        isCurrent = playback.currentTrack?.id == track.id,
                                        isPlaying = playback.isPlaying,
                                        isFavorite = track.id in favoriteIds,
                                        onClick = { onPlayTracks(shelf.tracks, idx, false) },
                                        onFavoriteClick = { onToggleFavorite(track.id) },
                                        onAddToQueueClick = { onAddToQueue(track) },
                                        onDownloadClick = { onDownloadTrack(track) },
                                        onMoreClick = { onTrackMoreClick(track) }
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        item {
                            SectionHeader(
                                title = stringResource(R.string.explore_quick_picks),
                                actionLabel = stringResource(R.string.action_refresh),
                                onActionClick = onRetryTrending
                            )
                        }
                        itemsIndexed(onlineState.trendingTracks, key = { _, t -> "yt_qp_${t.id}" }) { index, track ->
                            SongListItem(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                isPlaying = playback.isPlaying,
                                isFavorite = track.id in favoriteIds,
                                onClick = { onPlayTracks(onlineState.trendingTracks, index, false) },
                                onFavoriteClick = { onToggleFavorite(track.id) },
                                onAddToQueueClick = { onAddToQueue(track) },
                                onDownloadClick = { onDownloadTrack(track) },
                                onMoreClick = { onTrackMoreClick(track) }
                            )
                        }
                    }
                }
            }
        } else {
            // === JIOSAAVN (DEFAULT) DESIGN ===
            if (recentlyPlayed.isNotEmpty()) {
                item { SectionHeader(title = stringResource(R.string.explore_recently_played)) }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = GungunSpacing.md),
                        horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                    ) {
                        itemsIndexed(recentlyPlayed.take(10), key = { _, t -> "sv_rp_${t.id}" }) { index, track ->
                            SaavnPillTrackCard(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                onClick = { onPlayTracks(recentlyPlayed, index, false) }
                            )
                        }
                    }
                }
            }

            when {
                onlineState.isLoadingTrending -> item { LoadingState(stringResource(R.string.explore_loading_jiosaavn)) }
                onlineState.trendingError != null -> item {
                    ErrorState(
                        title = stringResource(R.string.explore_could_not_load),
                        message = onlineState.trendingError,
                        icon = Icons.Rounded.WifiOff,
                        onRetry = onRetryTrending
                    )
                }
                onlineState.trendingTracks.isEmpty() && onlineState.homeShelves.isEmpty() -> item {
                    EmptyState(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        title = stringResource(R.string.explore_no_tracks_yet_title),
                        message = stringResource(R.string.explore_no_tracks_yet_message)
                    )
                }
                else -> {
                    // Featured Hero Spotlight Row
                    if (onlineState.trendingTracks.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = stringResource(R.string.explore_featured_spotlight),
                                actionLabel = stringResource(R.string.action_play_all),
                                onActionClick = { onPlayTracks(onlineState.trendingTracks, 0, false) }
                            )
                        }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = GungunSpacing.md),
                                horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                            ) {
                                itemsIndexed(onlineState.trendingTracks.take(8), key = { _, t -> "sv_hero_${t.id}" }) { index, track ->
                                    SaavnFeatureCard(
                                        track = track,
                                        isCurrent = playback.currentTrack?.id == track.id,
                                        onClick = { onPlayTracks(onlineState.trendingTracks, index, false) },
                                        onQueueClick = { onAddToQueue(track) },
                                        onDownloadClick = { onDownloadTrack(track) }
                                    )
                                }
                            }
                        }
                    }

                    // Collection shelves (Trending Playlists / Albums from Saavn)
                    onlineState.homeShelves.filter { it.collections.isNotEmpty() }.forEach { shelf ->
                        item { SectionHeader(title = shelf.title) }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = GungunSpacing.md),
                                horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                            ) {
                                items(shelf.collections, key = { "sv_col_${shelf.id}_${it.id}" }) { col ->
                                    CollectionSquareCard(
                                        collection = col,
                                        onClick = { onOpenCollection(col) }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = stringResource(R.string.explore_trending_songs),
                            actionLabel = stringResource(R.string.action_refresh),
                            onActionClick = onRetryTrending
                        )
                    }
                    itemsIndexed(onlineState.trendingTracks, key = { _, t -> "sv_tr_${t.id}" }) { index, track ->
                        SongListItem(
                            track = track,
                            isCurrent = playback.currentTrack?.id == track.id,
                            isPlaying = playback.isPlaying,
                            isFavorite = track.id in favoriteIds,
                            onClick = { onPlayTracks(onlineState.trendingTracks, index, false) },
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

@Composable
private fun SaavnFeatureCard(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onQueueClick: () -> Unit,
    onDownloadClick: () -> Unit
) {
    val palette = GungunTheme.palette
    GlassCard(
        modifier = Modifier.width(172.dp),
        elevated = isCurrent,
        contentPadding = PaddingValues(GungunSpacing.xs),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box {
                AlbumArtwork(
                    artworkUri = track.artworkUri,
                    contentDescription = track.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp),
                    cornerRadius = GungunRadii.sm
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .align(Alignment.BottomCenter)
                        .clip(RoundedCornerShape(bottomStart = GungunRadii.sm, bottomEnd = GungunRadii.sm))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onQueueClick,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = stringResource(R.string.action_add_to_queue),
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onDownloadClick,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = stringResource(R.string.action_download),
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) palette.accent else palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CollectionSquareCard(
    collection: SourceCollection,
    onClick: () -> Unit
) {
    val palette = GungunTheme.palette
    GlassCard(
        modifier = Modifier.width(142.dp),
        contentPadding = PaddingValues(GungunSpacing.xs),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AlbumArtwork(
                artworkUri = collection.artworkUri,
                contentDescription = collection.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp),
                cornerRadius = GungunRadii.sm
            )
            Text(
                text = collection.title,
                style = MaterialTheme.typography.labelLarge,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            collection.subtitle?.let { sub ->
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SaavnPillTrackCard(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val palette = GungunTheme.palette
    Row(
        modifier = Modifier
            .width(214.dp)
            .clip(RoundedCornerShape(GungunRadii.md))
            .background(if (isCurrent) palette.accent.copy(alpha = 0.14f) else palette.surfaceGlass)
            .border(
                1.dp,
                if (isCurrent) palette.accent.copy(alpha = 0.4f) else palette.glassBorder,
                RoundedCornerShape(GungunRadii.md)
            )
            .clickable(onClick = onClick)
            .padding(GungunSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArtwork(
            artworkUri = track.artworkUri,
            contentDescription = track.title,
            modifier = Modifier.size(44.dp),
            cornerRadius = GungunRadii.sm
        )
        Spacer(modifier = Modifier.width(GungunSpacing.xs))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.labelLarge,
                color = if (isCurrent) palette.accent else palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun YouTubeSquareCard(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val palette = GungunTheme.palette
    Column(
        modifier = Modifier
            .width(126.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AlbumArtwork(
            artworkUri = track.artworkUri,
            contentDescription = track.title,
            modifier = Modifier
                .size(126.dp)
                .clip(RoundedCornerShape(GungunRadii.sm)),
            cornerRadius = GungunRadii.sm
        )
        Text(
            text = track.title,
            style = MaterialTheme.typography.labelLarge,
            color = if (isCurrent) palette.accent else palette.primaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ExtensionInstallConsentDialog(
    preview: ExtensionPreview,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val palette = GungunTheme.palette
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = palette.surfaceHigh,
        title = {
            Text(
                text = "Review Extension Before Install",
                style = MaterialTheme.typography.titleLarge,
                color = palette.primaryText
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
            ) {
                item {
                    ConsentDetailRow(label = "Name", value = "${preview.name} (${preview.version})")
                    ConsentDetailRow(label = "Package ID", value = preview.id)
                    ConsentDetailRow(label = "Developer / Publisher", value = preview.developer ?: "Unknown / Not declared")
                    ConsentDetailRow(label = "File source", value = preview.sourceLabel)
                    ConsentDetailRow(label = "Verification status", value = preview.verificationStatus.label)
                    ConsentDetailRow(
                        label = "SHA-256 (file integrity only)",
                        value = preview.sha256.chunked(16).joinToString("\n"),
                        mono = true
                    )
                }
                item {
                    Text(
                        text = "Capabilities",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent,
                        modifier = Modifier.padding(top = GungunSpacing.xs)
                    )
                    preview.capabilities.forEach { cap ->
                        Text(
                            text = "• $cap",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText
                        )
                    }
                }
                item {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = GungunSpacing.xs),
                        elevated = true,
                        contentPadding = PaddingValues(GungunSpacing.sm)
                    ) {
                        Text(
                            text = preview.securityWarning,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.primaryText
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Install Anyway", color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("Cancel", color = palette.secondaryText)
            }
        }
    )
}

@Composable
private fun ConsentDetailRow(
    label: String,
    value: String,
    mono: Boolean = false
) {
    val palette = GungunTheme.palette
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.secondaryText
        )
        Text(
            text = value,
            style = if (mono) GungunMonoStyle else MaterialTheme.typography.bodyMedium,
            color = palette.primaryText
        )
    }
}
