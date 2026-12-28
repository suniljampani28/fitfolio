package com.fitfolio.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Teal,
    onPrimary = Color.Black,
    secondary = Ember,
    onSecondary = Color.Black,
    background = Navy,
    onBackground = Color(0xFFE8EEF5),
    surface = NavySurface,
    onSurface = Color(0xFFE8EEF5),
    surfaceVariant = NavyCard,
    onSurfaceVariant = Color(0xFFB8C6D8),
    primaryContainer = Color(0xFF004D40),
    onPrimaryContainer = Color(0xFFB2F5E8)
)

private val LightColorScheme = lightColorScheme(
    primary = TealDark,
    onPrimary = Color.White,
    secondary = Ember,
    onSecondary = Color.White,
    background = Mist,
    onBackground = Color(0xFF0F1B2D),
    surface = Color.White,
    onSurface = Color(0xFF0F1B2D),
    surfaceVariant = Color(0xFFE3ECF2),
    onSurfaceVariant = Color(0xFF3F5166),
    primaryContainer = Color(0xFFCCF3EC),
    onPrimaryContainer = Color(0xFF00382F)
)

@Composable
fun FitfolioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
