package com.krietiva.com.core.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.inter_18pt_bold
import Krietiva.composeapp.generated.resources.inter_18pt_medium
import Krietiva.composeapp.generated.resources.inter_18pt_regular
import Krietiva.composeapp.generated.resources.inter_18pt_semibold
import Krietiva.composeapp.generated.resources.plusjakartasans_bold
import Krietiva.composeapp.generated.resources.plusjakartasans_extrabold
import Krietiva.composeapp.generated.resources.plusjakartasans_medium
import Krietiva.composeapp.generated.resources.plusjakartasans_regular
import Krietiva.composeapp.generated.resources.plusjakartasans_semibold
import org.jetbrains.compose.resources.Font

/**
 * Plus Jakarta Sans - Geometric sans-serif for headings, numbers, and emphasis
 * Perfect for payout figures, campaign titles, and analytics dashboards
 */
@Composable
fun plusJakartaSansFamily() = FontFamily(
    Font(Res.font.plusjakartasans_regular, FontWeight.Normal),
    Font(Res.font.plusjakartasans_medium, FontWeight.Medium),
    Font(Res.font.plusjakartasans_semibold, FontWeight.SemiBold),
    Font(Res.font.plusjakartasans_bold, FontWeight.Bold),
    Font(Res.font.plusjakartasans_extrabold, FontWeight.ExtraBold)
)

/**
 * Inter - Clean, readable sans-serif for UI elements and body text
 * Optimized for screen readability in dashboards and campaign briefs
 */
@Composable
fun interFamily() = FontFamily(
    Font(Res.font.inter_18pt_regular, FontWeight.Normal),
    Font(Res.font.inter_18pt_medium, FontWeight.Medium),
    Font(Res.font.inter_18pt_semibold, FontWeight.SemiBold),
    Font(Res.font.inter_18pt_bold, FontWeight.Bold)
)
