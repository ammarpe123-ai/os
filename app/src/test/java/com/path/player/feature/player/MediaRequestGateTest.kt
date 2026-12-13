package com.path.player.feature.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaRequestGateTest {
    @Test
    fun newestRequestInvalidatesPreviousRequest() {
        val gate = MediaRequestGate()
        val first = gate.begin()
        val second = gate.begin()

        assertFalse(gate.isCurrent(first))
        assertTrue(gate.isCurrent(second))
    }

    @Test
    fun invalidationMakesPendingRequestStale() {
        val gate = MediaRequestGate()
        val request = gate.begin()

        gate.invalidate()

        assertFalse(gate.isCurrent(request))
    }

    @Test
    fun unknownAndNonPositiveTokensAreNeverCurrent() {
        val gate = MediaRequestGate()

        assertFalse(gate.isCurrent(0L))
        assertFalse(gate.isCurrent(-1L))
        assertFalse(gate.isCurrent(1L))
    }
}
