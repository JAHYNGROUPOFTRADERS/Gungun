package com.gungun.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class GungunThemeMode { SYSTEM, DARK, LIGHT }

enum class GungunGlassStyle { FROSTED, CLEAR }

enum class GungunAccentPreset(
    val displayName: String,
    val darkColor: Color,
    val lightColor: Color,
    val darkContainer: Color,
    val lightContainer: Color
) {
    CHAMPAGNE(
        displayName = "Champagne",
        darkColor = Color(0xFFD8B77A),
        lightColor = Color(0xFF8A6A2E),
        darkContainer = Color(0xFF412D00),
        lightContainer = Color(0xFFF3E6CE)
    ),
    COPPER(
        displayName = "Copper",
        darkColor = Color(0xFFC88A70),
        lightColor = Color(0xFF8E4E34),
        darkContainer = Color(0xFF412116),
        lightContainer = Color(0xFFF6E0D7)
    ),
    SAGE(
        displayName = "Sage",
        darkColor = Color(0xFF7FA896),
        lightColor = Color(0xFF3E6857),
        darkContainer = Color(0xFF19352B),
        lightContainer = Color(0xFFDCECE4)
    ),
    SAPPHIRE(
        displayName = "Sapphire",
        darkColor = Color(0xFF7E97B8),
        lightColor = Color(0xFF3D597A),
        darkContainer = Color(0xFF1C2D42),
        lightContainer = Color(0xFFDCE6F2)
    ),
    ROSE(
        displayName = "Rose",
        darkColor = Color(0xFFD99AA6),
        lightColor = Color(0xFF9C4B5B),
        darkContainer = Color(0xFF421F27),
        lightContainer = Color(0xFFF7E0E4)
    ),
    AMETHYST(
        displayName = "Amethyst",
        darkColor = Color(0xFFA993D8),
        lightColor = Color(0xFF604A99),
        darkContainer = Color(0xFF2B2145),
        lightContainer = Color(0xFFE9E2F8)
    ),
    EMBER(
        displayName = "Ember",
        darkColor = Color(0xFFE08B6F),
        lightColor = Color(0xFFA64A2C),
        darkContainer = Color(0xFF452014),
        lightContainer = Color(0xFFF9E2DA)
    )
}

@Immutable
data class GungunPalette(
    val isDark: Boolean,
    val background: Color,
    val backgroundSecondary: Color,
    val surfaceGlass: Color,
    val surfaceGlassElevated: Color,
    val surfaceCard: Color,
    val surfaceHigh: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val glassBorder: Color,
    val glassBorderStrong: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color,
    val divider: Color,
    val error: Color,
    val success: Color,
    val warning: Color
)

object GungunSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val minTouch = 48.dp
}

object GungunRadii {
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val pill = 999.dp
}

private fun darkPalette(
    accent: GungunAccentPreset,
    glassIntensity: Float = 0.7f,
    glassStyle: GungunGlassStyle = GungunGlassStyle.FROSTED
): GungunPalette {
    val g = glassIntensity.coerceIn(0f, 1f)
    val isClear = glassStyle == GungunGlassStyle.CLEAR
    val orbSecondary = when (accent) {
        GungunAccentPreset.CHAMPAGNE -> Color(0xFF7B6BB0)
        GungunAccentPreset.COPPER -> Color(0xFF6B4C82)
        GungunAccentPreset.SAGE -> Color(0xFF476FA3)
        GungunAccentPreset.SAPPHIRE -> Color(0xFF8B72C7)
        GungunAccentPreset.ROSE -> Color(0xFF8167BD)
        GungunAccentPreset.AMETHYST -> Color(0xFF5D84D6)
        GungunAccentPreset.EMBER -> Color(0xFF8E519E)
    }
    return GungunPalette(
        isDark = true,
        background = if (isClear) Color(0xFF000000) else Color(0xFF08090C),
        backgroundSecondary = if (isClear) Color(0xFF07080B) else Color(0xFF111318),
        surfaceGlass = if (isClear) Color.White.copy(alpha = 0.018f + 0.050f * g) else Color.White.copy(alpha = 0.060f + 0.130f * g),
        surfaceGlassElevated = if (isClear) Color.White.copy(alpha = 0.040f + 0.075f * g) else Color.White.copy(alpha = 0.110f + 0.160f * g),
        surfaceCard = if (isClear) Color(0xFF0B0D12) else Color(0xFF14161D),
        surfaceHigh = if (isClear) Color(0xFF161926) else Color(0xFF1E2129),
        primaryText = Color(0xFFF6F4EF),
        secondaryText = if (isClear) Color(0xFFB7BAC6) else Color(0xFFA5A7B3),
        accent = accent.darkColor,
        onAccent = if (accent == GungunAccentPreset.AMETHYST || accent == GungunAccentPreset.SAPPHIRE) Color(0xFF141028) else Color(0xFF231700),
        accentContainer = accent.darkContainer,
        glassBorder = if (isClear) Color.White.copy(alpha = 0.16f + 0.24f * g) else Color.White.copy(alpha = 0.13f + 0.20f * g),
        glassBorderStrong = if (isClear) Color.White.copy(alpha = 0.30f + 0.32f * g) else Color.White.copy(alpha = 0.24f + 0.32f * g),
        orbPrimary = accent.darkColor,
        orbSecondary = orbSecondary,
        orbTertiary = Color(0xFF6F82E8),
        divider = if (isClear) Color.White.copy(alpha = 0.14f) else Color(0xFF2A2D38),
        error = Color(0xFFFF897D),
        success = Color(0xFF86D9B4),
        warning = Color(0xFFE4C284)
    )
}

private fun lightPalette(
    accent: GungunAccentPreset,
    glassIntensity: Float = 0.7f,
    glassStyle: GungunGlassStyle = GungunGlassStyle.FROSTED
): GungunPalette {
    val g = glassIntensity.coerceIn(0f, 1f)
    val isClear = glassStyle == GungunGlassStyle.CLEAR
    val orbPrimary = when (accent) {
        GungunAccentPreset.CHAMPAGNE -> Color(0xFFD8B77A)
        GungunAccentPreset.COPPER -> Color(0xFFD49A82)
        GungunAccentPreset.SAGE -> Color(0xFF85BFA8)
        GungunAccentPreset.SAPPHIRE -> Color(0xFF89ADE0)
        GungunAccentPreset.ROSE -> Color(0xFFE29FB8)
        GungunAccentPreset.AMETHYST -> Color(0xFFAC95F0)
        GungunAccentPreset.EMBER -> Color(0xFFEC9B7E)
    }
    val orbSecondary = when (accent) {
        GungunAccentPreset.CHAMPAGNE -> Color(0xFFABA0E0)
        GungunAccentPreset.AMETHYST -> Color(0xFF89B0FA)
        else -> Color(0xFFA8A0EC)
    }
    return GungunPalette(
        isDark = false,
        background = if (isClear) Color(0xFFFFFFFF) else Color(0xFFF7F5F0),
        backgroundSecondary = if (isClear) Color(0xFFF4F3FB) else Color(0xFFEFECE4),
        surfaceGlass = if (isClear) Color.White.copy(alpha = 0.08f + 0.14f * g) else Color.White.copy(alpha = 0.26f + 0.32f * g),
        surfaceGlassElevated = if (isClear) Color.White.copy(alpha = 0.16f + 0.22f * g) else Color.White.copy(alpha = 0.42f + 0.34f * g),
        surfaceCard = Color(0xFFFFFFFF),
        surfaceHigh = if (isClear) Color(0xFFF2F3FA) else Color(0xFFE8E4DA),
        primaryText = Color(0xFF15161A),
        secondaryText = if (isClear) Color(0xFF4F536E) else Color(0xFF5C5D66),
        accent = accent.lightColor,
        onAccent = Color(0xFFFFFFFF),
        accentContainer = accent.lightContainer,
        glassBorder = if (isClear) Color(0xFF141524).copy(alpha = 0.10f + 0.14f * g) else Color.White.copy(alpha = 0.42f + 0.34f * g),
        glassBorderStrong = if (isClear) Color(0xFF141524).copy(alpha = 0.18f + 0.22f * g) else Color.White.copy(alpha = 0.62f + 0.30f * g),
        orbPrimary = orbPrimary,
        orbSecondary = orbSecondary,
        orbTertiary = Color(0xFFD9B7E8),
        divider = if (isClear) Color(0xFF141524).copy(alpha = 0.10f) else Color(0xFFD8D3C8),
        error = Color(0xFFB3261E),
        success = Color(0xFF1F6E4E),
        warning = Color(0xFF8A5D12)
    )
}

// Editorial font families mapped cleanly until custom TTFs (Cormorant, Lato, Red Hat Mono) are bundled.
val GungunSerifFamily: FontFamily = FontFamily.Serif
val GungunSansFamily: FontFamily = FontFamily.SansSerif
val GungunMonoFamily: FontFamily = FontFamily.Monospace

val GungunMonoStyle = TextStyle(
    fontFamily = GungunMonoFamily,
    fontSize = 12.sp,
    fontWeight = FontWeight.Medium,
    lineHeight = 16.sp,
    fontFeatureSettings = "tnum"
)

private val GungunTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = GungunSerifFamily,
        fontSize = 36.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 40.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = GungunSerifFamily,
        fontSize = 28.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 33.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = GungunSansFamily,
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = GungunSansFamily,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = GungunSansFamily,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = GungunSansFamily,
        fontSize = 16.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = GungunSansFamily,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = GungunSansFamily,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = GungunSansFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = GungunSansFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

val LocalGungunPalette = staticCompositionLocalOf { darkPalette(GungunAccentPreset.CHAMPAGNE) }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalGlassIntensity = staticCompositionLocalOf { 0.7f }
val LocalGlassStyle = staticCompositionLocalOf { GungunGlassStyle.FROSTED }
val LocalGlassTexture = staticCompositionLocalOf { true }
val LocalSliderSections = staticCompositionLocalOf { true }

object GungunTheme {
    val palette: GungunPalette
        @Composable get() = LocalGungunPalette.current
    val reducedMotion: Boolean
        @Composable get() = LocalReducedMotion.current
    val glassIntensity: Float
        @Composable get() = LocalGlassIntensity.current
    val glassStyle: GungunGlassStyle
        @Composable get() = LocalGlassStyle.current
    val glassTexture: Boolean
        @Composable get() = LocalGlassTexture.current
    val sliderSections: Boolean
        @Composable get() = LocalSliderSections.current
}

@Composable
fun GungunLiquidGlassTheme(
    darkTheme: Boolean = true,
    accentPreset: GungunAccentPreset = GungunAccentPreset.CHAMPAGNE,
    reducedMotion: Boolean = false,
    glassIntensity: Float = 0.7f,
    glassStyle: GungunGlassStyle = GungunGlassStyle.FROSTED,
    glassTexture: Boolean = true,
    sliderSections: Boolean = true,
    content: @Composable () -> Unit
) {
    val clampedGlass = glassIntensity.coerceIn(0f, 1f)
    val palette = if (darkTheme) {
        darkPalette(accentPreset, clampedGlass, glassStyle)
    } else {
        lightPalette(accentPreset, clampedGlass, glassStyle)
    }
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentContainer,
            onPrimaryContainer = Color(0xFFFFDEA4),
            secondary = Color(0xFFD7C4A6),
            background = palette.background,
            onBackground = palette.primaryText,
            surface = palette.surfaceCard,
            onSurface = palette.primaryText,
            surfaceVariant = palette.surfaceHigh,
            onSurfaceVariant = palette.secondaryText,
            outline = Color(0xFF5E5E62),
            outlineVariant = palette.divider,
            error = palette.error
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentContainer,
            onPrimaryContainer = Color(0xFF332408),
            secondary = Color(0xFF6F5D42),
            background = palette.background,
            onBackground = palette.primaryText,
            surface = palette.surfaceCard,
            onSurface = palette.primaryText,
            surfaceVariant = palette.surfaceHigh,
            onSurfaceVariant = palette.secondaryText,
            outline = Color(0xFF8C8A85),
            outlineVariant = palette.divider,
            error = palette.error
        )
    }

    CompositionLocalProvider(
        LocalGungunPalette provides palette,
        LocalReducedMotion provides reducedMotion,
        LocalGlassIntensity provides clampedGlass,
        LocalGlassStyle provides glassStyle,
        LocalGlassTexture provides glassTexture,
        LocalSliderSections provides sliderSections
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GungunTypography,
            content = content
        )
    }
}
