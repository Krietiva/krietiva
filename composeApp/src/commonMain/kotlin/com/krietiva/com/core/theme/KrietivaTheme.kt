package com.krietiva.com.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

object ThemeModeController {
    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
    }
}

private val DarkColorScheme = darkColorScheme(
    primary = KrietivaColors.Primary,
    onPrimary = KrietivaColors.OnPrimary,
    primaryContainer = KrietivaColors.PrimaryContainer,
    onPrimaryContainer = KrietivaColors.OnPrimaryContainer,
    secondary = KrietivaColors.Secondary,
    onSecondary = KrietivaColors.OnSecondary,
    secondaryContainer = KrietivaColors.SecondaryContainer,
    onSecondaryContainer = KrietivaColors.OnSecondaryContainer,
    tertiary = KrietivaColors.SecondaryRich,
    background = KrietivaColors.Background,
    onBackground = KrietivaColors.OnBackground,
    surface = KrietivaColors.Surface,
    onSurface = KrietivaColors.OnSurface,
    surfaceVariant = KrietivaColors.SurfaceVariant,
    onSurfaceVariant = KrietivaColors.OnSurfaceVariant,
    error = KrietivaColors.Error,
    onError = KrietivaColors.OnError,
    errorContainer = KrietivaColors.ErrorContainer,
    outline = KrietivaColors.Outline,
    outlineVariant = KrietivaColors.OutlineVariant,
    scrim = KrietivaColors.Scrim,
)

private val LightColorScheme = lightColorScheme(
    primary = KrietivaColors.PrimaryDark,
    onPrimary = KrietivaColors.OnPrimary,
    primaryContainer = KrietivaColors.Light.PrimaryContainer,
    onPrimaryContainer = KrietivaColors.Light.OnPrimaryContainer,
    secondary = KrietivaColors.SecondaryRich,
    onSecondary = KrietivaColors.OnSecondary,
    secondaryContainer = KrietivaColors.Light.SecondaryContainer,
    onSecondaryContainer = KrietivaColors.Light.OnSecondaryContainer,
    tertiary = KrietivaColors.Primary,
    background = KrietivaColors.Light.Background,
    onBackground = KrietivaColors.Light.OnBackground,
    surface = KrietivaColors.Light.Surface,
    onSurface = KrietivaColors.Light.OnSurface,
    surfaceVariant = KrietivaColors.Light.SurfaceVariant,
    onSurfaceVariant = KrietivaColors.Light.OnSurfaceVariant,
    error = KrietivaColors.Error,
    onError = KrietivaColors.OnError,
    errorContainer = KrietivaColors.ErrorContainer,
    outline = KrietivaColors.Light.Outline,
    outlineVariant = KrietivaColors.Light.OutlineVariant,
    scrim = KrietivaColors.Scrim,
)

@Composable
fun KrietivaTheme(
    darkTheme: Boolean? = null,
    content: @Composable () -> Unit
) {
    val selectedMode by ThemeModeController.themeMode.collectAsState()
    val useDark = darkTheme ?: when (selectedMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = krietivaTypography(),
        content = content
    )
}
