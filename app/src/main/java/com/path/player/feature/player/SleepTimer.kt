package com.path.player.feature.player

import com.path.player.designsystem.OsBidiText

/** Fixed-duration sleep timer choices plus "stop when the current video ends". */
enum class SleepTimerOption(
    val storageValue: String,
    val minutes: Int?,
    val label: String
) {
    MINUTES_5("5", 5, "۵ دقیقه"),
    MINUTES_10("10", 10, "۱۰ دقیقه"),
    MINUTES_15("15", 15, "۱۵ دقیقه"),
    MINUTES_30("30", 30, "۳۰ دقیقه"),
    MINUTES_45("45", 45, "۴۵ دقیقه"),
    MINUTES_60("60", 60, "۶۰ دقیقه"),
    END_OF_VIDEO("end", null, "پایان این ویدیو");

    companion object {
        fun fromStorage(value: String?): SleepTimerOption? =
            entries.firstOrNull { it.storageValue == value }
    }
}

/**
 * Active sleep timer. [deadlineEpochMs] is null for [SleepTimerOption.END_OF_VIDEO], where
 * the timer fires when playback reaches the end instead of at a wall-clock time.
 */
data class SleepTimerState(
    val option: SleepTimerOption? = null,
    val deadlineEpochMs: Long? = null
) {
    val isActive: Boolean get() = option != null
    val isEndOfVideo: Boolean get() = option == SleepTimerOption.END_OF_VIDEO

    companion object {
        val INACTIVE = SleepTimerState()
    }
}

/**
 * Pure sleep-timer rules. The UI supplies the current clock and only pauses playback when
 * [shouldPause] returns true, so the policy stays testable without Android timers.
 */
object SleepTimerPolicy {
    fun start(option: SleepTimerOption, nowEpochMs: Long): SleepTimerState = SleepTimerState(
        option = option,
        deadlineEpochMs = option.minutes?.let { nowEpochMs + it * 60_000L }
    )

    fun cancel(): SleepTimerState = SleepTimerState.INACTIVE

    /** Remaining wall-clock time, or null when inactive or an end-of-video timer. */
    fun remainingMs(state: SleepTimerState, nowEpochMs: Long): Long? {
        val deadline = state.deadlineEpochMs ?: return null
        return (deadline - nowEpochMs).coerceAtLeast(0L)
    }

    fun shouldPause(state: SleepTimerState, nowEpochMs: Long): Boolean {
        val deadline = state.deadlineEpochMs ?: return false
        return nowEpochMs >= deadline
    }

    /**
     * True when an end-of-video timer must stop playback at the current item's boundary.
     *
     * [autoAdvanced] is true when the player moved to the next queue item on its own. A
     * finished item that is not the last one never reports `STATE_ENDED` — ExoPlayer
     * auto-advances instead — so a `STATE_ENDED`-only check would let a whole playlist keep
     * playing. [playbackEnded] is true when the final item reaches `STATE_ENDED`.
     */
    fun shouldStopAtEndOfVideo(
        state: SleepTimerState,
        autoAdvanced: Boolean,
        playbackEnded: Boolean
    ): Boolean = state.isEndOfVideo && (autoAdvanced || playbackEnded)

    /** Compact Persian label for the active timer, e.g. "خواب: ۱۲:۳۴". */
    fun statusLabel(state: SleepTimerState, nowEpochMs: Long): String? {
        val option = state.option ?: return null
        if (state.isEndOfVideo) return "خواب: پایان ویدیو"
        val remaining = remainingMs(state, nowEpochMs) ?: return null
        return "خواب: ${OsBidiText.clock(remaining)}"
    }
}
