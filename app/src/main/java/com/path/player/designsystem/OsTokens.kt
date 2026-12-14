package com.path.player.designsystem

import androidx.compose.ui.unit.dp

/**
 * Shared spacing, elevation and component-state tokens for OS 2.2. Screens compose from
 * these instead of ad-hoc dp values so density and rhythm stay consistent across the app.
 */
object OsSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp

    /** Compact inner padding for dense rows and chips. */
    val rowHorizontal = 12.dp
    val rowVertical = 8.dp
}

/**
 * Elevation is expressed as surface level + hairline border, not heavy shadows, so the
 * "quiet cinema" identity survives in both themes.
 */
object OsElevation {
    val FLAT = 0.dp
    val RAISED = 1.dp
    val OVERLAY = 3.dp
}

/**
 * Named interaction states used by shared components. A disabled control is never a
 * decorative element: it must reflect a real precondition.
 */
data class OsComponentState(
    val enabled: Boolean = true,
    val selected: Boolean = false,
    val busy: Boolean = false,
    val destructive: Boolean = false
) {
    val interactive: Boolean get() = enabled && !busy
}

/** Visual tokens for compact dashboard tiles and list rows. */
object OsSizing {
    val topBarHeight = 56.dp
    val navBarHeight = 64.dp
    val thumbnailWidth = 112.dp
    val thumbnailHeight = 63.dp
    val heroMinHeight = 132.dp
    val compactTileHeight = 72.dp
    val controlButton = 48.dp
    val iconSmall = 18.dp
    val iconMedium = 20.dp
}
