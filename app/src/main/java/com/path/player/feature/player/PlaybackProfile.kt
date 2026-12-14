package com.path.player.feature.player

/**
 * Playback presets for the three common ways people watch. A profile only changes values
 * that are applied to real playback: default speed, the seek step used by the ± buttons,
 * and whether the player should surface the subtitle shortcut first.
 */
enum class PlaybackProfile(
    val storageValue: String,
    val label: String,
    val description: String,
    val defaultSpeed: Float,
    val seekStepMs: Long,
    val subtitleFocused: Boolean
) {
    MOVIE(
        "movie", "فیلم",
        "سرعت عادی، جابه‌جایی ۱۰ ثانیه‌ای و تمرکز روی تصویر",
        defaultSpeed = 1f, seekStepMs = 10_000L, subtitleFocused = false
    ),
    SERIES(
        "series", "سریال",
        "جابه‌جایی ۱۰ ثانیه‌ای برای ردکردن تیتراژ و ادامهٔ سریع قسمت بعد",
        defaultSpeed = 1f, seekStepMs = 10_000L, subtitleFocused = true
    ),
    LEARNING(
        "learning", "آموزشی",
        "گام‌های کوتاه‌تر ۵ ثانیه‌ای و سرعت کمی کندتر برای یادداشت‌برداری",
        defaultSpeed = 0.75f, seekStepMs = 5_000L, subtitleFocused = true
    ),
    CUSTOM(
        "custom", "سفارشی",
        "تنظیم‌های فعلی خودت را نگه می‌دارد و چیزی را بازنویسی نمی‌کند",
        defaultSpeed = 1f, seekStepMs = 10_000L, subtitleFocused = false
    );

    companion object {
        fun fromStorage(value: String?): PlaybackProfile =
            entries.firstOrNull { it.storageValue == value } ?: MOVIE
    }
}

/** Pure profile rules shared by the player and the settings screen. */
object PlaybackProfilePolicy {
    fun seekStepMs(profile: PlaybackProfile): Long = profile.seekStepMs

    /**
     * Speed to apply when the user actively switches to [profile]. Custom keeps the
     * caller's current speed so switching to it never surprises the viewer.
     */
    fun speedOnSelect(profile: PlaybackProfile, currentSpeed: Float): Float =
        if (profile == PlaybackProfile.CUSTOM) currentSpeed else profile.defaultSpeed

    /** Speed to apply when a new video opens. Custom leaves the last speed untouched. */
    fun speedOnOpen(profile: PlaybackProfile, lastSpeed: Float): Float =
        if (profile == PlaybackProfile.CUSTOM) lastSpeed else profile.defaultSpeed
}
