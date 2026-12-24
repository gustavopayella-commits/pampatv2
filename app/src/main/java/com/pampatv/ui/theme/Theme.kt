package com.pampatv.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PampaColors {
    val DeepBlack = Color(0xFF05070A)
    val SurfaceDark = Color(0xFF0B1017)
    val SurfaceElevated = Color(0xFF101722)
    val BorderHairline = Color(0x18FFFFFF)
    val NeonGreen = Color(0xFF14F195)
    val ElectricBlue = Color(0xFF00D4FF)
    val BrandTeal = Color(0xFF00A8B5)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextMuted = Color(0xFF94A3B8)
    val Danger = Color(0xFFEF4444)
}

private val PampaColorScheme = darkColorScheme(
    primary = PampaColors.NeonGreen,
    secondary = PampaColors.ElectricBlue,
    tertiary = PampaColors.BrandTeal,
    background = PampaColors.DeepBlack,
    surface = PampaColors.SurfaceDark,
    onPrimary = Color(0xFF04110B),
    onSecondary = Color(0xFF041118),
    onBackground = PampaColors.TextPrimary,
    onSurface = PampaColors.TextPrimary
)

@Composable
fun PampaTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PampaColorScheme,
        content = content
    )
}
