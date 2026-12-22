package com.path.player.feature.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PipEligibilityPolicyTest {
    @Test
    fun `devices without picture in picture never offer the action`() {
        // Android TV and some low-end devices report no FEATURE_PICTURE_IN_PICTURE.
        assertFalse(
            PipEligibilityPolicy.available(
                hasPipFeature = false,
                isVaultMedia = false,
                gatesEntireApp = false,
                appLocked = false
            )
        )
    }

    @Test
    fun `available when the device supports pip and nothing blocks it`() {
        assertTrue(
            PipEligibilityPolicy.available(
                hasPipFeature = true,
                isVaultMedia = false,
                gatesEntireApp = false,
                appLocked = false
            )
        )
    }

    @Test
    fun `vault media and lock gates always block pip`() {
        assertFalse(
            PipEligibilityPolicy.available(true, isVaultMedia = true, gatesEntireApp = false, appLocked = false)
        )
        assertFalse(
            PipEligibilityPolicy.available(true, isVaultMedia = false, gatesEntireApp = true, appLocked = false)
        )
        assertFalse(
            PipEligibilityPolicy.available(true, isVaultMedia = false, gatesEntireApp = false, appLocked = true)
        )
    }

    @Test
    fun `auto entry requires an open, playing player with media`() {
        assertTrue(PipEligibilityPolicy.eligible(true, isPlayerOpen = true, isPlaying = true, hasMedia = true))
        assertFalse(PipEligibilityPolicy.eligible(true, isPlayerOpen = false, isPlaying = true, hasMedia = true))
        assertFalse(PipEligibilityPolicy.eligible(true, isPlayerOpen = true, isPlaying = false, hasMedia = true))
        assertFalse(PipEligibilityPolicy.eligible(true, isPlayerOpen = true, isPlaying = true, hasMedia = false))
        assertFalse(PipEligibilityPolicy.eligible(false, isPlayerOpen = true, isPlaying = true, hasMedia = true))
    }
}
