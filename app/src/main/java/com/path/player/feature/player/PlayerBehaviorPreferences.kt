package com.path.player.feature.player

import com.path.player.designsystem.OsPreferenceStore

/**
 * Size of the on-screen playback controls. Larger targets help one-handed use and
 * accessibility; compact targets leave more of the frame visible.
 */
enum class OsPlayerControlScale(
    val storageValue: String,
    val label: String,
    /** Multiplier applied to control icons and touch targets. */
    val factor: Float
) {
    COMPACT("compact", "کوچک", 0.85f),
    STANDARD("standard", "متعادل", 1f),
    LARGE("large", "بزرگ", 1.25f);

    companion object {
        fun fromStorage(value: String?): OsPlayerControlScale =
            entries.firstOrNull { it.storageValue == value } ?: STANDARD
    }
}

/** Which touch gestures the player recognises. Double-tap seeking follows the seek flags. */
enum class OsGestureMode(val storageValue: String, val label: String, val description: String) {
    ALL("all", "همه", "سوایپ افقی برای جابه‌جایی، کشیدن عمودی برای صدا و روشنایی، و دوتایی‌زدن"),
    SEEK_ONLY("seek_only", "فقط جابه‌جایی", "سوایپ افقی و دوتایی‌زدن؛ کنترل عمودی صدا و روشنایی غیرفعال"),
    VERTICAL_ONLY("vertical_only", "فقط صدا و روشنایی", "کشیدن عمودی؛ سوایپ افقی و دوتایی‌زدن غیرفعال"),
    NONE("none", "بدون حرکت", "همهٔ حرکت‌های صفحه لمسی غیرفعال؛ از دکمه‌ها استفاده کن");

    val allowsSwipeSeek: Boolean get() = this == ALL || this == SEEK_ONLY
    val allowsVerticalGestures: Boolean get() = this == ALL || this == VERTICAL_ONLY
    val allowsDoubleTapSeek: Boolean get() = this == ALL || this == SEEK_ONLY

    companion object {
        fun fromStorage(value: String?): OsGestureMode =
            entries.firstOrNull { it.storageValue == value } ?: ALL
    }
}

/**
 * Persisted playback behaviour that is independent from the visual appearance model.
 * Everything here is applied to real player behaviour, never shown as a decorative toggle.
 */
data class PlayerBehaviorPreferences(
    val controlScale: OsPlayerControlScale = OsPlayerControlScale.STANDARD,
    val gestureMode: OsGestureMode = OsGestureMode.ALL,
    val oneHandMode: Boolean = false,
    val autoHideControls: Boolean = true,
    /** Seconds the overlay stays visible after the last interaction. */
    val autoHideDelaySeconds: Int = DEFAULT_AUTO_HIDE_SECONDS,
    val keepScreenOn: Boolean = true,
    val defaultSleepTimerMinutes: Int = 30
) {
    companion object {
        val DEFAULT = PlayerBehaviorPreferences()

        const val DEFAULT_AUTO_HIDE_SECONDS = 7
        val autoHideDelayOptionsSeconds: List<Int> = listOf(4, 7, 10)

        val sleepTimerMinuteOptions: List<Int> = listOf(5, 10, 15, 30, 45, 60)

        fun sanitizeAutoHideSeconds(seconds: Int): Int =
            if (seconds in autoHideDelayOptionsSeconds) seconds else DEFAULT_AUTO_HIDE_SECONDS

        fun sanitizeSleepTimerMinutes(minutes: Int): Int =
            if (minutes in sleepTimerMinuteOptions) minutes else DEFAULT.defaultSleepTimerMinutes
    }
}

class PlayerBehaviorStore(private val store: OsPreferenceStore) {
    fun load(): PlayerBehaviorPreferences = PlayerBehaviorPreferences(
        controlScale = OsPlayerControlScale.fromStorage(store.getString(KEY_CONTROL_SCALE, null)),
        gestureMode = OsGestureMode.fromStorage(store.getString(KEY_GESTURE_MODE, null)),
        oneHandMode = store.getBoolean(KEY_ONE_HAND, false),
        autoHideControls = store.getBoolean(KEY_AUTO_HIDE, true),
        autoHideDelaySeconds = PlayerBehaviorPreferences.sanitizeAutoHideSeconds(
            store.getString(KEY_AUTO_HIDE_SECONDS, null)?.toIntOrNull()
                ?: PlayerBehaviorPreferences.DEFAULT.autoHideDelaySeconds
        ),
        keepScreenOn = store.getBoolean(KEY_KEEP_SCREEN_ON, true),
        defaultSleepTimerMinutes = PlayerBehaviorPreferences.sanitizeSleepTimerMinutes(
            store.getString(KEY_SLEEP_TIMER_MINUTES, null)?.toIntOrNull()
                ?: PlayerBehaviorPreferences.DEFAULT.defaultSleepTimerMinutes
        )
    )

    fun save(preferences: PlayerBehaviorPreferences) {
        store.putString(KEY_CONTROL_SCALE, preferences.controlScale.storageValue)
        store.putString(KEY_GESTURE_MODE, preferences.gestureMode.storageValue)
        store.putBoolean(KEY_ONE_HAND, preferences.oneHandMode)
        store.putBoolean(KEY_AUTO_HIDE, preferences.autoHideControls)
        store.putString(KEY_AUTO_HIDE_SECONDS, preferences.autoHideDelaySeconds.toString())
        store.putBoolean(KEY_KEEP_SCREEN_ON, preferences.keepScreenOn)
        store.putString(KEY_SLEEP_TIMER_MINUTES, preferences.defaultSleepTimerMinutes.toString())
    }

    companion object {
        const val PREFERENCES_NAME = "os_player_behavior"
        const val KEY_CONTROL_SCALE = "control_scale"
        const val KEY_GESTURE_MODE = "gesture_mode"
        const val KEY_ONE_HAND = "one_hand_mode"
        const val KEY_AUTO_HIDE = "auto_hide_controls"
        const val KEY_AUTO_HIDE_SECONDS = "auto_hide_seconds"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        const val KEY_SLEEP_TIMER_MINUTES = "sleep_timer_minutes"
    }
}
