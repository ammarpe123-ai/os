package com.path.player.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteCommandApplicationTest {

    private class FakeController(override val isAvailable: Boolean = true) : RemotePlaybackController {
        val calls = mutableListOf<String>()
        override fun play() { calls += "play" }
        override fun pause() { calls += "pause" }
        override fun stop() { calls += "stop" }
        override fun seekTo(positionMs: Long) { calls += "seek:$positionMs" }
        override fun setVolume(volume: Float) { calls += "volume:$volume" }
        override fun setSpeed(speed: Float) { calls += "speed:$speed" }
        override fun skipToNext() { calls += "next" }
        override fun skipToPrevious() { calls += "previous" }
    }

    @Test
    fun `an unavailable player never acknowledges a command`() {
        val controller = FakeController(isAvailable = false)
        var failed = false
        try {
            RemoteCommandApplication.apply(controller, RemoteCommand(RemoteCommandType.PLAY))
        } catch (expected: IllegalStateException) {
            failed = true
        }
        // The old shell silently returned when player == null, so the host sent a false ACK.
        assertTrue(failed)
        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun `the unavailable sentinel reports itself as unavailable`() {
        assertFalse(UnavailableRemoteController.isAvailable)
    }

    @Test
    fun `commands map to the real controller calls`() {
        val controller = FakeController()
        RemoteCommandApplication.apply(controller, RemoteCommand(RemoteCommandType.PLAY))
        RemoteCommandApplication.apply(controller, RemoteCommand(RemoteCommandType.PAUSE))
        RemoteCommandApplication.apply(controller, RemoteCommand(RemoteCommandType.STOP))
        RemoteCommandApplication.apply(controller, RemoteCommand(RemoteCommandType.SEEK_TO, 30_000.0))
        RemoteCommandApplication.apply(controller, RemoteCommand(RemoteCommandType.SET_VOLUME, 0.5))
        RemoteCommandApplication.apply(controller, RemoteCommand(RemoteCommandType.SET_SPEED, 1.5))
        RemoteCommandApplication.apply(controller, RemoteCommand(RemoteCommandType.NEXT))
        RemoteCommandApplication.apply(controller, RemoteCommand(RemoteCommandType.PREVIOUS))

        assertEquals(
            listOf("play", "pause", "stop", "seek:30000", "volume:0.5", "speed:1.5", "next", "previous"),
            controller.calls
        )
    }
}
