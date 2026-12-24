package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pure policy for the TV remote / D-pad path. Authored for Phase 7; not executed in the
 * authoring pass (no build was run).
 */
class PlayerDpadPolicyTest {

    private val hidden = OsDpadContext(overlayVisible = false, hasMedia = true)
    private val visible = OsDpadContext(overlayVisible = true, hasMedia = true)

    @Test
    fun `directional keys never move focus while the overlay is visible`() {
        listOf(
            OsDpadKey.CENTER, OsDpadKey.UP, OsDpadKey.DOWN,
            OsDpadKey.LEFT, OsDpadKey.RIGHT
        ).forEach { key ->
            assertNull(
                "$key must fall through to Compose focus while controls are shown",
                PlayerDpadPolicy.intent(key, visible)
            )
        }
    }

    @Test
    fun `hidden overlay reveals on center and seeks on laterals`() {
        assertEquals(OsDpadIntent.REVEAL_CONTROLS, PlayerDpadPolicy.intent(OsDpadKey.CENTER, hidden))
        assertEquals(OsDpadIntent.REVEAL_CONTROLS, PlayerDpadPolicy.intent(OsDpadKey.UP, hidden))
        assertEquals(OsDpadIntent.SEEK_BACKWARD, PlayerDpadPolicy.intent(OsDpadKey.LEFT, hidden))
        assertEquals(OsDpadIntent.SEEK_FORWARD, PlayerDpadPolicy.intent(OsDpadKey.RIGHT, hidden))
        assertNull(
            "down has no player meaning without a queue affordance",
            PlayerDpadPolicy.intent(OsDpadKey.DOWN, hidden)
        )
    }

    @Test
    fun `transport keys work regardless of overlay state`() {
        listOf(hidden, visible).forEach { context ->
            assertEquals(
                OsDpadIntent.TOGGLE_PLAYBACK,
                PlayerDpadPolicy.intent(OsDpadKey.MEDIA_PLAY_PAUSE, context)
            )
            assertEquals(OsDpadIntent.NEXT, PlayerDpadPolicy.intent(OsDpadKey.MEDIA_NEXT, context))
            assertEquals(OsDpadIntent.PREVIOUS, PlayerDpadPolicy.intent(OsDpadKey.MEDIA_PREVIOUS, context))
        }
    }

    @Test
    fun `locked controls cannot be bypassed from a remote`() {
        OsDpadKey.entries.forEach { key ->
            assertNull(
                "$key must be inert while controls are locked",
                PlayerDpadPolicy.intent(key, hidden.copy(controlsLocked = true))
            )
            assertNull(
                "$key must be inert while controls are locked and visible",
                PlayerDpadPolicy.intent(key, visible.copy(controlsLocked = true))
            )
        }
    }

    @Test
    fun `an open sheet owns every key`() {
        OsDpadKey.entries.forEach { key ->
            assertNull(
                "$key belongs to the sheet",
                PlayerDpadPolicy.intent(key, hidden.copy(sheetOpen = true))
            )
        }
    }

    @Test
    fun `no media means no intent`() {
        OsDpadKey.entries.forEach { key ->
            assertNull(PlayerDpadPolicy.intent(key, hidden.copy(hasMedia = false)))
        }
    }
}
