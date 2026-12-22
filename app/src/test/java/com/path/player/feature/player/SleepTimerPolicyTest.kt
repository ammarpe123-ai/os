package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerPolicyTest {
    @Test
    fun `starting a fixed timer sets a deadline in the future`() {
        val now = 1_000_000L
        val state = SleepTimerPolicy.start(SleepTimerOption.MINUTES_15, now)

        assertTrue(state.isActive)
        assertFalse(state.isEndOfVideo)
        assertEquals(now + 15 * 60_000L, state.deadlineEpochMs)
        assertEquals(15 * 60_000L, SleepTimerPolicy.remainingMs(state, now))
    }

    @Test
    fun `end of video timer has no wall-clock deadline`() {
        val state = SleepTimerPolicy.start(SleepTimerOption.END_OF_VIDEO, 5L)

        assertTrue(state.isActive)
        assertTrue(state.isEndOfVideo)
        assertNull(state.deadlineEpochMs)
        assertNull(SleepTimerPolicy.remainingMs(state, 5L))
        assertFalse(SleepTimerPolicy.shouldPause(state, Long.MAX_VALUE))
    }

    @Test
    fun `fixed timer pauses once the deadline passes`() {
        val state = SleepTimerPolicy.start(SleepTimerOption.MINUTES_5, 0L)

        assertFalse(SleepTimerPolicy.shouldPause(state, 299_999L))
        assertTrue(SleepTimerPolicy.shouldPause(state, 300_000L))
        assertTrue(SleepTimerPolicy.shouldPause(state, 400_000L))
    }

    @Test
    fun `remaining time never goes negative`() {
        val state = SleepTimerPolicy.start(SleepTimerOption.MINUTES_5, 0L)
        assertEquals(0L, SleepTimerPolicy.remainingMs(state, 999_999L))
    }

    @Test
    fun `cancel clears the timer`() {
        val state = SleepTimerPolicy.cancel()
        assertFalse(state.isActive)
        assertFalse(SleepTimerPolicy.shouldPause(state, Long.MAX_VALUE))
        assertNull(SleepTimerPolicy.statusLabel(state, 0L))
    }

    @Test
    fun `status label shows remaining clock for fixed timers`() {
        val state = SleepTimerPolicy.start(SleepTimerOption.MINUTES_5, 0L)
        val label = SleepTimerPolicy.statusLabel(state, 0L)
        assertTrue(label != null && label.contains("خواب"))
        assertTrue(label != null && label.contains("5:00"))
    }

    @Test
    fun `status label explains end-of-video mode`() {
        val state = SleepTimerPolicy.start(SleepTimerOption.END_OF_VIDEO, 0L)
        assertEquals("خواب: پایان ویدیو", SleepTimerPolicy.statusLabel(state, 0L))
    }

    @Test
    fun `service scheduling delay is clamped at zero`() {
        assertEquals(60_000L, SleepTimerScheduler.delayUntil(deadlineEpochMs = 60_000L, nowEpochMs = 0L))
        assertEquals(0L, SleepTimerScheduler.delayUntil(deadlineEpochMs = 60_000L, nowEpochMs = 90_000L))
        // A timer that already expired while the Activity was stopped must fire immediately.
        assertEquals(0L, SleepTimerPolicy.remainingMs(
            SleepTimerPolicy.start(SleepTimerOption.MINUTES_5, 0L),
            10 * 60_000L
        )?.let { SleepTimerScheduler.delayUntil(it, 0L) })
    }

    @Test
    fun `end of video timer stops when a queue auto advances`() {
        val state = SleepTimerPolicy.start(SleepTimerOption.END_OF_VIDEO, 0L)

        // A non-final item never reports STATE_ENDED; the auto-advance must still stop it.
        assertTrue(
            SleepTimerPolicy.shouldStopAtEndOfVideo(
                state,
                autoAdvanced = true,
                playbackEnded = false
            )
        )
        // The final item reaching STATE_ENDED also stops.
        assertTrue(
            SleepTimerPolicy.shouldStopAtEndOfVideo(
                state,
                autoAdvanced = false,
                playbackEnded = true
            )
        )
    }

    @Test
    fun `end of video timer ignores transitions it did not trigger`() {
        val state = SleepTimerPolicy.start(SleepTimerOption.END_OF_VIDEO, 0L)
        // Neither an auto-advance nor a real end has happened yet.
        assertFalse(
            SleepTimerPolicy.shouldStopAtEndOfVideo(
                state,
                autoAdvanced = false,
                playbackEnded = false
            )
        )
    }

    @Test
    fun `fixed and cancelled timers never stop on a queue advance`() {
        val fixed = SleepTimerPolicy.start(SleepTimerOption.MINUTES_5, 0L)
        assertFalse(
            SleepTimerPolicy.shouldStopAtEndOfVideo(fixed, autoAdvanced = true, playbackEnded = true)
        )
        assertFalse(
            SleepTimerPolicy.shouldStopAtEndOfVideo(
                SleepTimerState.INACTIVE,
                autoAdvanced = true,
                playbackEnded = true
            )
        )
    }

    @Test
    fun `storage values round-trip`() {
        SleepTimerOption.entries.forEach { option ->
            assertEquals(option, SleepTimerOption.fromStorage(option.storageValue))
        }
        assertNull(SleepTimerOption.fromStorage("90"))
    }
}
