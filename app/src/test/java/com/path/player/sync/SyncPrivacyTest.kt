package com.path.player.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPrivacyTest {

    @Test
    fun `the host pairing key is covered`() {
        assertTrue(SyncPrivacy.secretVisible(hostSecretPresent = true, joinSecretInput = ""))
    }

    @Test
    fun `a join key being typed is covered even without a host secret`() {
        // Regression: only the host key used to enable FLAG_SECURE, so the joining device could
        // leak the key it was typing to a screen recording or cast.
        assertTrue(SyncPrivacy.secretVisible(hostSecretPresent = false, joinSecretInput = "abc123"))
    }

    @Test
    fun `no secret on screen means no secure window`() {
        assertFalse(SyncPrivacy.secretVisible(hostSecretPresent = false, joinSecretInput = "   "))
        assertFalse(SyncPrivacy.secretVisible(hostSecretPresent = false, joinSecretInput = ""))
    }
}
