package com.spendsense.poco.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = MintPrimary,
    onPrimary = Color(0xFF052E20),
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = SkyAccent,
    onSecondary = Color(0xFF062538),
    secondaryContainer = Color(0xFF132D3F),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = AmberUnknown,
    onTertiary = Color(0xFF2B1D00),
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceHigh,
    outline = OutlineSubtle,
    outlineVariant = Color(0xFF1F2A36),
    error = CoralExpense,
    onError = Color(0xFF3E0814)
)

private val LightColors = lightColorScheme(
    primary = MintPrimaryDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceElevated,
    surfaceContainerHigh = Color(0xFFE2E8F0),
    outline = LightOutline,
    error = Color(0xFFE11D48),
    onError = Color.White
)

@Composable
fun SpendSenseTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = SpendSenseTypography,
        content = content
    )
}
