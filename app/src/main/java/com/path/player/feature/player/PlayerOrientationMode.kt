package com.path.player.feature.player

import android.content.pm.ActivityInfo

/** User-selected screen orientation while the immersive player is open. */
internal enum class PlayerOrientationMode(
    val storageValue: String,
    val label: String,
    val requestedOrientation: Int
) {
    SYSTEM("system", "هماهنگ با تنظیمات گوشی", ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED),
    PORTRAIT("portrait", "عمودی", ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),
    LANDSCAPE("landscape", "افقی", ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE),
    SENSOR("sensor", "چرخش خودکار حسگر", ActivityInfo.SCREEN_ORIENTATION_SENSOR);

    companion object {
        fun fromStoredValue(value: String?): PlayerOrientationMode =
            entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

/** Manual orientation overrides are scoped to immersive playback only. */
internal fun requestedOrientationFor(
    isFullscreen: Boolean,
    mode: PlayerOrientationMode
): Int = if (isFullscreen) {
    mode.requestedOrientation
} else {
    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
}
