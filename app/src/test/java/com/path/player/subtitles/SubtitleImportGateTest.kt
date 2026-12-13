package com.path.player.subtitles

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleImportGateTest {
    @Test fun latestRequestRemainsCurrent() {
        val gate = SubtitleImportGate()
        val first = gate.begin()
        val second = gate.begin()
        assertFalse(gate.isCurrent(first))
        assertTrue(gate.isCurrent(second))
    }

    @Test fun invalidationMakesPendingRequestStale() {
        val gate = SubtitleImportGate()
        val request = gate.begin()
        gate.invalidate()
        assertFalse(gate.isCurrent(request))
    }

    @Test fun newRequestAfterInvalidationIsCurrent() {
        val gate = SubtitleImportGate()
        val previous = gate.begin()
        gate.invalidate()
        val next = gate.begin()
        assertFalse(gate.isCurrent(previous))
        assertTrue(gate.isCurrent(next))
    }
}
