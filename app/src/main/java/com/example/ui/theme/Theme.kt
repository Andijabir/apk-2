package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LedgerSemanticColors(
    val silverBorder: Color,
    val silverCardMuted: Color,
    val profitInk: Color,
    val reinvestInk: Color,
    val warningYellow: Color,
    val warningYellowBg: Color,
    val onWarningYellowBg: Color,
    val chartGrid: Color,
    val chartRevenue: Color,
    val chartPutBack: Color,
    val chartCost: Color,
    val chartLoss: Color
)

val LocalLedgerColors = staticCompositionLocalOf {
    LedgerSemanticColors(
        silverBorder = HairlineSilver,
        silverCardMuted = SilverCardLow,
        profitInk = SlateTealProfit,
        reinvestInk = SilverReinvest,
        warningYellow = SignalYellow,
        warningYellowBg = SignalYellowContainer,
        onWarningYellowBg = OnSignalYellow,
        chartGrid = HairlineSilver,
        chartRevenue = GunmetalSlate,
        chartPutBack = SteelGray,
        chartCost = HairlineSilver,
        chartLoss = SignalYellow
    )
}

private val LightSilverScheme = lightColorScheme(
    primary = GunmetalSlate,
    onPrimary = Color.White,
    primaryContainer = BrushedAluminum,
    onPrimaryContainer = GunmetalSlate,
    secondary = SteelGray,
    onSecondary = Color.White,
    secondaryContainer = SilverCardHigh,
    onSecondaryContainer = GunmetalSlate,
    tertiary = SlateTealProfit,
    onTertiary = Color.White,
    background = SilverMistBg,
    onBackground = GunmetalSlate,
    surface = PlatinumSurface,
    onSurface = GunmetalSlate,
    surfaceVariant = BrushedAluminum,
    onSurfaceVariant = SteelGray,
    surfaceContainerLow = SilverCardLow,
    surfaceContainer = BrushedAluminum,
    surfaceContainerHigh = SilverCardHigh,
    outline = HairlineSilver,
    outlineVariant = SilverCardHigh,
    error = SignalYellowDeep,
    onError = OnSignalYellow,
    errorContainer = SignalYellowContainer,
    onErrorContainer = OnSignalYellow
)

private val DarkSilverScheme = darkColorScheme(
    primary = LuminousSilver,
    onPrimary = ObsidianBg,
    primaryContainer = DarkTitanium,
    onPrimaryContainer = LuminousSilver,
    secondary = BrushedPewter,
    onSecondary = ObsidianBg,
    secondaryContainer = DarkCardHigh,
    onSecondaryContainer = LuminousSilver,
    tertiary = DarkSlateProfit,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = LuminousSilver,
    surface = GraphiteSurface,
    onSurface = LuminousSilver,
    surfaceVariant = DarkTitanium,
    onSurfaceVariant = BrushedPewter,
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = DarkTitanium,
    surfaceContainerHigh = DarkCardHigh,
    outline = DarkHairline,
    outlineVariant = DarkTitanium,
    error = SignalYellowDark,
    onError = OnSignalYellow,
    errorContainer = SignalYellowContainerDark,
    onErrorContainer = OnSignalYellowContainerDark
)

val SilverLedgerShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun SilverLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkSilverScheme else LightSilverScheme
    val semanticColors = if (darkTheme) {
        LedgerSemanticColors(
            silverBorder = DarkHairline,
            silverCardMuted = DarkTitanium,
            profitInk = DarkSlateProfit,
            reinvestInk = DarkSilverReinvest,
            warningYellow = SignalYellowDark,
            warningYellowBg = SignalYellowContainerDark,
            onWarningYellowBg = OnSignalYellowContainerDark,
            chartGrid = DarkHairline,
            chartRevenue = LuminousSilver,
            chartPutBack = BrushedPewter,
            chartCost = DarkHairline,
            chartLoss = SignalYellowDark
        )
    } else {
        LedgerSemanticColors(
            silverBorder = HairlineSilver,
            silverCardMuted = SilverCardLow,
            profitInk = SlateTealProfit,
            reinvestInk = SilverReinvest,
            warningYellow = SignalYellow,
            warningYellowBg = SignalYellowContainer,
            onWarningYellowBg = OnSignalYellow,
            chartGrid = HairlineSilver,
            chartRevenue = GunmetalSlate,
            chartPutBack = SteelGray,
            chartCost = Color(0xFFB3BCC6),
            chartLoss = SignalYellow
        )
    }

    CompositionLocalProvider(LocalLedgerColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SilverLedgerTypography,
            shapes = SilverLedgerShapes,
            content = content
        )
    }
}
