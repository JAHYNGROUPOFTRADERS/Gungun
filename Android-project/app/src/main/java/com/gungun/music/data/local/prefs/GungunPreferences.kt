package com.gungun.music.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gungun.music.domain.model.AppSettings
import com.gungun.music.domain.model.ShuffleMode
import com.gungun.music.ui.theme.GungunAccentPreset
import com.gungun.music.ui.theme.GungunGlassStyle
import com.gungun.music.ui.theme.GungunThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gungunDataStore: DataStore<Preferences> by preferencesDataStore(name = "gungun_prefs")

class GungunPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val GLASS_INTENSITY = floatPreferencesKey("glass_intensity")
        val GLASS_STYLE = stringPreferencesKey("glass_style")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val GLASS_TEXTURE = booleanPreferencesKey("glass_texture")
        val SLIDER_SECTIONS = booleanPreferencesKey("slider_sections")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val DYNAMIC_ALBUM_TINT = booleanPreferencesKey("dynamic_album_tint")
        val SHUFFLE_MODE = stringPreferencesKey("shuffle_mode")
        val AVOID_RECENT_HOURS = intPreferencesKey("avoid_recent_hours")
        val ARTIST_SPACING = booleanPreferencesKey("artist_spacing")
        val FAVORITE_BOOST = booleanPreferencesKey("favorite_boost")
        val SKIP_PENALTY = booleanPreferencesKey("skip_penalty")
        val GAPLESS = booleanPreferencesKey("gapless_playback")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val LAST_TRACK_ID = stringPreferencesKey("last_track_id")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_AGE = stringPreferencesKey("user_age")
        val USER_BIO = stringPreferencesKey("user_bio")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ACTIVE_SOURCE_ID = stringPreferencesKey("active_source_id")
    }

    val settingsFlow: Flow<AppSettings> = context.gungunDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { GungunThemeMode.valueOf(it) }.getOrNull() }
                ?: GungunThemeMode.DARK,
            accentPreset = prefs[Keys.ACCENT_PRESET]
                ?.let { runCatching { GungunAccentPreset.valueOf(it) }.getOrNull() }
                ?: GungunAccentPreset.CHAMPAGNE,
            glassIntensity = prefs[Keys.GLASS_INTENSITY]?.coerceIn(0f, 1f) ?: 0.7f,
            glassStyle = prefs[Keys.GLASS_STYLE]
                ?.let { runCatching { GungunGlassStyle.valueOf(it) }.getOrNull() }
                ?: GungunGlassStyle.FROSTED,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            glassTexture = prefs[Keys.GLASS_TEXTURE] ?: true,
            sliderSections = prefs[Keys.SLIDER_SECTIONS] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            dynamicAlbumTint = prefs[Keys.DYNAMIC_ALBUM_TINT] ?: true,
            shuffleMode = prefs[Keys.SHUFFLE_MODE]
                ?.let { runCatching { ShuffleMode.valueOf(it) }.getOrNull() }
                ?: ShuffleMode.SMART,
            avoidRecentHours = prefs[Keys.AVOID_RECENT_HOURS] ?: 24,
            artistSpacingEnabled = prefs[Keys.ARTIST_SPACING] ?: true,
            favoriteBoostEnabled = prefs[Keys.FAVORITE_BOOST] ?: true,
            skipPenaltyEnabled = prefs[Keys.SKIP_PENALTY] ?: true,
            gaplessPlayback = prefs[Keys.GAPLESS] ?: true,
            crossfadeSeconds = prefs[Keys.CROSSFADE_SECONDS] ?: 0,
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            recentSearches = prefs[Keys.RECENT_SEARCHES]
                ?.split("\u001F")
                ?.filter { it.isNotBlank() }
                ?: emptyList(),
            userName = prefs[Keys.USER_NAME] ?: "",
            userAge = prefs[Keys.USER_AGE] ?: "",
            userBio = prefs[Keys.USER_BIO] ?: "",
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            activeSourceId = prefs[Keys.ACTIVE_SOURCE_ID] ?: "saavn_music"
        )
    }

    suspend fun setThemeMode(mode: GungunThemeMode) {
        context.gungunDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPreset(preset: GungunAccentPreset) {
        context.gungunDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun setGlassIntensity(intensity: Float) {
        context.gungunDataStore.edit { it[Keys.GLASS_INTENSITY] = intensity.coerceIn(0f, 1f) }
    }

    suspend fun setGlassStyle(style: GungunGlassStyle) {
        context.gungunDataStore.edit { it[Keys.GLASS_STYLE] = style.name }
    }

    suspend fun saveProfile(name: String, age: String, bio: String) {
        context.gungunDataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = name.trim()
            prefs[Keys.USER_AGE] = age.trim()
            prefs[Keys.USER_BIO] = bio.trim()
        }
    }

    suspend fun completeOnboarding(name: String) {
        context.gungunDataStore.edit { prefs ->
            if (name.isNotBlank()) prefs[Keys.USER_NAME] = name.trim()
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun setActiveSourceId(sourceId: String) {
        context.gungunDataStore.edit { it[Keys.ACTIVE_SOURCE_ID] = sourceId }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.gungunDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setGlassTexture(enabled: Boolean) {
        context.gungunDataStore.edit { it[Keys.GLASS_TEXTURE] = enabled }
    }

    suspend fun setSliderSections(enabled: Boolean) {
        context.gungunDataStore.edit { it[Keys.SLIDER_SECTIONS] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.gungunDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setDynamicAlbumTint(enabled: Boolean) {
        context.gungunDataStore.edit { it[Keys.DYNAMIC_ALBUM_TINT] = enabled }
    }

    suspend fun setShuffleMode(mode: ShuffleMode) {
        context.gungunDataStore.edit { it[Keys.SHUFFLE_MODE] = mode.name }
    }

    suspend fun setAvoidRecentHours(hours: Int) {
        context.gungunDataStore.edit { it[Keys.AVOID_RECENT_HOURS] = hours.coerceIn(1, 168) }
    }

    suspend fun setArtistSpacing(enabled: Boolean) {
        context.gungunDataStore.edit { it[Keys.ARTIST_SPACING] = enabled }
    }

    suspend fun setFavoriteBoost(enabled: Boolean) {
        context.gungunDataStore.edit { it[Keys.FAVORITE_BOOST] = enabled }
    }

    suspend fun setSkipPenalty(enabled: Boolean) {
        context.gungunDataStore.edit { it[Keys.SKIP_PENALTY] = enabled }
    }

    suspend fun setGaplessPlayback(enabled: Boolean) {
        context.gungunDataStore.edit { it[Keys.GAPLESS] = enabled }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.gungunDataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 12) }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.gungunDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun addRecentSearch(query: String) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return
        context.gungunDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split("\u001F")
                ?.filter { it.isNotBlank() && !it.equals(cleaned, ignoreCase = true) }
                ?: emptyList()
            val updated = (listOf(cleaned) + current).take(10)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("\u001F")
        }
    }

    suspend fun clearRecentSearches() {
        context.gungunDataStore.edit { it.remove(Keys.RECENT_SEARCHES) }
    }

    suspend fun setLastTrackId(trackId: String?) {
        context.gungunDataStore.edit { prefs ->
            if (trackId == null) prefs.remove(Keys.LAST_TRACK_ID)
            else prefs[Keys.LAST_TRACK_ID] = trackId
        }
    }
}
