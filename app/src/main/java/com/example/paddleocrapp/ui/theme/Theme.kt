package com.example.paddleocrapp.ui.theme

import androidx.compose.material3.MaterialTheme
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

@Composable
fun PaddleOCRTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = Typography,
        content = content
    )
}
