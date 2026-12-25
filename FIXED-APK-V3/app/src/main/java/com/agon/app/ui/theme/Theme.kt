package com.agon.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = MikroTikCyan,
    onPrimary = Color.White,
    primaryContainer = MikroTikCyanDark,
    onPrimaryContainer = Color.White,
    secondary = MikroTikGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF065F46),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = MikroTikAmber,
    onTertiary = Color.Black,
    background = RouterOsNavyDark,
    onBackground = TextPrimaryDark,
    surface = RouterOsNavySurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = RouterOsNavyCard,
    onSurfaceVariant = TextSecondaryDark,
    outline = RouterOsBorder,
    error = MikroTikRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = MikroTikCyanDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0369A1),
    secondary = MikroTikGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = MikroTikAmber,
    onTertiary = Color.Black,
    background = RouterOsLightBg,
    onBackground = TextPrimaryLight,
    surface = RouterOsLightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = RouterOsLightCard,
    onSurfaceVariant = TextSecondaryLight,
    outline = RouterOsLightBorder,
    error = MikroTikRed,
    onError = Color.White
)

@Composable
fun AgonAppTheme(
    darkTheme: Boolean = true, // Default to sleek RouterOS dark theme
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
