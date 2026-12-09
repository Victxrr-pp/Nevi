package com.nevi.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = NeviNeonGreen,
    secondary = NeviCyan,
    tertiary = NeviCyan,
    background = NeviDarkBackground,
    surface = NeviDarkBackground,
    surfaceVariant = NeviSurface,
    onPrimary = NeviDarkBackground,
    onSecondary = NeviDarkBackground,
    onBackground = NeviTextPrimary,
    onSurface = NeviTextPrimary,
    outline = NeviBorder
)

private val LightColorScheme = lightColorScheme(
    primary = NeviNeonGreen,
    secondary = NeviCyan,
    tertiary = NeviCyan,
    background = NeviDarkBackground,
    surface = NeviDarkBackground,
    surfaceVariant = NeviSurface,
    onPrimary = NeviDarkBackground,
    onSecondary = NeviDarkBackground,
    onBackground = NeviTextPrimary,
    onSurface = NeviTextPrimary,
    outline = NeviBorder
)

@Composable
fun NeviTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
