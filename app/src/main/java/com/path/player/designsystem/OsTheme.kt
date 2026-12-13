package com.path.player.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Canonical OS palette. Keep visual tokens centralized and independent from feature screens. */
object OsPalette {
    val background = Color(0xFF0B0D12)
    val backgroundGlow = Color(0xFF19152B)
    val surface = Color(0xFF121722)
    val surfaceRaised = Color(0xFF1A2130)
    val surfaceElevated = Color(0xFF242D3D)
    val card = Color(0xFF151B28)
    val textPrimary = Color(0xFFF4F2FA)
    val textSecondary = Color(0xFFA5ADBD)
    val textMuted = Color(0xFF747F93)
    val accent = Color(0xFFB9A5FF)
    val accentPressed = Color(0xFF9E87F2)
    val accentContainer = Color(0xFF302A49)
    val success = Color(0xFF63C99A)
    val warning = Color(0xFFE9B96E)
    val error = Color(0xFFF17E88)
    val divider = Color(0xFF293142)
    val border = Color(0xFF2A3242)
    val scrim = Color(0xCC080A10)
}

/** Consistent spacing rhythm for every OS surface. */
object OsDimens {
    val screenPadding = 20.dp
    val sectionGap = 22.dp
    val cardPadding = 16.dp
    val cardGap = 12.dp
    val radiusSmall = 12.dp
    val radiusMedium = 18.dp
    val radiusLarge = 26.dp
}

private val OsDarkColorScheme = darkColorScheme(
    primary = OsPalette.accent,
    onPrimary = OsPalette.background,
    primaryContainer = OsPalette.accentContainer,
    onPrimaryContainer = OsPalette.textPrimary,
    secondary = OsPalette.accentPressed,
    onSecondary = OsPalette.background,
    background = OsPalette.background,
    onBackground = OsPalette.textPrimary,
    surface = OsPalette.surface,
    onSurface = OsPalette.textPrimary,
    surfaceVariant = OsPalette.surfaceRaised,
    onSurfaceVariant = OsPalette.textSecondary,
    surfaceContainer = OsPalette.surfaceRaised,
    surfaceContainerHigh = OsPalette.surfaceElevated,
    error = OsPalette.error,
    onError = OsPalette.background,
    outline = OsPalette.border,
    outlineVariant = OsPalette.divider
)

private val OsTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 31.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 9.sp,
        lineHeight = 12.sp,
        letterSpacing = 1.1.sp
    )
)

private val OsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

/** Applies the approved cinematic dark visual system consistently to every app state. */
@Composable
fun OsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OsDarkColorScheme,
        typography = OsTypography,
        shapes = OsShapes,
        content = content
    )
}
