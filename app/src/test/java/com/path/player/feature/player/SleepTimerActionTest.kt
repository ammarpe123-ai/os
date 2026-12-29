package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The wire actions [SleepTimerReceiver] accepts. Only the four namespaced actions are routed;
 * everything else (a foreign string, a null action, a bare class start) is ignored instead of
 * being interpreted.
 */
class SleepTimerActionTest {

    @Test
    fun `the four app actions map to commands`() {
        assertEquals(SleepTimerAction.ARM, SleepTimerAction.fromAction(SleepTimerScheduler.ACTION_ARM))
        assertEquals(SleepTimerAction.CANCEL, SleepTimerAction.fromAction(SleepTimerScheduler.ACTION_CANCEL))
        assertEquals(SleepTimerAction.EXPIRED, SleepTimerAction.fromAction(SleepTimerScheduler.ACTION_EXPIRED))
        assertEquals(SleepTimerAction.PAUSE, SleepTimerAction.fromAction(SleepTimerScheduler.ACTION_PAUSE))
    }

    @Test
    fun `unknown and missing actions are ignored`() {
        assertNull(SleepTimerAction.fromAction(null))
        assertNull(SleepTimerAction.fromAction(""))
        assertNull(SleepTimerAction.fromAction("com.path.player.action.SLEEP_TIMER"))
        assertNull(SleepTimerAction.fromAction("com.path.player.action.SLEEP_TIMER_PAUSE_"))
        assertNull(SleepTimerAction.fromAction("com.example.action.SLEEP_TIMER_PAUSE"))
        assertNull(SleepTimerAction.fromAction("sleep_timer_pause"))
    }

    @Test
    fun `every action is namespaced to this package and distinct`() {
        val actions = SleepTimerAction.entries.map { it.wireAction }
        assertEquals(actions.size, actions.toSet().size)
        assertTrue(
            "every sleep-timer action must stay in the app namespace",
            actions.all { it.startsWith("com.path.player.action.") }
        )
    }
}
