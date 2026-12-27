package com.krietiva.com.core.theme

import androidx.compose.ui.graphics.Color

object KrietivaColors {
    // Brand Sky Blue (Primary — from Krietiva Logo)
    val Primary = Color(0xFF03A9F4)
    val PrimaryDark = Color(0xFF0288D1) // High-contrast Sky Blue for Light Mode buttons/text
    val PrimaryLight = Color(0xFFB3E5FC)
    val PrimaryContainer = Color(0xFF07324A)
    val OnPrimary = Color(0xFFFFFFFF)
    val OnPrimaryContainer = Color(0xFFB3E5FC)

    // Brand Golden Yellow (Secondary / Kr Coin & Rewards Accent — from Krietiva Logo)
    val Secondary = Color(0xFFFDE014)
    val SecondaryRich = Color(0xFFEAB308)
    val SecondaryContainer = Color(0xFF3A3100)
    val OnSecondary = Color(0xFF111827)
    val OnSecondaryContainer = Color(0xFFFEF08A)

    // Accent — Vibrant Red (Alerts / Destructive actions)
    val Accent = Color(0xFFE53935)
    val AccentDark = Color(0xFFB71C1C)
    val AccentLight = Color(0xFFFFCDD2)
    val AccentContainer = Color(0xFF3B0D0D)
    val OnAccent = Color(0xFFFFFFFF)
    val OnAccentContainer = Color(0xFFFFB4AB)

    // Dark Mode Surfaces (Default Cinematic Dark)
    val Background = Color(0xFF090D16)
    val BackgroundElevated = Color(0xFF111827)
    val Surface = Color(0xFF111827)
    val SurfaceVariant = Color(0xFF1C2434)
    val SurfaceHigh = Color(0xFF253046)

    // Dark Mode Text
    val OnBackground = Color(0xFFF8FAFC)
    val OnSurface = Color(0xFFF1F5F9)
    val OnSurfaceVariant = Color(0xFF94A3B8)

    // Cinematic dark container for full-screen Shorts & Stories in BOTH Light & Dark modes
    val MediaStageBackground = Color(0xFF090D16)

    // Status Colors
    val Success = Color(0xFF22C55E)
    val SuccessContainer = Color(0xFF052E16)
    val OnSuccess = Color(0xFFFFFFFF)
    val Error = Color(0xFFEF4444)
    val ErrorContainer = Color(0xFF450A0A)
    val OnError = Color(0xFFFFFFFF)
    val Warning = Color(0xFFF59E0B)
    val WarningContainer = Color(0xFF451A03)
    val Info = Color(0xFF03A9F4)
    val InfoContainer = Color(0xFF082F49)

    // Kr Currency — Brand Golden Yellow
    val KrGold = Color(0xFFFDE014)
    val KrGoldDim = Color(0xFFEAB308)

    // Overlay
    val Scrim = Color(0x99000000)
    val BottomSheetHandle = Color(0xFF475569)

    // Outline
    val Outline = Color(0xFF2D3A4E)
    val OutlineVariant = Color(0xFF1E293B)

    // Light Theme Overrides
    object Light {
        val Background = Color(0xFFF8FAFC)
        val Surface = Color(0xFFFFFFFF)
        val SurfaceVariant = Color(0xFFEFF6FF)
        val OnBackground = Color(0xFF0F172A)
        val OnSurface = Color(0xFF0F172A)
        val OnSurfaceVariant = Color(0xFF475569)
        val Outline = Color(0xFFCBD5E1)
        val OutlineVariant = Color(0xFFE2E8F0)
        val PrimaryContainer = Color(0xFFE0F2FE)
        val OnPrimaryContainer = Color(0xFF0C4A6E)
        val SecondaryContainer = Color(0xFFFEF9C3)
        val OnSecondaryContainer = Color(0xFF713F12)
    }
}
