package com.path.player.feature.player

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerQueuePolicyTest {

    @Test
    fun `supported repeat modes survive storage`() {
        PlayerQueuePolicy.SUPPORTED_REPEAT_MODES.forEach { mode ->
            assertEquals(mode, PlayerQueuePolicy.repeatMode(mode))
        }
    }

    @Test
    fun `a corrupted repeat mode falls back to off`() {
        assertEquals(Player.REPEAT_MODE_OFF, PlayerQueuePolicy.repeatMode(Int.MIN_VALUE))
        assertEquals(Player.REPEAT_MODE_OFF, PlayerQueuePolicy.repeatMode(7))
    }

    @Test
    fun `shuffle needs a real queue`() {
        assertFalse(PlayerQueuePolicy.shuffleAvailable(0))
        assertFalse(PlayerQueuePolicy.shuffleAvailable(1))
        assertTrue(PlayerQueuePolicy.shuffleAvailable(2))
    }
}
