package com.path.player.feature.player

/**
 * Starting point for the vertical brightness gesture.
 *
 * The window reports a brightness override only when this app already set one; otherwise it
 * reports `WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE` (a negative value) and the screen
 * follows the system setting. Starting from a hard-coded midpoint would jump the display on the
 * first swipe, so the real system level is used and the midpoint is only a last resort.
 */
object ScreenBrightnessPolicy {
    /** `Settings.System.SCREEN_BRIGHTNESS` is documented in the 0..255 range. */
    const val SYSTEM_MAX = 255
    const val FALLBACK_LEVEL = 0.5f

    /** Null when the setting is unreadable or outside the documented range. */
    fun normalizedSystemBrightness(setting: Int): Float? =
        setting.takeIf { it in 0..SYSTEM_MAX }?.let { it / SYSTEM_MAX.toFloat() }

    fun startLevel(windowOverride: Float, systemBrightness: Int): Float =
        windowOverride.takeIf { it >= 0f && it.isFinite() }?.coerceIn(0f, 1f)
            ?: normalizedSystemBrightness(systemBrightness)
            ?: FALLBACK_LEVEL
}
