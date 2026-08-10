package com.example.paddleocrapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = SelectedOverlay,
    onPrimaryContainer = PrimaryDarkBlue,
    secondary = AccentBlue,
    onSecondary = Color.White,
    background = AppBackground,
    onBackground = AppTextPrimary,
    surface = AppSurface,
    onSurface = AppTextPrimary,
    surfaceVariant = AppBackground,
    onSurfaceVariant = AppTextSecondary,
    outline = AppDivider,
    error = ErrorRed,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimaryBlue,
    onPrimary = Color(0xFF003A75),
    primaryContainer = DarkSelectedOverlay,
    onPrimaryContainer = Color(0xFFBBDEFB),
    secondary = DarkAccentBlue,
    onSecondary = Color(0xFF004C6B),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurface,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkDivider,
    error = DarkErrorRed,
    onError = Color(0xFF690005)
)

@Composable
fun PaddleOCRTheme(content: @Composable () -> Unit) {
    val colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
