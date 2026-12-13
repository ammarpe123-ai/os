package com.path.player.feature.library

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaFolderScanGateTest {
    @Test
    fun newerFolderSelectionInvalidatesOlderScan() {
        val gate = MediaFolderScanGate()
        val first = gate.begin()
        val second = gate.begin()

        assertFalse(gate.isCurrent(first))
        assertTrue(gate.isCurrent(second))
    }

    @Test
    fun clearingSelectionInvalidatesPendingScan() {
        val gate = MediaFolderScanGate()
        val pending = gate.begin()

        gate.invalidate()

        assertFalse(gate.isCurrent(pending))
    }

    @Test
    fun invalidTokensAreNeverCurrent() {
        val gate = MediaFolderScanGate()

        assertFalse(gate.isCurrent(0L))
        assertFalse(gate.isCurrent(-1L))
        assertFalse(gate.isCurrent(1L))
    }
}
