package com.gungun.music.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gungun.music.GungunApplication
import com.gungun.music.data.extension.ExtensionManager
import com.gungun.music.data.extension.InstalledExtension
import com.gungun.music.data.extension.PendingExtensionInstall
import com.gungun.music.domain.model.SourceCollection
import com.gungun.music.domain.model.SourceShelf
import dev.brahmkshatriya.echo.common.helpers.WebViewRequest
import dev.brahmkshatriya.echo.common.models.User
import com.gungun.music.domain.model.AlbumInfo
import com.gungun.music.domain.model.AppSettings
import com.gungun.music.domain.model.ArtistInfo
import com.gungun.music.domain.model.FolderInfo
import com.gungun.music.domain.model.OnlineErrorKind
import com.gungun.music.domain.model.OnlineResult
import com.gungun.music.domain.model.PlaybackState
import com.gungun.music.domain.model.PlaylistInfo
import com.gungun.music.domain.model.ShuffleMode
import com.gungun.music.domain.model.Track
import com.gungun.music.domain.shuffle.ShuffleConfig
import com.gungun.music.ui.theme.GungunAccentPreset
import com.gungun.music.ui.theme.GungunGlassStyle
import com.gungun.music.ui.theme.GungunThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnlineUiState(
    val isLoadingTrending: Boolean = false,
    val trendingTracks: List<Track> = emptyList(),
    val homeShelves: List<SourceShelf> = emptyList(),
    val libraryShelves: List<SourceShelf> = emptyList(),
    val selectedCollection: SourceCollection? = null,
    val collectionTracks: List<Track> = emptyList(),
    val isLoadingCollection: Boolean = false,
    val trendingError: String? = null,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchTracks: List<Track> = emptyList(),
    val searchError: String? = null,
    val extensions: List<InstalledExtension> = emptyList(),
    val activeSourceId: String = ExtensionManager.DEFAULT_SOURCE_ID,
    val pendingInstall: PendingExtensionInstall? = null,
    val downloadAvailable: Boolean = false,
    val message: String? = null
)

data class SourceLoginRequest(
    val sourceId: String,
    val title: String,
    val request: WebViewRequest<List<User>>
)

class GungunViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as GungunApplication
    private val repository = app.libraryRepository
    private val extensionManager = app.extensionManager
    private val preferences = app.preferences
    private val playerManager = app.playerManager

    val settings: StateFlow<AppSettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = playerManager.state

    val allTracks: StateFlow<List<Track>> = repository.allTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyAdded: StateFlow<List<Track>> = repository.recentlyAdded
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyPlayed: StateFlow<List<Track>> = repository.recentlyPlayed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mostPlayed: StateFlow<List<Track>> = repository.mostPlayed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteIds: StateFlow<Set<String>> = repository.favoriteIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val favoriteTracks: StateFlow<List<Track>> = repository.favoriteTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistInfo>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totalSizeBytes: StateFlow<Long> = repository.totalSizeBytes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val albums: StateFlow<List<AlbumInfo>> = allTracks.map { tracks ->
        tracks.groupBy { it.album }
            .map { (name, items) ->
                AlbumInfo(
                    name = name,
                    artist = items.firstOrNull()?.artist ?: "Unknown Artist",
                    artworkUri = items.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
                    trackCount = items.size,
                    totalDurationMs = items.sumOf { it.durationMs }
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val artists: StateFlow<List<ArtistInfo>> = allTracks.map { tracks ->
        tracks.groupBy { it.artist }
            .map { (name, items) ->
                ArtistInfo(
                    name = name,
                    trackCount = items.size,
                    albumCount = items.map { it.album }.distinct().size,
                    artworkUri = items.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val folders: StateFlow<List<FolderInfo>> = allTracks.map { tracks ->
        tracks.groupBy { it.folderName }
            .map { (name, items) ->
                FolderInfo(
                    name = name,
                    trackCount = items.size,
                    totalSizeBytes = items.sumOf { it.sizeBytes }
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _onlineState = MutableStateFlow(OnlineUiState())
    val onlineState: StateFlow<OnlineUiState> = _onlineState.asStateFlow()

    private var onlineSearchJob: Job? = null
    private var pendingSpotifyLink: String? = null
    private var spotifyLoginPrompted = false

    private val _loginRequest = MutableStateFlow<SourceLoginRequest?>(null)
    val loginRequest: StateFlow<SourceLoginRequest?> = _loginRequest.asStateFlow()

    init {
        playerManager.connect()
        viewModelScope.launch {
            preferences.settingsFlow.collect { s ->
                val prevSource = _onlineState.value.activeSourceId
                _settingsLoaded.value = true
                if (s.activeSourceId != prevSource) {
                    _onlineState.update { it.copy(activeSourceId = s.activeSourceId) }
                    if (_onlineState.value.extensions.isNotEmpty()) {
                        loadOnlineDiscovery()
                        if (_onlineState.value.searchQuery.isNotBlank()) {
                            onOnlineSearchQueryChange(_onlineState.value.searchQuery)
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            var lastIds: Set<String> = emptySet()
            extensionManager.extensions.collect { installed ->
                val currentIds = installed.map { it.id }.toSet()
                val preferred = _onlineState.value.activeSourceId
                val resolvedActive = when {
                    preferred in currentIds -> preferred
                    ExtensionManager.DEFAULT_SOURCE_ID in currentIds -> ExtensionManager.DEFAULT_SOURCE_ID
                    installed.isNotEmpty() -> installed.first().id
                    else -> preferred
                }
                _onlineState.update {
                    it.copy(
                        extensions = installed,
                        activeSourceId = resolvedActive
                    )
                }
                if (currentIds != lastIds) {
                    lastIds = currentIds
                    if (currentIds.isNotEmpty()) {
                        loadOnlineDiscovery()
                    } else {
                        _onlineState.update {
                            it.copy(
                                isLoadingTrending = false,
                                trendingTracks = emptyList(),
                                trendingError = null
                            )
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            extensionManager.downloadReady.collect { ready ->
                _onlineState.update { it.copy(downloadAvailable = ready) }
            }
        }
        viewModelScope.launch {
            extensionManager.isInitialized.collect { ready ->
                if (ready && extensionManager.extensions.value.isNotEmpty() &&
                    _onlineState.value.trendingTracks.isEmpty() && !_onlineState.value.isLoadingTrending
                ) {
                    loadOnlineDiscovery()
                }
            }
        }
    }

    fun scanLocalMusic() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            try {
                repository.scanAndSyncLocalMusic()
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun loadOnlineDiscovery() {
        val activeId = _onlineState.value.activeSourceId
        val activeSource = extensionManager.extensions.value.firstOrNull { it.id == activeId }
            ?: _onlineState.value.extensions.firstOrNull { it.id == activeId }
        val spotifyNeedsLogin = activeId == ExtensionManager.SPOTIFY_SOURCE_ID &&
            activeSource?.supportsSignIn == true &&
            activeSource.signedInUserName.isNullOrBlank()
        if (spotifyNeedsLogin && !spotifyLoginPrompted) {
            spotifyLoginPrompted = requestSourceLogin(
                sourceId = ExtensionManager.SPOTIFY_SOURCE_ID,
                title = "Sign in to Spotify",
                message = "Sign in to Spotify to load your playlists and Recently Played."
            )
        }
        _onlineState.update {
            it.copy(
                isLoadingTrending = true,
                trendingError = null
            )
        }
        viewModelScope.launch {
            val shelves = extensionManager.getHomeShelves(activeId, limitPerShelf = 18)
            val libShelves = extensionManager.getLibraryShelves(activeId, limitPerShelf = 18)
            val shelfTracks = shelves.flatMap { it.tracks }.distinctBy { it.id }
            if (shelfTracks.isNotEmpty() || shelves.isNotEmpty()) {
                _onlineState.update {
                    it.copy(
                        trendingTracks = shelfTracks,
                        homeShelves = shelves,
                        libraryShelves = libShelves,
                        isLoadingTrending = false,
                        trendingError = null
                    )
                }
                return@launch
            }
            when (val res = extensionManager.getTrending(limit = 25, sourceId = activeId)) {
                is OnlineResult.Success -> _onlineState.update {
                    it.copy(
                        trendingTracks = res.data,
                        homeShelves = emptyList(),
                        libraryShelves = libShelves,
                        isLoadingTrending = false,
                        trendingError = null
                    )
                }
                is OnlineResult.Error -> {
                    val authProblem = spotifyNeedsLogin || res.kind == OnlineErrorKind.UNAUTHORIZED
                    if (authProblem) {
                        if (!spotifyLoginPrompted) {
                            spotifyLoginPrompted = requestSourceLogin(
                                sourceId = ExtensionManager.SPOTIFY_SOURCE_ID,
                                title = "Sign in to Spotify",
                                message = "Sign in to Spotify to load your playlists and Recently Played."
                            )
                        }
                        _onlineState.update {
                            it.copy(
                                trendingTracks = emptyList(),
                                homeShelves = emptyList(),
                                libraryShelves = libShelves,
                                isLoadingTrending = false,
                                trendingError = null
                            )
                        }
                    } else if (libShelves.isNotEmpty()) {
                        _onlineState.update {
                            it.copy(
                                trendingTracks = emptyList(),
                                homeShelves = emptyList(),
                                libraryShelves = libShelves,
                                isLoadingTrending = false,
                                trendingError = null
                            )
                        }
                    } else {
                        _onlineState.update {
                            it.copy(
                                trendingTracks = emptyList(),
                                homeShelves = emptyList(),
                                libraryShelves = libShelves,
                                isLoadingTrending = false,
                                trendingError = res.message
                            )
                        }
                    }
                }
            }
        }
    }

    fun openCollection(collection: SourceCollection) {
        _onlineState.update {
            it.copy(
                selectedCollection = collection,
                collectionTracks = emptyList(),
                isLoadingCollection = true
            )
        }
        viewModelScope.launch {
            when (val res = extensionManager.getCollectionTracks(collection)) {
                is OnlineResult.Success -> _onlineState.update {
                    it.copy(collectionTracks = res.data, isLoadingCollection = false)
                }
                is OnlineResult.Error -> _onlineState.update {
                    it.copy(isLoadingCollection = false, message = res.message)
                }
            }
        }
    }

    fun closeCollection() {
        _onlineState.update {
            it.copy(selectedCollection = null, collectionTracks = emptyList(), isLoadingCollection = false)
        }
    }

    fun onOnlineSearchQueryChange(query: String) {
        _onlineState.update { it.copy(searchQuery = query, searchError = null) }
        onlineSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _onlineState.update {
                it.copy(isSearching = false, searchTracks = emptyList(), searchError = null)
            }
            return
        }
        onlineSearchJob = viewModelScope.launch {
            delay(380L)
            _onlineState.update { it.copy(isSearching = true, searchError = null) }
            val activeId = _onlineState.value.activeSourceId
            when (val res = extensionManager.search(trimmed, limit = 25, sourceId = activeId)) {
                is OnlineResult.Success -> _onlineState.update {
                    it.copy(isSearching = false, searchTracks = res.data, searchError = null)
                }
                is OnlineResult.Error -> _onlineState.update {
                    it.copy(isSearching = false, searchTracks = emptyList(), searchError = res.message)
                }
            }
        }
    }

    fun installExtension(uri: Uri) {
        viewModelScope.launch {
            _onlineState.update { it.copy(message = "Inspecting package…") }
            extensionManager.inspectPackage(uri)
                .onSuccess { pending ->
                    _onlineState.update { it.copy(pendingInstall = pending, message = null) }
                }
                .onFailure { error ->
                    _onlineState.update {
                        it.copy(message = "Validation failed: ${error.message ?: "unknown error"}")
                    }
                }
        }
    }

    fun addSourceFromUrl(url: String) {
        viewModelScope.launch {
            _onlineState.update { it.copy(message = "Downloading source…") }
            extensionManager.downloadSourcePackage(url)
                .onSuccess { pending ->
                    _onlineState.update { it.copy(pendingInstall = pending, message = null) }
                }
                .onFailure { error ->
                    _onlineState.update {
                        it.copy(message = "Download failed: ${error.message ?: "unknown error"}")
                    }
                }
        }
    }

    fun confirmPendingInstall() {
        val pending = _onlineState.value.pendingInstall ?: return
        _onlineState.update { it.copy(pendingInstall = null, message = "Adding source…") }
        viewModelScope.launch {
            val pendingLink = pendingSpotifyLink
            extensionManager.installConfirmed(pending)
                .onSuccess {
                    _onlineState.update {
                        it.copy(
                            message = "Source added.",
                            searchTracks = emptyList(),
                            searchQuery = ""
                        )
                    }
                    if (pendingLink != null) {
                        pendingSpotifyLink = null
                        _onlineState.update { it.copy(message = "Opening Spotify link…") }
                        openSpotifyLinkNow(pendingLink)
                    } else {
                        loadOnlineDiscovery()
                    }
                }
                .onFailure { error ->
                    pendingSpotifyLink = null
                    _onlineState.update {
                        it.copy(message = "Install failed: ${error.message ?: "unknown error"}")
                    }
                }
        }
    }

    /** Opens a shared or clicked Spotify link inside Stealth with the Spotify source. */
    fun openSpotifyLink(link: String) {
        val trimmed = link.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _onlineState.update { it.copy(message = "Opening Spotify link…") }
            extensionManager.isInitialized.first { it }
            val hasSpotify = extensionManager.extensions.value.any { it.id == ExtensionManager.SPOTIFY_SOURCE_ID }
            if (!hasSpotify) {
                pendingSpotifyLink = trimmed
                _onlineState.update { it.copy(message = "Add the Spotify source to open this link.") }
                extensionManager.downloadSourcePackage(ExtensionManager.SPOTIFY_SOURCE_URL)
                    .onSuccess { pending ->
                        _onlineState.update { it.copy(pendingInstall = pending, message = null) }
                    }
                    .onFailure { error ->
                        pendingSpotifyLink = null
                        _onlineState.update {
                            it.copy(message = "Could not download the Spotify source: ${error.message ?: "unknown error"}")
                        }
                    }
                return@launch
            }
            val source = extensionManager.extensions.value.firstOrNull {
                it.id == ExtensionManager.SPOTIFY_SOURCE_ID
            }
            if (source?.supportsSignIn == true && source.signedInUserName.isNullOrBlank()) {
                pendingSpotifyLink = trimmed
                if (requestSourceLogin(
                        sourceId = ExtensionManager.SPOTIFY_SOURCE_ID,
                        title = "Sign in to Spotify",
                        message = "Sign in to Spotify to open this link."
                    )
                ) {
                    return@launch
                }
            }
            openSpotifyLinkNow(trimmed)
        }
    }

    private suspend fun openSpotifyLinkNow(link: String) {
        val sourceId = ExtensionManager.SPOTIFY_SOURCE_ID
        _onlineState.update {
            it.copy(
                activeSourceId = sourceId,
                trendingTracks = emptyList(),
                trendingError = null,
                searchTracks = emptyList(),
                searchError = null
            )
        }
        preferences.setActiveSourceId(sourceId)
        val source = extensionManager.extensions.value.firstOrNull { it.id == sourceId }
        if (source?.supportsSignIn == true && source.signedInUserName.isNullOrBlank()) {
            pendingSpotifyLink = link
            _onlineState.update { it.copy(message = "Sign in to Spotify to open this link.") }
            if (requestSourceLogin(
                    sourceId = sourceId,
                    title = "Sign in to Spotify",
                    message = "Sign in to Spotify to open this link."
                )
            ) {
                return
            }
        }
        when (val res = extensionManager.loadSourceLink(link, sourceId)) {
            is OnlineResult.Success -> {
                val content = res.data
                loadOnlineDiscovery()
                if (content.collection != null) {
                    _onlineState.update {
                        it.copy(
                            selectedCollection = content.collection,
                            collectionTracks = content.tracks,
                            isLoadingCollection = false,
                            message = null
                        )
                    }
                } else {
                    _onlineState.update {
                        it.copy(message = "Playing \"${content.title}\" from Spotify.")
                    }
                }
                playTracks(content.tracks, 0, false)
            }
            is OnlineResult.Error -> {
                if (res.kind == OnlineErrorKind.UNAUTHORIZED) {
                    pendingSpotifyLink = link
                    if (requestSourceLogin(
                            sourceId = sourceId,
                            title = "Sign in to Spotify",
                            message = "Sign in to Spotify to open this link."
                        )
                    ) {
                        return
                    }
                }
                _onlineState.update { it.copy(message = res.message) }
            }
        }
    }

    fun cancelPendingInstall() {
        val pending = _onlineState.value.pendingInstall ?: return
        extensionManager.discardStagedPackage(pending)
        _onlineState.update { it.copy(pendingInstall = null) }
    }

    fun removeExtension(id: String) {
        viewModelScope.launch {
            extensionManager.uninstall(id)
            _onlineState.update {
                it.copy(message = "Source removed.", searchTracks = emptyList(), searchQuery = "")
            }
            loadOnlineDiscovery()
        }
    }

    fun dismissOnlineMessage() {
        _onlineState.update { it.copy(message = null) }
    }

    fun currentShuffleConfig(): ShuffleConfig {
        val s = settings.value
        return ShuffleConfig(
            avoidRecentHours = s.avoidRecentHours,
            artistSpacingWeight = if (s.artistSpacingEnabled) 0.75 else 0.0,
            favoriteBoostWeight = if (s.favoriteBoostEnabled) 0.45 else 0.0,
            skipPenaltyWeight = if (s.skipPenaltyEnabled) 0.65 else 0.0
        )
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        playerManager.playTracks(
            tracks = tracks,
            startIndex = startIndex,
            shuffle = shuffle,
            shuffleMode = settings.value.shuffleMode,
            favoriteIds = favoriteIds.value,
            shuffleConfig = currentShuffleConfig()
        )
    }

    fun togglePlayPause() = playerManager.togglePlayPause()
    fun seekTo(positionMs: Long) = playerManager.seekTo(positionMs)
    fun seekToNext() = playerManager.seekToNext()
    fun seekToPrevious() = playerManager.seekToPrevious()
    fun skipToQueueIndex(index: Int) = playerManager.skipToQueueIndex(index)
    fun cycleRepeatMode() = playerManager.cycleRepeatMode()
    fun addToQueue(track: Track) {
        playerManager.addToQueue(track)
        _onlineState.update { it.copy(message = "Added \"${track.title}\" to queue.") }
    }

    fun playNext(track: Track) {
        playerManager.playNext(track)
        _onlineState.update { it.copy(message = "Playing \"${track.title}\" next.") }
    }

    fun shuffleQueueNow() {
        playerManager.applyShuffleMode(
            mode = settings.value.shuffleMode,
            favoriteIds = favoriteIds.value,
            config = currentShuffleConfig(),
            enableShuffle = true
        )
    }
    fun removeFromQueue(index: Int) = playerManager.removeFromQueue(index)
    fun moveQueueItem(from: Int, to: Int) = playerManager.moveQueueItem(from, to)
    fun clearQueue() = playerManager.clearQueue()

    fun toggleShuffleOnQueue() {
        val enabled = !playbackState.value.shuffleEnabled
        playerManager.applyShuffleMode(
            mode = settings.value.shuffleMode,
            favoriteIds = favoriteIds.value,
            config = currentShuffleConfig(),
            enableShuffle = enabled
        )
    }

    fun applyShuffleMode(mode: ShuffleMode) {
        viewModelScope.launch {
            preferences.setShuffleMode(mode)
            playerManager.applyShuffleMode(
                mode = mode,
                favoriteIds = favoriteIds.value,
                config = currentShuffleConfig(),
                enableShuffle = true
            )
        }
    }

    fun setSleepTimer(minutes: Int?) = playerManager.setSleepTimerMinutes(minutes)

    fun setPlaybackSpeed(speed: Float) {
        playerManager.setPlaybackSpeed(speed)
        viewModelScope.launch { preferences.setPlaybackSpeed(speed) }
    }

    fun toggleFavorite(trackId: String) {
        viewModelScope.launch { repository.toggleFavorite(trackId) }
    }

    fun observeTracksForPlaylist(playlistId: Long): Flow<List<Track>> =
        repository.observeTracksForPlaylist(playlistId)

    fun createPlaylist(name: String, description: String = "") {
        viewModelScope.launch { repository.createPlaylist(name, description) }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { repository.deletePlaylist(id) }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch { repository.addTrackToPlaylist(playlistId, trackId) }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch { repository.removeTrackFromPlaylist(playlistId, trackId) }
    }

    fun addRecentSearch(query: String) {
        viewModelScope.launch { preferences.addRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { preferences.clearRecentSearches() }
    }

    fun setThemeMode(mode: GungunThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setAccentPreset(preset: GungunAccentPreset) {
        viewModelScope.launch { preferences.setAccentPreset(preset) }
    }

    fun setGlassIntensity(intensity: Float) {
        viewModelScope.launch { preferences.setGlassIntensity(intensity) }
    }

    fun setGlassStyle(style: GungunGlassStyle) {
        viewModelScope.launch { preferences.setGlassStyle(style) }
    }

    fun saveProfile(name: String, age: String, bio: String) {
        viewModelScope.launch { preferences.saveProfile(name, age, bio) }
    }

    fun completeOnboarding(name: String) {
        viewModelScope.launch { preferences.completeOnboarding(name) }
    }

    fun selectSource(sourceId: String) {
        _onlineState.update {
            it.copy(
                activeSourceId = sourceId,
                trendingTracks = emptyList(),
                trendingError = null,
                searchTracks = emptyList(),
                searchError = null
            )
        }
        viewModelScope.launch {
            preferences.setActiveSourceId(sourceId)
            loadOnlineDiscovery()
            val q = _onlineState.value.searchQuery
            if (q.isNotBlank()) onOnlineSearchQueryChange(q)
        }
    }

    fun getWebViewLoginRequest(sourceId: String): WebViewRequest<List<User>>? =
        extensionManager.getWebViewLoginRequest(sourceId)

    fun requestSourceLogin(
        sourceId: String = ExtensionManager.SPOTIFY_SOURCE_ID,
        title: String = "Sign in",
        message: String? = null
    ): Boolean {
        val req = extensionManager.getWebViewLoginRequest(sourceId) ?: return false
        _loginRequest.value = SourceLoginRequest(sourceId, title, req)
        if (message != null) {
            _onlineState.update { it.copy(message = message) }
        }
        return true
    }

    fun dismissSourceLogin() {
        _loginRequest.value = null
        pendingSpotifyLink = null
        _onlineState.update { it.copy(message = null) }
    }

    fun reportSourceLoginError(sourceId: String, message: String) {
        _loginRequest.value = null
        pendingSpotifyLink = null
        _onlineState.update { it.copy(message = "Sign-in failed: $message") }
    }

    fun completeSourceLogin(sourceId: String, user: User) {
        viewModelScope.launch {
            _loginRequest.value = null
            val result = extensionManager.completeLogin(sourceId, user)
            if (result.isFailure) {
                pendingSpotifyLink = null
                _onlineState.update {
                    it.copy(message = "Sign-in failed: ${result.exceptionOrNull()?.message ?: "unknown error"}")
                }
                return@launch
            }
            _onlineState.update {
                it.copy(
                    extensions = extensionManager.extensions.value,
                    message = "Signed in as ${user.name.ifBlank { "account" }}."
                )
            }
            val pending = pendingSpotifyLink
            if (sourceId == ExtensionManager.SPOTIFY_SOURCE_ID && pending != null) {
                pendingSpotifyLink = null
                openSpotifyLinkNow(pending)
            } else if (_onlineState.value.activeSourceId == sourceId) {
                loadOnlineDiscovery()
            }
        }
    }

    fun signOutSource(sourceId: String) {
        viewModelScope.launch {
            extensionManager.signOut(sourceId)
            spotifyLoginPrompted = false
            _onlineState.update { it.copy(message = "Signed out.") }
            if (_onlineState.value.activeSourceId == sourceId) {
                loadOnlineDiscovery()
            }
        }
    }

    fun downloadTrack(track: Track) {
        if (!_onlineState.value.downloadAvailable) {
            _onlineState.update {
                it.copy(message = "Add the download source first to download songs.")
            }
            return
        }
        viewModelScope.launch {
            _onlineState.update { it.copy(message = "Downloading \"${track.title}\"…") }
            when (val res = extensionManager.downloadTrack(track)) {
                is OnlineResult.Success -> {
                    _onlineState.update { it.copy(message = res.data) }
                    repository.scanAndSyncLocalMusic()
                }
                is OnlineResult.Error -> {
                    _onlineState.update { it.copy(message = res.message) }
                }
            }
        }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { preferences.setReducedMotion(enabled) }
    }

    fun setGlassTexture(enabled: Boolean) {
        viewModelScope.launch { preferences.setGlassTexture(enabled) }
    }

    fun setSliderSections(enabled: Boolean) {
        viewModelScope.launch { preferences.setSliderSections(enabled) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { preferences.setKeepScreenOn(enabled) }
    }

    fun setDynamicAlbumTint(enabled: Boolean) {
        viewModelScope.launch { preferences.setDynamicAlbumTint(enabled) }
    }

    fun setAvoidRecentHours(hours: Int) {
        viewModelScope.launch { preferences.setAvoidRecentHours(hours) }
    }

    fun setArtistSpacing(enabled: Boolean) {
        viewModelScope.launch { preferences.setArtistSpacing(enabled) }
    }

    fun setFavoriteBoost(enabled: Boolean) {
        viewModelScope.launch { preferences.setFavoriteBoost(enabled) }
    }

    fun setSkipPenalty(enabled: Boolean) {
        viewModelScope.launch { preferences.setSkipPenalty(enabled) }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch { preferences.setGaplessPlayback(enabled) }
    }

    fun clearListeningHistory() {
        viewModelScope.launch { repository.clearListeningHistory() }
    }
}
