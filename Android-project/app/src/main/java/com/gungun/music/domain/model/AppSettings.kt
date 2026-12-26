package com.gungun.music.domain.model

import com.gungun.music.ui.theme.GungunAccentPreset
import com.gungun.music.ui.theme.GungunGlassStyle
import com.gungun.music.ui.theme.GungunThemeMode

// AppSettings stays in :app for now: it references Compose theme types.
// The platform-independent models live in :core (MusicModels.kt).
data class AppSettings(
    val themeMode: GungunThemeMode = GungunThemeMode.DARK,
    val accentPreset: GungunAccentPreset = GungunAccentPreset.CHAMPAGNE,
    val glassIntensity: Float = 0.7f,
    val glassStyle: GungunGlassStyle = GungunGlassStyle.FROSTED,
    val reducedMotion: Boolean = false,
    val glassTexture: Boolean = true,
    val sliderSections: Boolean = true,
    val keepScreenOn: Boolean = true,
    val dynamicAlbumTint: Boolean = true,
    val shuffleMode: ShuffleMode = ShuffleMode.SMART,
    val avoidRecentHours: Int = 24,
    val artistSpacingEnabled: Boolean = true,
    val favoriteBoostEnabled: Boolean = true,
    val skipPenaltyEnabled: Boolean = true,
    val gaplessPlayback: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val recentSearches: List<String> = emptyList(),
    val userName: String = "",
    val userAge: String = "",
    val userBio: String = "",
    val onboardingCompleted: Boolean = false,
    val activeSourceId: String = "saavn_music"
)
