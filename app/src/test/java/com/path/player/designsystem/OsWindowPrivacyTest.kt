package com.path.player.designsystem

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The window-protection rule: only secret-bearing surfaces may set `FLAG_SECURE`, because the flag
 * also blocks ordinary casting and screen recording for as long as it is set.
 */
class OsWindowPrivacyTest {

    @Test
    fun `ordinary browsing never protects the window`() {
        assertFalse(
            OsWindowPrivacy.shouldSecure(
                vaultSurfaceVisible = false,
                pairingSecretVisible = false,
                vaultMediaActive = false
            )
        )
    }

    @Test
    fun `the vault listing is protected`() {
        assertTrue(
            OsWindowPrivacy.shouldSecure(
                vaultSurfaceVisible = true,
                pairingSecretVisible = false,
                vaultMediaActive = false
            )
        )
    }

    @Test
    fun `the pairing secret surface is protected`() {
        assertTrue(
            OsWindowPrivacy.shouldSecure(
                vaultSurfaceVisible = false,
                pairingSecretVisible = true,
                vaultMediaActive = false
            )
        )
    }

    @Test
    fun `decrypted vault playback is protected even after leaving the vault screen`() {
        // The vault screen is gone while a vault item plays, so the protection has to follow the
        // media identity rather than the screen.
        assertTrue(
            OsWindowPrivacy.shouldSecure(
                vaultSurfaceVisible = false,
                pairingSecretVisible = false,
                vaultMediaActive = true
            )
        )
    }

    @Test
    fun `every secret surface protects on its own`() {
        val flags = listOf(false, true)
        flags.forEach { vault ->
            flags.forEach { pairing ->
                flags.forEach { media ->
                    val expected = vault || pairing || media
                    assertTrue(
                        "vault=$vault pairing=$pairing media=$media",
                        OsWindowPrivacy.shouldSecure(vault, pairing, media) == expected
                    )
                }
            }
        }
    }
}
