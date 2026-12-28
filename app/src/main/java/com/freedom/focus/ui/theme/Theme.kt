package com.freedom.focus.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object FreedomColors {
    val Bg = Color(0xFF0B1117)
    val Surface = Color(0xFF131C26)
    val SurfaceAlt = Color(0xFF1C2735)
    val Border = Color(0xFF283647)
    val Text = Color(0xFFF1F5F9)
    val Muted = Color(0xFF94A3B8)
    val Accent = Color(0xFF2DD4BF)
    val AccentSoft = Color(0xFF115E59)
    val AccentText = Color(0xFF062825)
    val Secondary = Color(0xFFF59E0B)
    val Danger = Color(0xFFF87171)
    val Success = Color(0xFF4ADE80)
}

private val DarkPalette = darkColorScheme(
    primary = FreedomColors.Accent,
    onPrimary = FreedomColors.AccentText,
    secondary = FreedomColors.Secondary,
    onSecondary = Color(0xFF291A02),
    background = FreedomColors.Bg,
    onBackground = FreedomColors.Text,
    surface = FreedomColors.Surface,
    onSurface = FreedomColors.Text,
    surfaceVariant = FreedomColors.SurfaceAlt,
    onSurfaceVariant = FreedomColors.Muted,
    outline = FreedomColors.Border,
    error = FreedomColors.Danger
)

private val LightPalette = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626)
)

private val FreedomTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp
    )
)

@Composable
fun FreedomTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkPalette else LightPalette,
        typography = FreedomTypography,
        content = content
    )
}
