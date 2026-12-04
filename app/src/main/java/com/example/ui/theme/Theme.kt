package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = CoralAmber,
    onPrimary = Color(0xFF1A0700),
    primaryContainer = CoralAmberContainer,
    onPrimaryContainer = OnCoralAmberContainer,
    secondary = MintTeal,
    onSecondary = Color(0xFF002018),
    secondaryContainer = MintTealContainer,
    onSecondaryContainer = OnMintTealContainer,
    tertiary = WarmGold,
    onTertiary = Color(0xFF221400),
    tertiaryContainer = WarmGoldContainer,
    onTertiaryContainer = OnWarmGoldContainer,
    background = ObsidianBackground,
    onBackground = StudioTextPrimary,
    surface = ObsidianSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceVariant,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = Color(0xFF2B324A),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = StudioErrorDark,
    onError = Color(0xFF2B0007),
    errorContainer = StudioErrorContainerDark,
    onErrorContainer = Color(0xFFFFD9DD),
)

private val LightColorScheme = lightColorScheme(
    primary = CoralAmberLight,
    onPrimary = Color.White,
    primaryContainer = CoralAmberContainerLight,
    onPrimaryContainer = OnCoralAmberContainerLight,
    secondary = MintTealLight,
    onSecondary = Color.White,
    secondaryContainer = MintTealContainerLight,
    onSecondaryContainer = OnMintTealContainerLight,
    tertiary = WarmGoldLight,
    onTertiary = Color.White,
    background = AlabasterBackground,
    onBackground = LightTextPrimary,
    surface = AlabasterSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = AlabasterSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = AlabasterBackground,
    surfaceContainer = AlabasterSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE3E6F0),
    outline = AlabasterOutline,
    outlineVariant = AlabasterOutlineVariant,
)

private val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ClipCutTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StudioShapes,
        content = content,
    )
}
