package com.krietiva.com.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = KrietivaColors.Primary,
    onPrimary = KrietivaColors.OnPrimary,
    primaryContainer = KrietivaColors.PrimaryContainer,
    onPrimaryContainer = KrietivaColors.OnPrimaryContainer,
    secondary = KrietivaColors.Accent,
    onSecondary = KrietivaColors.OnAccent,
    secondaryContainer = KrietivaColors.AccentContainer,
    onSecondaryContainer = KrietivaColors.OnAccentContainer,
    tertiary = KrietivaColors.Info,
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
    primary = KrietivaColors.Primary,
    onPrimary = KrietivaColors.OnPrimary,
    primaryContainer = KrietivaColors.PrimaryLight,
    onPrimaryContainer = KrietivaColors.PrimaryDark,
    secondary = KrietivaColors.Accent,
    onSecondary = KrietivaColors.OnAccent,
    secondaryContainer = KrietivaColors.AccentLight,
    onSecondaryContainer = KrietivaColors.AccentDark,
    tertiary = KrietivaColors.Info,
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
    scrim = KrietivaColors.Scrim,
)

@Composable
fun KrietivaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = krietivaTypography(),
        content = content
    )
}
