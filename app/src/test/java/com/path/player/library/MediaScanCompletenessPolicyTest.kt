package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaScanCompletenessPolicyTest {

    private fun evaluate(
        discovered: Int,
        previous: Int,
        scope: MediaAccessScope = MediaAccessScope.FULL,
        confirmations: Int = 1
    ) = MediaScanCompletenessPolicy.evaluate(discovered, previous, scope, confirmations)

    @Test
    fun `a first empty full scan over a non-empty snapshot is unconfirmed`() {
        assertEquals(
            MediaScanDisposition.PRESERVE_UNCONFIRMED_EMPTY,
            evaluate(discovered = 0, previous = 12, confirmations = 1)
        )
    }

    @Test
    fun `a second consecutive empty full scan is accepted as a legitimate empty library`() {
        assertEquals(
            MediaScanDisposition.APPLY,
            evaluate(discovered = 0, previous = 12, confirmations = 2)
        )
    }

    @Test
    fun `an empty first scan of an already empty library is accepted`() {
        assertEquals(
            MediaScanDisposition.APPLY,
            evaluate(discovered = 0, previous = 0, confirmations = 1)
        )
    }

    @Test
    fun `a non-empty scan is always applied`() {
        assertEquals(
            MediaScanDisposition.APPLY,
            evaluate(discovered = 3, previous = 12, confirmations = 0)
        )
    }

    @Test
    fun `partial access never treats absence as deletion`() {
        assertEquals(
            MediaScanDisposition.APPLY,
            evaluate(discovered = 0, previous = 12, scope = MediaAccessScope.PARTIAL, confirmations = 1)
        )
    }

    @Test
    fun `unavailable access preserves the snapshot`() {
        assertEquals(
            MediaScanDisposition.PRESERVE_NON_AUTHORITATIVE,
            evaluate(discovered = 0, previous = 12, scope = MediaAccessScope.UNAVAILABLE, confirmations = 1)
        )
    }
}
