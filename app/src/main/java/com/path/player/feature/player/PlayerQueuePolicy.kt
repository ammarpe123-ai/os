package com.path.player.feature.player

import androidx.media3.common.Player

/** Pure validation for persisted queue preferences. */
object PlayerQueuePolicy {
    val SUPPORTED_REPEAT_MODES = setOf(
        Player.REPEAT_MODE_OFF,
        Player.REPEAT_MODE_ONE,
        Player.REPEAT_MODE_ALL
    )

    /** A corrupted preference must not crash the player with an invalid Media3 value. */
    fun repeatMode(value: Int): Int =
        if (value in SUPPORTED_REPEAT_MODES) value else Player.REPEAT_MODE_OFF

    /** Shuffle only changes the order of an existing queue; one item has nothing to shuffle. */
    fun shuffleAvailable(queueSize: Int): Boolean = queueSize > 1
}
