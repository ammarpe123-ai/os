package com.path.player.engine.playback

import androidx.media3.common.Player
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackAccessGateTest {

    private val vaultMedia = "osvault://item-1"
    private val plainMedia = "content://media/external/video/7"

    @After
    fun tearDown() {
        PlaybackAccessGate.reset()
    }

    @Test
    fun `persisted gates start unauthorized`() {
        val state = PlaybackAccessState.fromPersistedGates(
            vaultGateEnabled = true,
            wholeAppGateEnabled = true
        )
        assertFalse(state.vaultAuthorized)
        assertFalse(state.wholeAppAuthorized)
        assertTrue(PlaybackAccessPolicy.isMediaBlocked(vaultMedia, state))
        assertTrue(PlaybackAccessPolicy.isMediaBlocked(plainMedia, state))
    }

    @Test
    fun `disabled gates never block playback`() {
        val state = PlaybackAccessState(
            vaultGateEnabled = false,
            wholeAppGateEnabled = false,
            vaultAuthorized = false,
            wholeAppAuthorized = false
        )
        assertFalse(PlaybackAccessPolicy.isMediaBlocked(vaultMedia, state))
        assertFalse(PlaybackAccessPolicy.isMediaBlocked(plainMedia, state))
    }

    @Test
    fun `vault gate only blocks vault media`() {
        val state = PlaybackAccessState(
            vaultGateEnabled = true,
            vaultAuthorized = false,
            wholeAppGateEnabled = false
        )
        assertTrue(PlaybackAccessPolicy.isMediaBlocked(vaultMedia, state))
        assertFalse(PlaybackAccessPolicy.isMediaBlocked(plainMedia, state))
    }

    @Test
    fun `whole app gate only blocks ordinary media`() {
        val state = PlaybackAccessState(
            vaultGateEnabled = false,
            wholeAppGateEnabled = true,
            wholeAppAuthorized = false
        )
        assertTrue(PlaybackAccessPolicy.isMediaBlocked(plainMedia, state))
        // The vault gate is off, so a vault item is not additionally blocked here.
        assertFalse(PlaybackAccessPolicy.isMediaBlocked(vaultMedia, state))
    }

    @Test
    fun `an authorized gate allows every mutating command`() {
        val state = PlaybackAccessState(
            vaultGateEnabled = true,
            vaultAuthorized = true,
            wholeAppGateEnabled = true,
            wholeAppAuthorized = true
        )
        PlaybackAccessPolicy.MUTATING_COMMANDS.forEach { command ->
            assertFalse(command.toString(), PlaybackAccessPolicy.isCommandBlocked(command, vaultMedia, state))
        }
    }

    @Test
    fun `mutating commands are blocked but stop and reads stay allowed`() {
        val state = PlaybackAccessState(vaultGateEnabled = true, vaultAuthorized = false)
        listOf(
            Player.COMMAND_PLAY_PAUSE,
            Player.COMMAND_PREPARE,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_SET_MEDIA_ITEM,
            Player.COMMAND_CHANGE_MEDIA_ITEMS
        ).forEach { command ->
            assertTrue(command.toString(), PlaybackAccessPolicy.isCommandBlocked(command, vaultMedia, state))
        }
        listOf(
            Player.COMMAND_STOP,
            Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_TIMELINE,
            Player.COMMAND_GET_METADATA
        ).forEach { command ->
            assertFalse(command.toString(), PlaybackAccessPolicy.isCommandBlocked(command, vaultMedia, state))
        }
    }

    @Test
    fun `listeners observe every gate change and can be removed`() {
        val seen = ArrayList<PlaybackAccessState>()
        val listener: (PlaybackAccessState) -> Unit = { seen += it }
        PlaybackAccessGate.addListener(listener)
        PlaybackAccessGate.update(PlaybackAccessState(vaultGateEnabled = true, vaultAuthorized = false))
        PlaybackAccessGate.update(PlaybackAccessState())
        PlaybackAccessGate.removeListener(listener)
        PlaybackAccessGate.update(PlaybackAccessState(wholeAppGateEnabled = true))

        assertEquals(2, seen.size)
        assertTrue(seen[0].vaultGateEnabled)
        assertEquals(PlaybackAccessState(), seen[1])
        assertEquals(PlaybackAccessState(wholeAppGateEnabled = true), PlaybackAccessGate.state())
    }

    @Test
    fun `a notification resume cannot mutate lock-gated media but can stop it`() {
        PlaybackAccessGate.update(
            PlaybackAccessState(wholeAppGateEnabled = true, wholeAppAuthorized = false)
        )
        assertTrue(PlaybackAccessGate.isCommandBlocked(Player.COMMAND_PLAY_PAUSE, plainMedia))
        assertTrue(PlaybackAccessGate.isCommandBlocked(Player.COMMAND_PREPARE, plainMedia))
        assertTrue(PlaybackAccessGate.isCommandBlocked(Player.COMMAND_SET_MEDIA_ITEM, plainMedia))
        assertFalse(PlaybackAccessGate.isCommandBlocked(Player.COMMAND_STOP, plainMedia))
        assertFalse(PlaybackAccessGate.isCommandBlocked(Player.COMMAND_GET_TIMELINE, plainMedia))
    }

    @Test
    fun `an armed gate notifies the service so a playing item can be paused`() {
        var armed: PlaybackAccessState? = null
        val listener: (PlaybackAccessState) -> Unit = { armed = it }
        PlaybackAccessGate.addListener(listener)
        try {
            PlaybackAccessGate.update(
                PlaybackAccessState(vaultGateEnabled = true, vaultAuthorized = false)
            )
            val state = armed
            assertTrue(state != null && PlaybackAccessPolicy.isMediaBlocked(vaultMedia, state))
        } finally {
            PlaybackAccessGate.removeListener(listener)
        }
    }

    @Test
    fun `malformed vault uris are still gated`() {
        val state = PlaybackAccessState(vaultGateEnabled = true, vaultAuthorized = false)
        assertTrue(PlaybackAccessPolicy.isMediaBlocked("osvault://", state))
        assertTrue(PlaybackAccessPolicy.isMediaBlocked("osvault://a/b", state))
        assertFalse(PlaybackAccessPolicy.isMediaBlocked(null, state))
    }
}
