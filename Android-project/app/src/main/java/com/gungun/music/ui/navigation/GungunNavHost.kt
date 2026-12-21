package com.gungun.music.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.gungun.music.domain.model.AppSettings
import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.domain.model.PlaylistInfo
import com.gungun.music.domain.model.Track
import com.gungun.music.ui.GungunViewModel
import com.gungun.music.ui.OnlineUiState
import com.gungun.music.ui.components.GungunTab
import com.gungun.music.ui.screens.AccountScreen
import com.gungun.music.ui.screens.ExploreScreen
import com.gungun.music.ui.screens.PlaylistsScreen
import com.gungun.music.ui.screens.QueueScreen
import com.gungun.music.ui.screens.SearchScreen
import com.gungun.music.ui.screens.SettingsScreen
import com.gungun.music.ui.screens.SmartShuffleScreen

@Composable
fun GungunNavHost(
    navController: NavHostController,
    viewModel: GungunViewModel,
    settings: AppSettings,
    playback: PlaybackState,
    allTracks: List<Track>,
    recentlyPlayed: List<Track>,
    mostPlayed: List<Track>,
    favoriteIds: Set<String>,
    playlists: List<PlaylistInfo>,
    totalSizeBytes: Long,
    onlineState: OnlineUiState,
    hasAudioPermission: Boolean,
    contentBottomPadding: Dp,
    onRequestPermissions: () -> Unit,
    onOpenTrackMenu: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = GungunTab.EXPLORE.route,
        modifier = modifier.fillMaxSize()
    ) {
        composable(GungunTab.EXPLORE.route) {
            ExploreScreen(
                onlineState = onlineState,
                playback = playback,
                recentlyPlayed = recentlyPlayed,
                mostPlayed = mostPlayed,
                favoriteIds = favoriteIds,
                onRetryTrending = viewModel::loadOnlineDiscovery,
                onSearchQueryChange = viewModel::onOnlineSearchQueryChange,
                onPlayTracks = viewModel::playTracks,
                onAddToQueue = viewModel::addToQueue,
                onDownloadTrack = viewModel::downloadTrack,
                onTrackMoreClick = onOpenTrackMenu,
                onToggleFavorite = viewModel::toggleFavorite,
                onInstallExtension = viewModel::installExtension,
                onSelectSource = viewModel::selectSource,
                onGetLoginRequest = viewModel::getWebViewLoginRequest,
                onCompleteLogin = viewModel::completeSourceLogin,
                onSignOutSource = viewModel::signOutSource,
                onOpenCollection = viewModel::openCollection,
                onCloseCollection = viewModel::closeCollection,
                onDismissMessage = viewModel::dismissOnlineMessage,
                contentPadding = PaddingValues(bottom = contentBottomPadding)
            )
        }
        composable(GungunTab.SEARCH.route) {
            SearchScreen(
                allTracks = allTracks,
                onlineState = onlineState,
                recentSearches = settings.recentSearches,
                favoriteIds = favoriteIds,
                playback = playback,
                onOnlineSearchQueryChange = viewModel::onOnlineSearchQueryChange,
                onPlayTracks = viewModel::playTracks,
                onToggleFavorite = viewModel::toggleFavorite,
                onAddRecentSearch = viewModel::addRecentSearch,
                onClearRecentSearches = viewModel::clearRecentSearches,
                onAddToQueue = viewModel::addToQueue,
                onDownloadTrack = viewModel::downloadTrack,
                onTrackMoreClick = onOpenTrackMenu,
                contentPadding = PaddingValues(bottom = contentBottomPadding)
            )
        }
        composable(GungunTab.SETTINGS.route) {
            SettingsScreen(
                settings = settings,
                trackCount = allTracks.size,
                totalSizeBytes = totalSizeBytes,
                isCrashEndpointConfigured = viewModel.isCrashEndpointConfigured,
                onSetThemeMode = viewModel::setThemeMode,
                onSetAccentPreset = viewModel::setAccentPreset,
                onSetAppLanguage = viewModel::setAppLanguage,
                onSetGlassIntensity = viewModel::setGlassIntensity,
                onSetReducedMotion = viewModel::setReducedMotion,
                onSetDynamicAlbumTint = viewModel::setDynamicAlbumTint,
                onSetGaplessPlayback = viewModel::setGaplessPlayback,
                onSetCrashReportingEnabled = viewModel::setCrashReportingEnabled,
                onScanLibrary = {
                    if (hasAudioPermission) viewModel.scanLocalMusic() else onRequestPermissions()
                },
                onClearHistory = viewModel::clearListeningHistory,
                onOpenSmartShuffle = { navController.navigate(GungunRoutes.SMART_SHUFFLE) },
                contentPadding = PaddingValues(bottom = contentBottomPadding)
            )
        }
        composable(GungunTab.ACCOUNT.route) {
            AccountScreen(
                settings = settings,
                onSaveProfile = viewModel::saveProfile,
                contentPadding = PaddingValues(bottom = contentBottomPadding)
            )
        }
        composable(GungunRoutes.PLAYLISTS) {
            PlaylistsScreen(
                playlists = playlists,
                favoriteIds = favoriteIds,
                playback = playback,
                observeTracks = viewModel::observeTracksForPlaylist,
                onBack = { navController.popBackStack() },
                onCreatePlaylist = viewModel::createPlaylist,
                onDeletePlaylist = viewModel::deletePlaylist,
                onRemoveTrack = viewModel::removeTrackFromPlaylist,
                onPlayTracks = viewModel::playTracks,
                onToggleFavorite = viewModel::toggleFavorite
            )
        }
        composable(GungunRoutes.QUEUE) {
            QueueScreen(
                playback = playback,
                onBack = { navController.popBackStack() },
                onSkipToIndex = viewModel::skipToQueueIndex,
                onMoveItem = viewModel::moveQueueItem,
                onRemoveItem = viewModel::removeFromQueue,
                onClearQueue = viewModel::clearQueue,
                onShuffleQueue = viewModel::shuffleQueueNow,
                onOpenSmartShuffle = { navController.navigate(GungunRoutes.SMART_SHUFFLE) }
            )
        }
        composable(GungunRoutes.SMART_SHUFFLE) {
            SmartShuffleScreen(
                settings = settings,
                onBack = { navController.popBackStack() },
                onSelectMode = viewModel::applyShuffleMode,
                onSetAvoidRecentHours = viewModel::setAvoidRecentHours,
                onSetArtistSpacing = viewModel::setArtistSpacing,
                onSetFavoriteBoost = viewModel::setFavoriteBoost,
                onSetSkipPenalty = viewModel::setSkipPenalty,
                onApplyToQueue = viewModel::applyShuffleMode
            )
        }
    }
}
