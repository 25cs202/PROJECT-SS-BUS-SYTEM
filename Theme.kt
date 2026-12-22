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

private val LightColorScheme = lightColorScheme(
    primary = TransitNavy,
    onPrimary = Color.White,
    primaryContainer = TransitAmber,
    onPrimaryContainer = TransitNavy,
    secondary = TransitSky,
    onSecondary = Color.White,
    secondaryContainer = TransitSkySoft,
    onSecondaryContainer = TransitNavy,
    tertiary = StatusOnTime,
    onTertiary = Color.White,
    tertiaryContainer = StatusOnTimeSoft,
    onTertiaryContainer = Color(0xFF064E3B),
    error = StatusTrafficJam,
    onError = Color.White,
    errorContainer = StatusTrafficJamSoft,
    onErrorContainer = Color(0xFF7F1D1D),
    background = SurfaceCanvas,
    onBackground = InkPrimary,
    surface = SurfaceCard,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = InkSecondary,
    outline = SurfaceOutline,
    outlineVariant = SurfaceOutlineSubtle
)

private val DarkColorScheme = darkColorScheme(
    primary = TransitAmber,
    onPrimary = TransitNavy,
    primaryContainer = TransitNavyLight,
    onPrimaryContainer = TransitAmber,
    secondary = TransitSkyBright,
    onSecondary = TransitNavy,
    secondaryContainer = DarkElevated,
    onSecondaryContainer = TransitSkyBright,
    tertiary = Color(0xFF34D399),
    onTertiary = TransitNavy,
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = Color(0xFFA7F3D0),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkCanvas,
    onBackground = DarkInkPrimary,
    surface = DarkCard,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkElevated,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkOutline,
    outlineVariant = DarkElevated
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CampusBusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
