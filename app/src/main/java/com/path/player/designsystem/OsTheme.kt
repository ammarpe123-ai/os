package com.path.player.designsystem

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toDrawable
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * AURORA semantic color roles. Every screen reads these through [OsPalette], so one
 * appearance preference recolors the whole application — including the Studio suite.
 *
 * The anchors are Obsidian `#0B1018`, Graphite `#182332`, Silver `#8295AD`,
 * Aurora Blue `#789BFF`, Soft Violet `#A18CEB` and Pearl `#E5EAF2`. Light mode is a
 * separately tuned pearl-based theme, never a mechanical inversion of the dark palette.
 */
data class OsColors(
    val isDark: Boolean,
    val background: Color,
    val backgroundGlow: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceElevated: Color,
    val surfaceSunken: Color,
    val card: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val edgeHighlight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentPressed: Color,
    val accentContainer: Color,
    val accentSecondary: Color,
    val onAccent: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val onError: Color,
    val successContainer: Color,
    val warningContainer: Color,
    val errorContainer: Color,
    val divider: Color,
    val border: Color,
    val focus: Color,
    val disabledSurface: Color,
    val disabledContent: Color,
    val scrim: Color,
    val metallic: Color,
    val ambientPrimary: Color,
    val ambientSecondary: Color,
    /** Icy-blue companion used for gradients and technical highlights. */
    val auroraIce: Color,
    /** Soft-violet companion used for depth washes and secondary emphasis. */
    val auroraViolet: Color,
    /** Low-alpha halo behind accent elements; never a permanent glow on text. */
    val accentGlow: Color,
    /** Scrim laid over media surfaces so chrome stays legible. */
    val mediaScrim: Color,
    /** Content color that sits on [mediaScrim] or on top of video. */
    val textOnMedia: Color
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
    // Soft Violet `#A18CEB` — the AURORA default.
    OsAccent.VIOLET -> AccentSet(
        dark = Color(0xFFA18CEB), darkPressed = Color(0xFF8C76DE), darkContainer = Color(0xFF2A2547),
        light = Color(0xFF5B45C9), lightPressed = Color(0xFF4A36B4), lightContainer = Color(0xFFE9E4FF)
    )
    // Aurora Blue family `#789BFF`.
    OsAccent.OCEAN -> AccentSet(
        dark = Color(0xFF7FB6FF), darkPressed = Color(0xFF5E99EA), darkContainer = Color(0xFF152A45),
        light = Color(0xFF1E5FC0), lightPressed = Color(0xFF174EA1), lightContainer = Color(0xFFDCE8FB)
    )
    OsAccent.EMBER -> AccentSet(
        dark = Color(0xFFF0B27E), darkPressed = Color(0xFFDB9557), darkContainer = Color(0xFF3A2A1C),
        light = Color(0xFFA85A16), lightPressed = Color(0xFF8C4A0F), lightContainer = Color(0xFFFBE6D2)
    )
    OsAccent.MINT -> AccentSet(
        dark = Color(0xFF86D9B8), darkPressed = Color(0xFF5FC09B), darkContainer = Color(0xFF123A2C),
        light = Color(0xFF18714F), lightPressed = Color(0xFF125C40), lightContainer = Color(0xFFD6F2E6)
    )
}

fun osColors(isDark: Boolean, accent: OsAccent): OsColors {
    val set = accentSet(accent)
    return if (isDark) {
        OsColors(
            isDark = true,
            background = Color(0xFF060A11),
            backgroundGlow = Color(0xFF0F1725),
            surface = Color(0xFF0B1220),
            surfaceRaised = Color(0xFF131E2E),
            surfaceElevated = Color(0xFF1A283C),
            surfaceSunken = Color(0xFF04070D),
            card = Color(0xFF0F1827),
            glassSurface = Color(0xB8141E2D),
            glassBorder = Color(0x4DA9B7CB),
            edgeHighlight = Color(0x33FFFFFF),
            textPrimary = Color(0xFFE8EDF5),
            textSecondary = Color(0xFFB7C4D6),
            textMuted = Color(0xFF8A9CB4),
            accent = set.dark,
            accentPressed = set.darkPressed,
            accentContainer = set.darkContainer,
            accentSecondary = Color(0xFF789BFF),
            onAccent = Color(0xFF0B1018),
            success = Color(0xFF6FD6A8),
            warning = Color(0xFFE9C07A),
            error = Color(0xFFF08A93),
            onError = Color(0xFF1B0B10),
            successContainer = Color(0xFF12301F),
            warningContainer = Color(0xFF33260F),
            errorContainer = Color(0xFF3A161C),
            divider = Color(0xFF1E2B3D),
            border = Color(0xFF2A3B52),
            focus = Color(0xFF9DB8FF),
            disabledSurface = Color(0xFF18212F),
            disabledContent = Color(0xFF63738A),
            scrim = Color(0xE6050810),
            metallic = Color(0xFFA3B2C6),
            ambientPrimary = Color(0x3D6FA8FF),
            ambientSecondary = Color(0x2E9C86F5),
            auroraIce = Color(0xFF8FB6FF),
            auroraViolet = Color(0xFFB9A7FF),
            accentGlow = Color(0x4D789BFF),
            mediaScrim = Color(0xE6050810),
            textOnMedia = Color(0xFFF4F7FC)
        )
    } else {
        OsColors(
            isDark = false,
            background = Color(0xFFEDF2F9),
            backgroundGlow = Color(0xFFE1EAF7),
            surface = Color(0xFFFFFFFF),
            surfaceRaised = Color(0xFFF1F5FB),
            surfaceElevated = Color(0xFFE3EAF5),
            surfaceSunken = Color(0xFFDDE5F1),
            card = Color(0xFFFFFFFF),
            glassSurface = Color(0xF2FFFFFF),
            glassBorder = Color(0x26182332),
            edgeHighlight = Color(0xE6FFFFFF),
            textPrimary = Color(0xFF0B1420),
            textSecondary = Color(0xFF344154),
            textMuted = Color(0xFF54637A),
            accent = set.light,
            accentPressed = set.lightPressed,
            accentContainer = set.lightContainer,
            accentSecondary = Color(0xFF2F62E0),
            onAccent = Color(0xFFFFFFFF),
            success = Color(0xFF137A50),
            warning = Color(0xFF8A5A12),
            error = Color(0xFFB3261E),
            onError = Color(0xFFFFFFFF),
            successContainer = Color(0xFFDDF3E8),
            warningContainer = Color(0xFFFBEDD4),
            errorContainer = Color(0xFFFBE2E1),
            divider = Color(0xFFDCE4EF),
            border = Color(0xFFC9D5E4),
            focus = Color(0xFF2F62E0),
            disabledSurface = Color(0xFFE7ECF3),
            disabledContent = Color(0xFF8A97A8),
            scrim = Color(0xB30A0F18),
            metallic = Color(0xFF64748B),
            ambientPrimary = Color(0x245B8DEF),
            ambientSecondary = Color(0x1F9B7FEF),
            auroraIce = Color(0xFF2F62E0),
            auroraViolet = Color(0xFF6A50D6),
            accentGlow = Color(0x26789BFF),
            mediaScrim = Color(0xB30A0F18),
            textOnMedia = Color(0xFFFFFFFF)
        )
    }
}

val LocalOsColors = staticCompositionLocalOf { osColors(isDark = true, accent = OsAccent.VIOLET) }
val LocalOsDensity = staticCompositionLocalOf { OsDensity.COMFORTABLE }
val LocalOsMotion = staticCompositionLocalOf { OsMotion.FULL }

/**
 * Façade over [LocalOsColors]. Property names stay compatible with the OS 2.x screens so a
 * palette change propagates without per-screen rewrites, while new AURORA roles are
 * additive.
 */
object OsPalette {
    val background: Color @Composable get() = LocalOsColors.current.background
    val backgroundGlow: Color @Composable get() = LocalOsColors.current.backgroundGlow
    val surface: Color @Composable get() = LocalOsColors.current.surface
    val surfaceRaised: Color @Composable get() = LocalOsColors.current.surfaceRaised
    val surfaceElevated: Color @Composable get() = LocalOsColors.current.surfaceElevated
    val surfaceSunken: Color @Composable get() = LocalOsColors.current.surfaceSunken
    val card: Color @Composable get() = LocalOsColors.current.card
    val glassSurface: Color @Composable get() = LocalOsColors.current.glassSurface
    val glassBorder: Color @Composable get() = LocalOsColors.current.glassBorder
    val edgeHighlight: Color @Composable get() = LocalOsColors.current.edgeHighlight
    val textPrimary: Color @Composable get() = LocalOsColors.current.textPrimary
    val textSecondary: Color @Composable get() = LocalOsColors.current.textSecondary
    val textMuted: Color @Composable get() = LocalOsColors.current.textMuted
    val accent: Color @Composable get() = LocalOsColors.current.accent
    val accentPressed: Color @Composable get() = LocalOsColors.current.accentPressed
    val accentContainer: Color @Composable get() = LocalOsColors.current.accentContainer
    val accentSecondary: Color @Composable get() = LocalOsColors.current.accentSecondary
    val onAccent: Color @Composable get() = LocalOsColors.current.onAccent
    val success: Color @Composable get() = LocalOsColors.current.success
    val warning: Color @Composable get() = LocalOsColors.current.warning
    val error: Color @Composable get() = LocalOsColors.current.error
    val onError: Color @Composable get() = LocalOsColors.current.onError
    val successContainer: Color @Composable get() = LocalOsColors.current.successContainer
    val warningContainer: Color @Composable get() = LocalOsColors.current.warningContainer
    val errorContainer: Color @Composable get() = LocalOsColors.current.errorContainer
    val divider: Color @Composable get() = LocalOsColors.current.divider
    val border: Color @Composable get() = LocalOsColors.current.border
    val focus: Color @Composable get() = LocalOsColors.current.focus
    val disabledSurface: Color @Composable get() = LocalOsColors.current.disabledSurface
    val disabledContent: Color @Composable get() = LocalOsColors.current.disabledContent
    val scrim: Color @Composable get() = LocalOsColors.current.scrim
    val metallic: Color @Composable get() = LocalOsColors.current.metallic
    val ambientPrimary: Color @Composable get() = LocalOsColors.current.ambientPrimary
    val ambientSecondary: Color @Composable get() = LocalOsColors.current.ambientSecondary
    val auroraIce: Color @Composable get() = LocalOsColors.current.auroraIce
    val auroraViolet: Color @Composable get() = LocalOsColors.current.auroraViolet
    val accentGlow: Color @Composable get() = LocalOsColors.current.accentGlow
    val mediaScrim: Color @Composable get() = LocalOsColors.current.mediaScrim
    val textOnMedia: Color @Composable get() = LocalOsColors.current.textOnMedia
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

/**
 * Persian-first type scale. Line heights are deliberately generous: Persian ascenders,
 * descenders and diacritics need more vertical room than Latin text at the same size.
 * The family falls back to the platform Persian face (Noto Naskh/Vazirmatn when present).
 */
private fun osTypography(): Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 38.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 32.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 38.sp,
        letterSpacing = 0.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 35.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 31.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 27.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 23.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 21.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 22.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 10.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    )
)

private val OsShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/**
 * Resolved system-bar treatment. Both themes paint the bars with the app background and
 * flip the icon polarity, so light mode never gets dark icons on the platform's black
 * `Theme.Material` status bar.
 */
data class OsSystemBarStyle(val colorArgb: Int, val useDarkIcons: Boolean)

object OsSystemBars {
    /**
     * [darkContentBehindBars] is raised by screens that paint black content edge-to-edge (the
     * player). Light icons are then required even in light mode, where the default style would
     * ask for dark icons on a black surface.
     */
    fun style(colors: OsColors, darkContentBehindBars: Boolean = false): OsSystemBarStyle =
        if (darkContentBehindBars) {
            OsSystemBarStyle(colorArgb = android.graphics.Color.BLACK, useDarkIcons = false)
        } else {
            OsSystemBarStyle(colorArgb = colors.background.toArgb(), useDarkIcons = !colors.isDark)
        }
}

/**
 * Process-wide flag for screens that draw dark content behind the system bars.
 *
 * The player is the only such screen. A counter keeps nested hosts (portrait player inside the
 * shell, fullscreen surface) from clearing the flag while another one is still composed.
 */
object OsSystemBarsOverlay {
    var darkContentBehindBars by mutableStateOf(false)
        private set

    private var hosts = 0

    fun enter() {
        hosts += 1
        darkContentBehindBars = true
    }

    fun exit() {
        hosts = (hosts - 1).coerceAtLeast(0)
        darkContentBehindBars = hosts > 0
    }

    /** Test-only reset so a leaked host cannot poison later assertions. */
    internal fun reset() {
        hosts = 0
        darkContentBehindBars = false
    }
}

@Composable
private fun materialColorScheme(colors: OsColors) = if (colors.isDark) {
    darkColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.accentContainer,
        onPrimaryContainer = colors.textPrimary,
        secondary = colors.accentSecondary,
        onSecondary = colors.onAccent,
        secondaryContainer = colors.surfaceRaised,
        onSecondaryContainer = colors.textPrimary,
        tertiary = colors.metallic,
        background = colors.background,
        onBackground = colors.textPrimary,
        surface = colors.surface,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.surfaceRaised,
        onSurfaceVariant = colors.textSecondary,
        surfaceContainerLowest = colors.surfaceSunken,
        surfaceContainerLow = colors.surface,
        surfaceContainer = colors.surfaceRaised,
        surfaceContainerHigh = colors.surfaceElevated,
        surfaceContainerHighest = colors.surfaceElevated,
        error = colors.error,
        onError = colors.onError,
        errorContainer = colors.errorContainer,
        onErrorContainer = colors.textPrimary,
        outline = colors.border,
        outlineVariant = colors.divider,
        scrim = colors.scrim,
        surfaceTint = Color.Transparent
    )
} else {
    lightColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.accentContainer,
        onPrimaryContainer = colors.textPrimary,
        secondary = colors.accentSecondary,
        onSecondary = colors.onAccent,
        secondaryContainer = colors.surfaceRaised,
        onSecondaryContainer = colors.textPrimary,
        tertiary = colors.metallic,
        background = colors.background,
        onBackground = colors.textPrimary,
        surface = colors.surface,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.surfaceRaised,
        onSurfaceVariant = colors.textSecondary,
        surfaceContainerLowest = colors.surfaceSunken,
        surfaceContainerLow = colors.surface,
        surfaceContainer = colors.surfaceRaised,
        surfaceContainerHigh = colors.surfaceElevated,
        surfaceContainerHighest = colors.surfaceElevated,
        error = colors.error,
        onError = colors.onError,
        errorContainer = colors.errorContainer,
        onErrorContainer = colors.textPrimary,
        outline = colors.border,
        outlineVariant = colors.divider,
        scrim = colors.scrim,
        surfaceTint = Color.Transparent
    )
}

/**
 * Applies the AURORA visual system. [appearance] is hoisted by the activity so a preference
 * change recomposes every screen at once.
 *
 * The app's internal language is Persian, so the root layout direction is RTL. Set
 * [forceRtl] to `false` only for a deliberately LTR host; the palette and typography are
 * unaffected.
 */
@Composable
fun OsTheme(
    appearance: OsAppearance = OsAppearance.DEFAULT,
    systemDarkTheme: Boolean = isSystemInDarkTheme(),
    systemAnimatorScale: Float = 1f,
    forceRtl: Boolean = true,
    /** AGS presentation tuning: ambient glow, glass translucency and an extra reduced-motion flag. */
    graphics: OsGraphicsTuning = OsGraphicsTuning.DEFAULT,
    content: @Composable () -> Unit
) {
    val isDark = when (appearance.themeMode) {
        OsThemeMode.SYSTEM -> systemDarkTheme
        OsThemeMode.LIGHT -> false
        OsThemeMode.DARK -> true
    }
    val colors = osColors(isDark = isDark, accent = appearance.accent)
    // The AGS reduced-motion choice is OR-ed with the explicit appearance preference, so a
    // profile can only ever *reduce* motion; it can never force animation the user turned off.
    val motion = OsMotion.resolve(appearance.reducedMotion || graphics.reduceMotion, systemAnimatorScale)
    val view = LocalView.current
    val activityWindow = view.context.findActivity()?.window
    // Read here so a screen raising the dark-content flag recomposes this effect immediately.
    val darkContentBehindBars = OsSystemBarsOverlay.darkContentBehindBars
    DisposableEffect(activityWindow, isDark, colors.background, darkContentBehindBars) {
        activityWindow?.let { window ->
            val barStyle = OsSystemBars.style(colors, darkContentBehindBars)
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = barStyle.useDarkIcons
            controller.isAppearanceLightNavigationBars = barStyle.useDarkIcons
            @Suppress("DEPRECATION")
            window.statusBarColor = barStyle.colorArgb
            @Suppress("DEPRECATION")
            window.navigationBarColor = barStyle.colorArgb
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            // Match the window behind Compose so light mode never flashes the platform's
            // dark Theme.Material background during startup or activity recreation.
            window.setBackgroundDrawable(barStyle.colorArgb.toDrawable())
        }
        onDispose { }
    }
    CompositionLocalProvider(
        LocalOsColors provides colors,
        LocalOsDensity provides appearance.density,
        LocalOsMotion provides motion,
        LocalOsGraphics provides graphics,
        LocalLayoutDirection provides if (forceRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme(colors),
            typography = osTypography(),
            shapes = OsShapes,
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Pure WCAG contrast math so palette choices are unit-testable without a device. */
object OsContrast {
    fun relativeLuminance(color: Color): Double {
        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    fun ratio(foreground: Color, background: Color): Double {
        val a = relativeLuminance(foreground)
        val b = relativeLuminance(background)
        val lighter = maxOf(a, b)
        val darker = minOf(a, b)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
