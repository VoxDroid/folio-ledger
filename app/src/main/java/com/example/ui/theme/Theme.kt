package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class FolioExtendedColors(
    val forest: Color,
    val forestSoft: Color,
    val terracotta: Color,
    val terracottaSoft: Color,
    val ochre: Color,
    val ochreSoft: Color,
    val hairlineRule: Color,
    val ruleStrong: Color,
    val heroSurface: Color,
    val heroGlow: Color,
    val heroOnSurface: Color,
    val heroMuted: Color
)

private val LightFolioExtended = FolioExtendedColors(
    forest = AtelierForest,
    forestSoft = AtelierForestWash,
    terracotta = AtelierTerracotta,
    terracottaSoft = AtelierTerracottaWash,
    ochre = AtelierOchre,
    ochreSoft = AtelierOchreWash,
    hairlineRule = AtelierRule,
    ruleStrong = AtelierRuleStrong,
    heroSurface = AtelierForestDeep,
    heroGlow = AtelierForestGlow,
    heroOnSurface = Color(0xFFF6F2E8),
    heroMuted = Color(0xFFAEC2B7)
)

private val DarkFolioExtended = FolioExtendedColors(
    forest = AtelierDarkForest,
    forestSoft = AtelierDarkForestWash,
    terracotta = AtelierDarkTerracotta,
    terracottaSoft = AtelierDarkTerracottaWash,
    ochre = AtelierDarkOchre,
    ochreSoft = AtelierDarkOchreWash,
    hairlineRule = AtelierDarkRule,
    ruleStrong = AtelierDarkRuleStrong,
    heroSurface = AtelierDarkForestDeep,
    heroGlow = AtelierDarkForestGlow,
    heroOnSurface = Color(0xFFF2ECE0),
    heroMuted = Color(0xFF9EB5A9)
)

val LocalFolioColors = staticCompositionLocalOf { LightFolioExtended }

private val LightColorScheme = lightColorScheme(
    primary = AtelierInk,
    onPrimary = AtelierPaper,
    primaryContainer = AtelierLinen,
    onPrimaryContainer = AtelierInk,
    secondary = AtelierTerracotta,
    onSecondary = Color(0xFFFFFBF8),
    secondaryContainer = AtelierTerracottaWash,
    onSecondaryContainer = AtelierTerracotta,
    tertiary = AtelierForest,
    onTertiary = Color(0xFFF7FBF9),
    tertiaryContainer = AtelierForestWash,
    onTertiaryContainer = AtelierForest,
    background = AtelierPaper,
    onBackground = AtelierInk,
    surface = AtelierCard,
    onSurface = AtelierInk,
    surfaceVariant = AtelierLinen,
    onSurfaceVariant = AtelierMuted,
    outline = AtelierMuted,
    outlineVariant = AtelierRule,
    error = AtelierTerracotta,
    onError = Color(0xFFFFFBF8),
    errorContainer = AtelierTerracottaWash,
    onErrorContainer = AtelierTerracotta
)

private val DarkColorScheme = darkColorScheme(
    primary = AtelierDarkInk,
    onPrimary = AtelierDarkCanvas,
    primaryContainer = AtelierDarkRecess,
    onPrimaryContainer = AtelierDarkInk,
    secondary = AtelierDarkTerracotta,
    onSecondary = AtelierDarkCanvas,
    secondaryContainer = AtelierDarkTerracottaWash,
    onSecondaryContainer = AtelierDarkTerracotta,
    tertiary = AtelierDarkForest,
    onTertiary = AtelierDarkCanvas,
    tertiaryContainer = AtelierDarkForestWash,
    onTertiaryContainer = AtelierDarkForest,
    background = AtelierDarkCanvas,
    onBackground = AtelierDarkInk,
    surface = AtelierDarkCard,
    onSurface = AtelierDarkInk,
    surfaceVariant = AtelierDarkRecess,
    onSurfaceVariant = AtelierDarkMuted,
    outline = AtelierDarkMuted,
    outlineVariant = AtelierDarkRule,
    error = AtelierDarkTerracotta,
    onError = AtelierDarkCanvas,
    errorContainer = AtelierDarkTerracottaWash,
    onErrorContainer = AtelierDarkTerracotta
)

@Composable
fun FolioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkFolioExtended else LightFolioExtended

    CompositionLocalProvider(LocalFolioColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FolioTypography,
            shapes = FolioShapes,
            content = content
        )
    }
}
