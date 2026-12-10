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
data class FolioSemanticColors(
    val accentRed: Color,
    val accentRedSoft: Color,
    val positiveGreen: Color,
    val positiveGreenSoft: Color,
    val warningAmber: Color,
    val warningAmberSoft: Color,
    val hairlineRule: Color,
    val ledgerTint: Color
)

private val LightFolioSemantic = FolioSemanticColors(
    accentRed = SignalVermilion,
    accentRedSoft = SignalVermilionSoft,
    positiveGreen = MintLedger,
    positiveGreenSoft = MintLedgerSoft,
    warningAmber = AmberDraft,
    warningAmberSoft = AmberDraftSoft,
    hairlineRule = HairlineRule,
    ledgerTint = LedgerTint
)

private val DarkFolioSemantic = FolioSemanticColors(
    accentRed = SignalVermilionDark,
    accentRedSoft = SignalVermilionDarkSoft,
    positiveGreen = MintLedgerDark,
    positiveGreenSoft = MintLedgerDarkSoft,
    warningAmber = AmberDraftDark,
    warningAmberSoft = AmberDraftDarkSoft,
    hairlineRule = DraftingRule,
    ledgerTint = DraftingMuted
)

val LocalFolioColors = staticCompositionLocalOf { LightFolioSemantic }

private val LightColorScheme = lightColorScheme(
    primary = CarbonInk,
    onPrimary = ArchivalPaper,
    primaryContainer = LedgerTint,
    onPrimaryContainer = CarbonInk,
    secondary = SignalVermilion,
    onSecondary = CrispCardStock,
    secondaryContainer = SignalVermilionSoft,
    onSecondaryContainer = SignalVermilion,
    tertiary = MintLedger,
    onTertiary = CrispCardStock,
    tertiaryContainer = MintLedgerSoft,
    onTertiaryContainer = MintLedger,
    background = ArchivalPaper,
    onBackground = CarbonInk,
    surface = CrispCardStock,
    onSurface = CarbonInk,
    surfaceVariant = LedgerTint,
    onSurfaceVariant = GraphiteInk,
    outline = HairlineRule,
    outlineVariant = HairlineRule,
    error = SignalVermilion,
    onError = CrispCardStock,
    errorContainer = SignalVermilionSoft,
    onErrorContainer = SignalVermilion
)

private val DarkColorScheme = darkColorScheme(
    primary = BonePaper,
    onPrimary = DraftingCharcoal,
    primaryContainer = DraftingMuted,
    onPrimaryContainer = BonePaper,
    secondary = SignalVermilionDark,
    onSecondary = BonePaper,
    secondaryContainer = SignalVermilionDarkSoft,
    onSecondaryContainer = SignalVermilionDark,
    tertiary = MintLedgerDark,
    onTertiary = DraftingCharcoal,
    tertiaryContainer = MintLedgerDarkSoft,
    onTertiaryContainer = MintLedgerDark,
    background = DraftingCharcoal,
    onBackground = BonePaper,
    surface = DraftingCard,
    onSurface = BonePaper,
    surfaceVariant = DraftingMuted,
    onSurfaceVariant = WarmSlate,
    outline = DraftingRule,
    outlineVariant = DraftingRule,
    error = SignalVermilionDark,
    onError = BonePaper,
    errorContainer = SignalVermilionDarkSoft,
    onErrorContainer = SignalVermilionDark
)

@Composable
fun FolioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkFolioSemantic else LightFolioSemantic

    CompositionLocalProvider(LocalFolioColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FolioTypography,
            shapes = FolioShapes,
            content = content
        )
    }
}
