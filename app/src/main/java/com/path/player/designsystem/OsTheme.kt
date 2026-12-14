package com.path.player.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Complete color role set for one theme. Every screen reads these through [OsPalette] so a
 * single appearance preference recolors the whole app, including the Studio suite.
 */
data class OsColors(
    val isDark: Boolean,
    val background: Color,
    val backgroundGlow: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceElevated: Color,
    val card: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentPressed: Color,
    val accentContainer: Color,
    val onAccent: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val onError: Color,
    val divider: Color,
    val border: Color,
    val scrim: Color
)

private data class AccentSet(
    val dark: Color,
    val darkPressed: Color,
    val darkContainer: Color,
    val light: Color,
    val lightPressed: Color,
    val lightContainer: Color
)

private fun accentSet(accent: OsAccent): AccentSet = when (accent) {
    OsAccent.VIOLET -> AccentSet(
        dark = Color(0xFFB9A5FF), darkPressed = Color(0xFF9E87F2), darkContainer = Color(0xFF302A49),
        light = Color(0xFF6A4FD8), lightPressed = Color(0xFF5A40C4), lightContainer = Color(0xFFE8E2FF)
    )
    OsAccent.OCEAN -> AccentSet(
        dark = Color(0xFF8FD3FF), darkPressed = Color(0xFF63B8EC), darkContainer = Color(0xFF16384A),
        light = Color(0xFF116B93), lightPressed = Color(0xFF0D5878), lightContainer = Color(0xFFD8EEF9)
    )
    OsAccent.EMBER -> AccentSet(
        dark = Color(0xFFFFC08A), darkPressed = Color(0xFFEFA35F), darkContainer = Color(0xFF46301C),
        light = Color(0xFFA65A16), lightPressed = Color(0xFF8C4A0F), lightContainer = Color(0xFFFBE6D2)
    )
    OsAccent.MINT -> AccentSet(
        dark = Color(0xFF8FE3C0), darkPressed = Color(0xFF62C79F), darkContainer = Color(0xFF153A2D),
        light = Color(0xFF19714F), lightPressed = Color(0xFF125C40), lightContainer = Color(0xFFD6F2E6)
    )
}

fun osColors(isDark: Boolean, accent: OsAccent): OsColors {
    val set = accentSet(accent)
    return if (isDark) {
        OsColors(
            isDark = true,
            background = Color(0xFF0B0D12),
            backgroundGlow = Color(0xFF19152B),
            surface = Color(0xFF121722),
            surfaceRaised = Color(0xFF1A2130),
            surfaceElevated = Color(0xFF242D3D),
            card = Color(0xFF151B28),
            textPrimary = Color(0xFFF4F2FA),
            textSecondary = Color(0xFFA5ADBD),
            textMuted = Color(0xFF7C879B),
            accent = set.dark,
            accentPressed = set.darkPressed,
            accentContainer = set.darkContainer,
            onAccent = Color(0xFF0B0D12),
            success = Color(0xFF63C99A),
            warning = Color(0xFFE9B96E),
            error = Color(0xFFF17E88),
            onError = Color(0xFF1B0B10),
            divider = Color(0xFF293142),
            border = Color(0xFF2A3242),
            scrim = Color(0xCC080A10)
        )
    } else {
        OsColors(
            isDark = false,
            background = Color(0xFFF7F5FB),
            backgroundGlow = Color(0xFFEDE7FA),
            surface = Color(0xFFFFFFFF),
            surfaceRaised = Color(0xFFF0EDF8),
            surfaceElevated = Color(0xFFE5E0F1),
            card = Color(0xFFFFFFFF),
            textPrimary = Color(0xFF14121C),
            textSecondary = Color(0xFF4E4960),
            textMuted = Color(0xFF6E6883),
            accent = set.light,
            accentPressed = set.lightPressed,
            accentContainer = set.lightContainer,
            onAccent = Color(0xFFFFFFFF),
            success = Color(0xFF1C7A55),
            warning = Color(0xFF8A5A12),
            error = Color(0xFFB3261E),
            onError = Color(0xFFFFFFFF),
            divider = Color(0xFFE4DFEF),
            border = Color(0xFFD9D2E7),
            scrim = Color(0x99000000)
        )
    }
}

val LocalOsColors = staticCompositionLocalOf { osColors(isDark = true, accent = OsAccent.VIOLET) }
val LocalOsDensity = staticCompositionLocalOf { OsDensity.COMFORTABLE }
val LocalOsMotion = staticCompositionLocalOf { OsMotion.FULL }

/**
 * Backwards-compatible façade over [LocalOsColors]. Property names are unchanged from
 * OS 2.0 so existing screens adopt theming without per-screen rewrites.
 */
object OsPalette {
    val background: Color @Composable get() = LocalOsColors.current.background
    val backgroundGlow: Color @Composable get() = LocalOsColors.current.backgroundGlow
    val surface: Color @Composable get() = LocalOsColors.current.surface
    val surfaceRaised: Color @Composable get() = LocalOsColors.current.surfaceRaised
    val surfaceElevated: Color @Composable get() = LocalOsColors.current.surfaceElevated
    val card: Color @Composable get() = LocalOsColors.current.card
    val textPrimary: Color @Composable get() = LocalOsColors.current.textPrimary
    val textSecondary: Color @Composable get() = LocalOsColors.current.textSecondary
    val textMuted: Color @Composable get() = LocalOsColors.current.textMuted
    val accent: Color @Composable get() = LocalOsColors.current.accent
    val accentPressed: Color @Composable get() = LocalOsColors.current.accentPressed
    val accentContainer: Color @Composable get() = LocalOsColors.current.accentContainer
    val onAccent: Color @Composable get() = LocalOsColors.current.onAccent
    val success: Color @Composable get() = LocalOsColors.current.success
    val warning: Color @Composable get() = LocalOsColors.current.warning
    val error: Color @Composable get() = LocalOsColors.current.error
    val onError: Color @Composable get() = LocalOsColors.current.onError
    val divider: Color @Composable get() = LocalOsColors.current.divider
    val border: Color @Composable get() = LocalOsColors.current.border
    val scrim: Color @Composable get() = LocalOsColors.current.scrim
    val isDark: Boolean @Composable get() = LocalOsColors.current.isDark
}

/** Spacing rhythm. Existing names stay for compatibility; density-aware helpers are additive. */
object OsDimens {
    val screenPadding = 20.dp
    val sectionGap = 22.dp
    val cardPadding = 16.dp
    val cardGap = 12.dp
    val radiusSmall = 10.dp
    val radiusMedium = 16.dp
    val radiusLarge = 24.dp

    fun screenPadding(density: OsDensity) = OsLayoutMetrics.contentPaddingDp(density).dp
    fun sectionGap(density: OsDensity) = OsLayoutMetrics.sectionGapDp(density).dp
    fun cardGap(density: OsDensity) = OsLayoutMetrics.cardGapDp(density).dp
}

private fun osTypography(): Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.6).sp
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 29.sp,
        lineHeight = 35.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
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
        lineHeight = 19.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.9.sp
    )
)

private val OsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
private fun materialColorScheme(colors: OsColors) = if (colors.isDark) {
    darkColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.accentContainer,
        onPrimaryContainer = colors.textPrimary,
        secondary = colors.accentPressed,
        onSecondary = colors.onAccent,
        secondaryContainer = colors.surfaceRaised,
        onSecondaryContainer = colors.textPrimary,
        background = colors.background,
        onBackground = colors.textPrimary,
        surface = colors.surface,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.surfaceRaised,
        onSurfaceVariant = colors.textSecondary,
        surfaceContainer = colors.surfaceRaised,
        surfaceContainerHigh = colors.surfaceElevated,
        surfaceContainerHighest = colors.surfaceElevated,
        error = colors.error,
        onError = colors.onError,
        outline = colors.border,
        outlineVariant = colors.divider,
        scrim = colors.scrim
    )
} else {
    lightColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.accentContainer,
        onPrimaryContainer = colors.textPrimary,
        secondary = colors.accentPressed,
        onSecondary = colors.onAccent,
        secondaryContainer = colors.surfaceRaised,
        onSecondaryContainer = colors.textPrimary,
        background = colors.background,
        onBackground = colors.textPrimary,
        surface = colors.surface,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.surfaceRaised,
        onSurfaceVariant = colors.textSecondary,
        surfaceContainer = colors.surfaceRaised,
        surfaceContainerHigh = colors.surfaceElevated,
        surfaceContainerHighest = colors.surfaceElevated,
        error = colors.error,
        onError = colors.onError,
        outline = colors.border,
        outlineVariant = colors.divider,
        scrim = colors.scrim
    )
}

/**
 * Applies the OS visual system. [appearance] is hoisted by the activity so a preference
 * change recomposes every screen at once.
 */
@Composable
fun OsTheme(
    appearance: OsAppearance = OsAppearance.DEFAULT,
    systemDarkTheme: Boolean = isSystemInDarkTheme(),
    systemAnimatorScale: Float = 1f,
    content: @Composable () -> Unit
) {
    val isDark = when (appearance.themeMode) {
        OsThemeMode.SYSTEM -> systemDarkTheme
        OsThemeMode.LIGHT -> false
        OsThemeMode.DARK -> true
    }
    val colors = osColors(isDark = isDark, accent = appearance.accent)
    val motion = OsMotion.resolve(appearance.reducedMotion, systemAnimatorScale)
    CompositionLocalProvider(
        LocalOsColors provides colors,
        LocalOsDensity provides appearance.density,
        LocalOsMotion provides motion
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme(colors),
            typography = osTypography(),
            shapes = OsShapes,
            content = content
        )
    }
}
