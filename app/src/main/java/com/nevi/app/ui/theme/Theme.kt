package com.nevi.app.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Preferência de tema do Nevi, estilo Muse: claro, escuro ou sistema.
// Fica guardada no celular e vale para os dois modos, claro e escuro.
object NeviThemePreference {
    var mode by mutableStateOf("system")
        private set

    fun load(context: Context) {
        val prefs = context.getSharedPreferences("nevi_prefs", Context.MODE_PRIVATE)
        mode = prefs.getString("theme_mode", "system") ?: "system"
    }

    fun setMode(context: Context, newMode: String) {
        mode = newMode
        context.getSharedPreferences("nevi_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("theme_mode", newMode)
            .apply()
    }
}

@Composable
fun isNeviDark(): Boolean {
    return when (NeviThemePreference.mode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
}

// Cores que mudam com o tema (claro / escuro), estilo Muse nos dois modos.
// A esfera do Nevi NÃO muda com o tema: continua a imagem oficial, com
// aurora, glitch N -> V e rostos por emoção.
@Composable
fun neviBackground(): Color = if (isNeviDark()) NeviDarkBackground else NeviLightBackground

@Composable
fun neviSurface(): Color = if (isNeviDark()) NeviSurface else NeviLightSurface

@Composable
fun neviGlass(): Color = if (isNeviDark()) NeviGlass else NeviLightGlass

@Composable
fun neviBorder(): Color = if (isNeviDark()) NeviBorder else NeviLightBorder

@Composable
fun neviTextPrimary(): Color = if (isNeviDark()) NeviTextPrimary else NeviLightTextPrimary

@Composable
fun neviTextSecondary(): Color = if (isNeviDark()) NeviTextSecondary else NeviLightTextSecondary

@Composable
fun neviAccent(): Color = if (isNeviDark()) NeviNeonGreen else NeviAccentDark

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
    primary = NeviAccentDark,
    secondary = NeviCyan,
    tertiary = NeviCyan,
    background = NeviLightBackground,
    surface = NeviLightSurface,
    surfaceVariant = NeviLightSurface,
    onPrimary = Color.White,
    onSecondary = NeviLightTextPrimary,
    onBackground = NeviLightTextPrimary,
    onSurface = NeviLightTextPrimary,
    outline = NeviLightBorder
)

@Composable
fun NeviTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    NeviThemePreference.load(context)
    val useDark = when (NeviThemePreference.mode) {
        "light" -> false
        "dark" -> true
        else -> darkTheme
    }
    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
