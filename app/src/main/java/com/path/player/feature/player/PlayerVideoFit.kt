package com.path.player.feature.player

import androidx.media3.ui.AspectRatioFrameLayout

/**
 * The player's own video-fit (Media3 resize mode) preference.
 *
 * This is the single owner of the setting: it lives in the player preference file and is edited
 * only from the player overlay and Settings. The AGS graphics profiles deliberately have no
 * access to it, so activating a profile can never move, crop or zoom the video.
 */
object PlayerVideoFit {

    const val PREFERENCES_NAME = "os_player_settings"
    const val KEY_RESIZE_MODE = "resize_mode"

    /** Every mode the app exposes, in Settings order. */
    val supported: List<Int> = listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT,
        AspectRatioFrameLayout.RESIZE_MODE_FILL,
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
        AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH,
        AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
    )

    /** Unknown stored values fall back to FIT rather than inventing a mode. */
    fun normalize(mode: Int): Int =
        if (mode in supported) mode else AspectRatioFrameLayout.RESIZE_MODE_FIT

    /** The overlay button's short cycle: fit → fill → zoom → fit. */
    fun next(mode: Int): Int = when (normalize(mode)) {
        AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }
}
