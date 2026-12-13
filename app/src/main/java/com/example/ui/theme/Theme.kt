package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = RoyalNavy,
    onPrimary = Color.White,
    primaryContainer = RoyalGoldContainer,
    onPrimaryContainer = OnRoyalGoldContainer,
    secondary = EvEmerald,
    onSecondary = Color.White,
    secondaryContainer = EvEmeraldContainer,
    onSecondaryContainer = OnEvEmeraldContainer,
    tertiary = RoyalGold,
    onTertiary = Color(0xFF06253A),
    tertiaryContainer = RoyalGoldContainer,
    onTertiaryContainer = OnRoyalGoldContainer,
    error = HimalayanCrimson,
    onError = Color.White,
    errorContainer = HimalayanCrimsonContainer,
    onErrorContainer = OnHimalayanCrimsonContainer,
    background = LimestoneBg,
    onBackground = InkPrimary,
    surface = CrispCardSurface,
    onSurface = InkPrimary,
    surfaceVariant = WarmSlateVariant,
    onSurfaceVariant = InkSecondary,
    outline = OutlineSubtle
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF062042),
    primaryContainer = Color(0xFF1E3A6E),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF06253A),
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = EvEmeraldContainer,
    tertiary = Color(0xFF93C5FD),
    onTertiary = Color(0xFF062042),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF410002),
    background = DarkCanvas,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = Color(0xFF2B456E)
)

val RoyalShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RoyalBijayKillaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = RoyalTypography,
        shapes = RoyalShapes,
        content = content
    )
}
