package com.path.player.designsystem

import androidx.compose.ui.unit.dp

/**
 * AURORA spacing scale. Screens compose from these instead of ad-hoc dp values so the
 * density preference and the visual rhythm stay consistent across every surface.
 */
object OsSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val huge = 40.dp

    /** Compact inner padding for dense rows and chips. */
    val rowHorizontal = 12.dp
    val rowVertical = 8.dp

    /** Gap between a glyph and its label inside a pill, chip or row. */
    val iconGap = 5.dp

    /** Inset of a floating chrome panel from the screen edge. */
    val overlayInset = 12.dp
}

/**
 * Stroke widths. A hairline is a seam, not a border: it stays 1 dp in every density so the
 * layered surfaces keep reading as material rather than as outlined boxes.
 */
object OsStroke {
    val hairline = 1.dp
    val rail = 2.dp
    val focus = 2.dp
}

/**
 * AURORA radius scale. Surfaces use the larger steps, controls the smaller ones, so a
 * floating sheet reads as a distinct layer instead of a slightly rounder card.
 */
object OsRadius {
    val xs = 10.dp
    val sm = 14.dp
    val md = 20.dp
    val lg = 26.dp
    val xl = 32.dp
    val pill = 999.dp

    /**
     * Top corners of a bottom sheet. Pinned as a token so the single shared sheet chrome keeps
     * the exact 28 dp corner the player sheet already shipped with.
     */
    val sheet = 28.dp
}

/**
 * Depth is expressed as surface level + hairline border + restrained edge highlight, not
 * heavy shadows, so the layered "refined spatial" identity survives in both themes.
 */
enum class OsDepth(val elevationDp: Int, val borderAlpha: Float, val highlightAlpha: Float) {
    SUNKEN(0, 0.55f, 0.00f),
    BASE(0, 0.75f, 0.00f),
    RAISED(2, 0.85f, 0.10f),
    ELEVATED(4, 1.00f, 0.16f),
    FLOATING(10, 1.00f, 0.22f)
}

object OsElevation {
    val FLAT = 0.dp
    val RAISED = 1.dp
    val OVERLAY = 3.dp
    val FLOATING = 8.dp
}

/**
 * Glass is deliberately restrained: a low-alpha tint plus a hairline border and a single
 * top edge highlight. There is no realtime blur, so the effect stays cheap on low-end
 * devices and remains readable over video.
 */
object OsGlass {
    const val SURFACE_ALPHA = 0.72f
    const val BORDER_ALPHA = 0.26f
    const val HIGHLIGHT_ALPHA = 0.18f
}

/** Named interaction states used by shared components. */
data class OsComponentState(
    val enabled: Boolean = true,
    val selected: Boolean = false,
    val busy: Boolean = false,
    val destructive: Boolean = false
) {
    val interactive: Boolean get() = enabled && !busy
}

/** Visual tokens for compact dashboard tiles, list rows and navigation. */
object OsSizing {
    val topBarHeight = 60.dp
    val navBarHeight = 72.dp
    val railWidth = 92.dp
    val thumbnailWidth = 112.dp
    val thumbnailHeight = 63.dp
    val heroMinHeight = 132.dp
    val compactTileHeight = 72.dp
    val controlButton = 48.dp
    val iconXSmall = 14.dp
    val iconCompact = 16.dp
    val iconSmall = 18.dp
    val iconMedium = 20.dp
    val iconLarge = 24.dp
    val iconHero = 28.dp
    val avatar = 50.dp
    val statusDot = 8.dp
}

/** Ambient light intensity for the layered app background. */
object OsAmbient {
    const val PRIMARY_ALPHA = 0.20f
    const val SECONDARY_ALPHA = 0.15f
    const val VIGNETTE_ALPHA = 0.35f
}
