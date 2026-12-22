package com.path.player.feature.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomingMediaPolicyTest {

    @Test
    fun `a fresh launch reads the intent while a restored activity does not`() {
        assertTrue(IncomingMediaPolicy.shouldReadLaunchIntent(savedInstanceStatePresent = false))
        assertFalse(IncomingMediaPolicy.shouldReadLaunchIntent(savedInstanceStatePresent = true))
    }

    @Test
    fun `an intent token starts playback exactly once`() {
        assertTrue(IncomingMediaPolicy.shouldConsume(10L, null, appLocked = false, gatesEntireApp = false))
        assertFalse(IncomingMediaPolicy.shouldConsume(10L, 10L, appLocked = false, gatesEntireApp = false))
        assertTrue(IncomingMediaPolicy.shouldConsume(11L, 10L, appLocked = false, gatesEntireApp = false))
    }

    @Test
    fun `a whole-app lock keeps the intent pending but a vault-only lock does not`() {
        assertFalse(IncomingMediaPolicy.shouldConsume(10L, null, appLocked = true, gatesEntireApp = true))
        assertTrue(IncomingMediaPolicy.shouldConsume(10L, null, appLocked = false, gatesEntireApp = true))
        assertTrue(IncomingMediaPolicy.shouldConsume(10L, null, appLocked = true, gatesEntireApp = false))
    }
}
