package com.path.player.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * AURORA 3.0 chrome tokens for surfaces painted over media.
 *
 * The player is the one place in OS where the backdrop is not the app surface: it is video or
 * a black stage. Chrome there must therefore ignore the light/dark surface roles and stay a
 * light-on-dark layer in both themes, otherwise light mode would draw a white pill on a white
 * subtitle-less bright frame and lose the control.
 *
 * Every player overlay reads these tokens instead of literal colours, so the contrast policy
 * is stated once and can be asserted in a JVM test ([OsPlayerChromeContrast]).
 */
data class OsPlayerChrome(
    /** Primary text and icon colour over media. Light in both themes. */
    val content: Color,
    /** Secondary label over media; still passes AA against a black backdrop. */
    val contentMuted: Color,
    /** Top-to-bottom scrim used under the top overlay. */
    val scrimTop: Color,
    /** Opaque end of the vertical scrim under the bottom sheet and top overlay. */
    val scrimBottom: Color,
    /** Small pill/backdrop behind a single icon control over video. */
    val pillContainer: Color,
    /** Accent used for "on" states over media; violet reads on black without glare. */
    val accentOnMedia: Color,
    /** Audio-only stage gradient. */
    val stageTop: Color,
    val stageMiddle: Color,
    val stageBottom: Color,
    /** Letterbox behind video and the PiP window; true black so no light leaks at the edges. */
    val backdrop: Color,
    /** Restrained glows on the audio stage; static, never animated. */
    val stageGlowPrimary: Color,
    val stageGlowSecondary: Color,
    /** Hairline that separates the stage from the transport row. */
    val stageHairline: Color,
    /** Translucent pill behind a status label drawn over video or a dark stage. */
    val overlayPillContainer: Color,
    /** Content colour on [overlayPillContainer]; light in both themes for the same reason. */
    val overlayPillContent: Color
)

/**
 * Chrome is intentionally theme-independent: the media layer is dark in both themes, so a
 * light-mode variant would reduce contrast instead of harmonising with the app surface.
 */
fun osPlayerChromeFor(isDark: Boolean): OsPlayerChrome {
    val content = Color(0xFFF7F9FD)
    return OsPlayerChrome(
        content = content,
        contentMuted = content.copy(alpha = 0.74f),
        scrimTop = Color(0x00000000),
        scrimBottom = Color(0xCC000000),
        pillContainer = Color(0xAA11111A),
        accentOnMedia = if (isDark) Color(0xFFB9A7FF) else Color(0xFFC8BAFF),
        stageTop = Color(0xFF14141F),
        stageMiddle = Color(0xFF090910),
        stageBottom = Color(0xFF050508),
        backdrop = Color(0xFF000000),
        stageGlowPrimary = Color(0x3D3E7BFF),
        stageGlowSecondary = Color(0x1A12C8B8),
        stageHairline = Color(0x1FFFFFFF),
        overlayPillContainer = Color(0x66000000),
        overlayPillContent = content
    )
}

@Composable
fun osPlayerChrome(): OsPlayerChrome = osPlayerChromeFor(LocalOsColors.current.isDark)

/**
 * Pure contrast policy for chrome on media. Kept out of the composables so a build without a
 * device can still prove the overlay stays readable.
 */
object OsPlayerChromeContrast {
    /** The darkest practical backdrop behind chrome: pure black video or the stage bottom. */
    private val DARK_BACKDROP = Color(0xFF000000)

    fun primaryTextRatio(chrome: OsPlayerChrome): Double =
        OsContrast.ratio(chrome.content, DARK_BACKDROP)

    fun mutedTextRatio(chrome: OsPlayerChrome): Double =
        OsContrast.ratio(composite(chrome.content, chrome.contentMuted, DARK_BACKDROP), DARK_BACKDROP)

    fun accentRatio(chrome: OsPlayerChrome): Double =
        OsContrast.ratio(chrome.accentOnMedia, DARK_BACKDROP)

    /** Flattens [foreground] with its alpha over [backdrop] so the ratio is the real one. */
    fun composite(foreground: Color, foregroundWithAlpha: Color, backdrop: Color): Color {
        val alpha = foregroundWithAlpha.alpha
        return Color(
            red = foregroundWithAlpha.red * alpha + backdrop.red * (1f - alpha),
            green = foregroundWithAlpha.green * alpha + backdrop.green * (1f - alpha),
            blue = foregroundWithAlpha.blue * alpha + backdrop.blue * (1f - alpha),
            alpha = 1f
        )
    }
}
