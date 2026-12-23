package com.path.player.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * OS 6.0 product identity.
 *
 * PRISM is the name of the OS 6.0 visual generation: one calm obsidian surface, a single
 * refracted accent sweep (ice → accent → violet), and Persian-first headers. It is a
 * presentation layer only — it never changes capability claims, storage or playback.
 *
 * The installed Android build still reports its own `versionName`; this object describes the
 * product generation the UI belongs to, so the two are shown separately and never conflated.
 */
object OsIdentity {
    const val BRAND = "OS"
    const val GENERATION = "6.0"
    const val CODENAME = "PRISM"
    const val PRODUCT_NAME = "OS 6.0 · PRISM"
    const val TAGLINE_FA = "رسانه، زیرنویس و هوش — خصوصی و روی دستگاه"

    /** Persian eyebrows replace the previous English ones on top-level surfaces. */
    const val EYEBROW_HOME = "مرکز رسانهٔ تو"
    const val EYEBROW_LIBRARY = "کتابخانهٔ محلی"
    const val EYEBROW_INTELLIGENCE = "هوش رسانه‌ای"
    const val EYEBROW_SETTINGS = "تنظیمات و کنترل"
    const val EYEBROW_STUDIO = "مدیریت و ابزارها"

    /** Short, truthful sentence used wherever the generation is introduced. */
    const val IDENTITY_LINE_FA = "نسل ۶ رابط OS — موج عدسی، سطح مات، خوانایی فارسی"
}

/**
 * The single refracted accent sweep. It is static (no animation) so it stays cheap and never
 * competes with media. Dark mode gets a brighter sweep; light mode keeps a deeper, printable
 * contrast.
 */
@Composable
fun osPrismBrush(): Brush {
    val colors = LocalOsColors.current
    return if (colors.isDark) {
        Brush.linearGradient(
            listOf(colors.auroraIce, colors.accent, colors.auroraViolet)
        )
    } else {
        Brush.linearGradient(
            listOf(colors.accentSecondary, colors.accent, colors.auroraViolet)
        )
    }
}

/** Edge sweep for separators and selected indicators; fades to transparent at the end. */
@Composable
fun osPrismEdgeBrush(): Brush {
    val colors = LocalOsColors.current
    return Brush.horizontalGradient(
        listOf(colors.auroraIce.copy(alpha = 0.55f), colors.accent.copy(alpha = 0.35f), Color.Transparent)
    )
}
