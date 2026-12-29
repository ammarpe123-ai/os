package com.path.player.feature.player

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * APEX-03: the sleep timer must be controllable only from inside the app process.
 *
 * The exported playback service no longer interprets `com.path.player.action.SLEEP_TIMER_*`
 * intents, so these in-process commands are the whole control surface. The tests pin the
 * contract the Activity and [SleepTimerReceiver] rely on.
 */
class SleepTimerCommandsTest {

    private class Recorder(private val name: String = "service") : SleepTimerCommands.Target {
        val events = mutableListOf<String>()

        override fun arm(deadlineEpochMs: Long) {
            events += "$name:arm:$deadlineEpochMs"
        }

        override fun cancel() {
            events += "$name:cancel"
        }

        override fun expire() {
            events += "$name:expire"
        }

        override fun pause() {
            events += "$name:pause"
        }
    }

    private val registered = mutableListOf<SleepTimerCommands.Target>()

    private fun <T : SleepTimerCommands.Target> register(target: T): T {
        registered += target
        SleepTimerCommands.register(target)
        return target
    }

    @After
    fun tearDown() {
        registered.forEach(SleepTimerCommands::unregister)
        registered.clear()
    }

    @Test
    fun `arm reaches the registered service with the exact deadline`() {
        val service = register(Recorder())

        assertTrue(SleepTimerCommands.arm(1_700_000_000_000L))

        assertEquals(listOf("service:arm:1700000000000"), service.events)
    }

    @Test
    fun `cancel expire and pause reach the registered service`() {
        val service = register(Recorder())

        assertTrue(SleepTimerCommands.cancel())
        assertTrue(SleepTimerCommands.expire())
        assertTrue(SleepTimerCommands.pause())

        assertEquals(listOf("service:cancel", "service:expire", "service:pause"), service.events)
    }

    @Test
    fun `commands are dropped while no service is registered`() {
        assertFalse(SleepTimerCommands.isRegistered())

        assertFalse(SleepTimerCommands.arm(1L))
        assertFalse(SleepTimerCommands.cancel())
        assertFalse(SleepTimerCommands.expire())
        assertFalse(SleepTimerCommands.pause())
    }

    @Test
    fun `unregister stops delivery`() {
        val service = register(Recorder())
        SleepTimerCommands.unregister(service)

        assertFalse(SleepTimerCommands.isRegistered())
        assertFalse(SleepTimerCommands.pause())
        assertTrue(service.events.isEmpty())
    }

    @Test
    fun `unregistering another target keeps the live one`() {
        val stale = Recorder("stale")
        val live = register(Recorder("live"))

        SleepTimerCommands.unregister(stale)

        assertTrue(SleepTimerCommands.isRegistered())
        assertTrue(SleepTimerCommands.pause())
        assertEquals(listOf("live:pause"), live.events)
        assertTrue(stale.events.isEmpty())
    }

    @Test
    fun `the newest registered target receives the command`() {
        val first = Recorder("first")
        val second = register(Recorder("second"))
        SleepTimerCommands.register(first)
        registered += first

        assertTrue(SleepTimerCommands.arm(5L))

        assertEquals(listOf("first:arm:5"), first.events)
        assertTrue(second.events.isEmpty())
    }
}
