package com.gungun.music.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gungun.music.domain.model.Track
import com.gungun.music.ui.components.GungunBackground
import com.gungun.music.ui.components.GungunBottomNavBar
import com.gungun.music.ui.components.GungunMiniPlayer
import com.gungun.music.ui.components.GungunTab
import com.gungun.music.ui.components.TrackActionsSheet
import com.gungun.music.ui.localization.withAppLanguage
import com.gungun.music.ui.navigation.GungunNavHost
import com.gungun.music.ui.navigation.GungunRoutes
import com.gungun.music.ui.screens.NowPlayingScreen
import com.gungun.music.ui.screens.OnboardingScreen
import com.gungun.music.ui.screens.SplashScreen
import com.gungun.music.ui.theme.GungunLiquidGlassTheme
import com.gungun.music.ui.theme.GungunThemeMode

@Composable
fun GungunAppRoot(viewModel: GungunViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val mostPlayed by viewModel.mostPlayed.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val totalSizeBytes by viewModel.totalSizeBytes.collectAsStateWithLifecycle()
    val onlineState by viewModel.onlineState.collectAsStateWithLifecycle()

    val darkTheme = when (settings.themeMode) {
        GungunThemeMode.SYSTEM -> isSystemInDarkTheme()
        GungunThemeMode.DARK -> true
        GungunThemeMode.LIGHT -> false
    }

    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, settings.appLanguage) {
        baseContext.withAppLanguage(settings.appLanguage)
    }

    val audioPermissionState = rememberAudioPermissionState(
        onGranted = viewModel::scanLocalMusic
    )

    CompositionLocalProvider(LocalContext provides localizedContext) {
        GungunLiquidGlassTheme(
            darkTheme = darkTheme,
            accentPreset = settings.accentPreset,
            reducedMotion = settings.reducedMotion,
            glassIntensity = settings.glassIntensity
        ) {
            var showSplash by rememberSaveable { mutableStateOf(true) }
            if (showSplash) {
                GungunBackground {
                    SplashScreen(
                        durationMs = 3200L,
                        onFinished = { showSplash = false }
                    )
                }
                return@GungunLiquidGlassTheme
            }

            if (!settingsLoaded) {
                GungunBackground { Box(modifier = Modifier.fillMaxSize()) }
                return@GungunLiquidGlassTheme
            }

            if (!settings.onboardingCompleted) {
                GungunBackground {
                    OnboardingScreen(
                        initialName = settings.userName,
                        onRequestPermissions = audioPermissionState.request,
                        onContinue = viewModel::completeOnboarding
                    )
                }
                return@GungunLiquidGlassTheme
            }

            val navController = rememberNavController()
            val backStack by navController.currentBackStackEntryAsState()
            val currentRoute = backStack?.destination?.route
            val isMainTab = GungunTab.entries.any { it.route == currentRoute }

            var showNowPlaying by remember { mutableStateOf(false) }
            var trackMenuTarget by remember { mutableStateOf<Track?>(null) }

            val contentBottomPadding = if (playback.currentTrack != null) 168.dp else 96.dp

            GungunBackground {
                Box(modifier = Modifier.fillMaxSize()) {
                    GungunNavHost(
                        navController = navController,
                        viewModel = viewModel,
                        settings = settings,
                        playback = playback,
                        allTracks = allTracks,
                        recentlyPlayed = recentlyPlayed,
                        mostPlayed = mostPlayed,
                        favoriteIds = favoriteIds,
                        playlists = playlists,
                        totalSizeBytes = totalSizeBytes,
                        onlineState = onlineState,
                        hasAudioPermission = audioPermissionState.hasPermission,
                        contentBottomPadding = contentBottomPadding,
                        onRequestPermissions = audioPermissionState.request,
                        onOpenTrackMenu = { trackMenuTarget = it }
                    )

                    if (isMainTab && !showNowPlaying) {
                        Column(modifier = Modifier.align(Alignment.BottomCenter)) {
                            if (playback.currentTrack != null) {
                                GungunMiniPlayer(
                                    playback = playback,
                                    onOpenPlayer = { showNowPlaying = true },
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onNext = viewModel::seekToNext
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            GungunBottomNavBar(
                                currentRoute = currentRoute,
                                onSelectTab = { tab ->
                                    navController.navigate(tab.route) {
                                        popUpTo(GungunTab.EXPLORE.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    }

                    if (showNowPlaying) {
                        NowPlayingScreen(
                            playback = playback,
                            isFavorite = playback.currentTrack?.id in favoriteIds,
                            onDismiss = { showNowPlaying = false },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onNext = viewModel::seekToNext,
                            onPrevious = viewModel::seekToPrevious,
                            onSeek = viewModel::seekTo,
                            onToggleShuffle = viewModel::toggleShuffleOnQueue,
                            onCycleRepeat = viewModel::cycleRepeatMode,
                            onToggleFavorite = {
                                playback.currentTrack?.id?.let(viewModel::toggleFavorite)
                            },
                            onOpenQueue = {
                                showNowPlaying = false
                                navController.navigate(GungunRoutes.QUEUE)
                            },
                            onOpenSmartShuffle = {
                                showNowPlaying = false
                                navController.navigate(GungunRoutes.SMART_SHUFFLE)
                            },
                            onDownloadCurrent = {
                                playback.currentTrack?.let(viewModel::downloadTrack)
                            },
                            onSetSleepTimer = viewModel::setSleepTimer,
                            onSetPlaybackSpeed = viewModel::setPlaybackSpeed
                        )
                    }
                }
            }

            trackMenuTarget?.let { track ->
                TrackActionsSheet(
                    track = track,
                    playlists = playlists,
                    onDismiss = { trackMenuTarget = null },
                    onDownload = viewModel::downloadTrack,
                    onPlayNext = viewModel::playNext,
                    onAddToQueue = viewModel::addToQueue,
                    onAddToPlaylist = viewModel::addTrackToPlaylist
                )
            }
        }
    }
}

private data class AudioPermissionState(
    val hasPermission: Boolean,
    val request: () -> Unit
)

@Composable
private fun rememberAudioPermissionState(
    onGranted: () -> Unit
): AudioPermissionState {
    val context = LocalContext.current
    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasAudioPermission = result[audioPermission] == true ||
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPermission) {
            onGranted()
        }
    }
    LaunchedEffect(hasAudioPermission) {
        if (hasAudioPermission) {
            onGranted()
        }
    }
    val request: () -> Unit = remember(launcher, audioPermission) {
        {
            val perms = buildList {
                add(audioPermission)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            launcher.launch(perms.toTypedArray())
        }
    }
    return AudioPermissionState(hasPermission = hasAudioPermission, request = request)
}
