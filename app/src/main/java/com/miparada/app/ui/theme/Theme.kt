package com.miparada.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miparada.app.R

val Orange = Color(0xFFFF6A00)
val Ink = Color(0xFF0F0F0F)
val White = Color(0xFFFFFFFF)

private val LightColors = lightColorScheme(
    primary = Orange,
    onPrimary = White,
    secondary = Ink,
    onSecondary = White,
    background = White,
    onBackground = Ink,
    surface = White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF4F4F5),
    onSurfaceVariant = Color(0xFF6E6E76),
    outline = Color(0xFFE6E6E9),
    outlineVariant = Color(0xFFEFEFF1),
    inverseSurface = Ink,
    inverseOnSurface = White,
    error = Color(0xFFD93025),
)

private val DarkColors = darkColorScheme(
    primary = Orange,
    onPrimary = White,
    secondary = White,
    onSecondary = Ink,
    background = Color(0xFF0B0B0C),
    onBackground = Color(0xFFF4F4F5),
    surface = Color(0xFF0B0B0C),
    onSurface = Color(0xFFF4F4F5),
    surfaceVariant = Color(0xFF1A1A1D),
    onSurfaceVariant = Color(0xFF9C9CA4),
    outline = Color(0xFF2A2A2E),
    outlineVariant = Color(0xFF222225),
    inverseSurface = Color(0xFF1F1F23),
    inverseOnSurface = White,
    error = Color(0xFFFF6B5E),
)

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

val InterDisplay = FontFamily(
    Font(R.font.interdisplay_semibold, FontWeight.SemiBold),
    Font(R.font.interdisplay_bold, FontWeight.Bold),
)

private fun display(size: Int, line: Int, tracking: Double, weight: FontWeight = FontWeight.SemiBold) =
    TextStyle(fontFamily = InterDisplay, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.sp)

private fun text(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) =
    TextStyle(fontFamily = Inter, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.sp)

private val AppTypography = Typography(
    displayLarge = display(46, 46, -1.8),
    displayMedium = display(38, 40, -1.3),
    displaySmall = display(32, 34, -1.0),
    headlineLarge = display(28, 32, -0.8),
    headlineMedium = display(24, 28, -0.5),
    headlineSmall = display(20, 24, -0.3),
    titleLarge = text(18, 24, FontWeight.SemiBold, -0.2),
    titleMedium = text(16, 22, FontWeight.SemiBold, -0.1),
    titleSmall = text(14, 20, FontWeight.SemiBold),
    bodyLarge = text(16, 22, FontWeight.Normal),
    bodyMedium = text(14, 20, FontWeight.Normal),
    bodySmall = text(12, 16, FontWeight.Normal),
    labelLarge = text(15, 20, FontWeight.SemiBold),
    labelMedium = text(12, 16, FontWeight.Medium),
    labelSmall = text(11, 14, FontWeight.Medium),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun MiParadaTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
