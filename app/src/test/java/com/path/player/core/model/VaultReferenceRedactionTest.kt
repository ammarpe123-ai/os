package com.path.player.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultReferenceRedactionTest {

    /**
     * Every form [MediaIdentity.isVault] accepts must be redacted, whatever the scheme casing.
     * This is the property that keeps a quarantine copy from leaking a vault identifier.
     */
    @Test
    fun redactsEveryFormMediaIdentityTreatsAsVault() {
        val vaultForms = listOf(
            "osvault:secret-id",
            "osvault://secret-id",
            "osvault:///secret-id",
            "OSVAULT:secret-id",
            "OsVault://secret-id",
            "OSVAULT:///secret-id",
            "  osvault://secret-id  "
        )
        vaultForms.forEach { form ->
            // Guard the premise: the identity layer really does call this vault media.
            assertTrue("expected isVault for $form", MediaIdentity.isVault(form.trim()))
            val redacted = VaultReferenceRedaction.redact(form)
            assertFalse("vault scheme survived: $redacted", redacted.lowercase().contains("osvault"))
            assertFalse("vault id survived: $redacted", redacted.contains("secret-id"))
        }
    }

    @Test
    fun leavesNonVaultTextUntouched() {
        val raw = """{"content://media/external/video/media/7":{"userTitle":"Fine"}}"""
        assertEquals(raw, VaultReferenceRedaction.redact(raw))
        assertEquals("", VaultReferenceRedaction.redact(""))
    }

    @Test
    fun redactsInsideAJsonPayloadWithoutTouchingNeighbours() {
        val raw =
            """{"OSVAULT://a":{"mediaUri":"OsVault://a"},"content://video/1":{"mediaUri":"content://video/1"}}"""
        val redacted = VaultReferenceRedaction.redact(raw)
        assertFalse(redacted.lowercase().contains("osvault"))
        assertTrue(redacted.contains("content://video/1"))
        assertFalse(VaultReferenceRedaction.containsVaultReference(redacted))
    }

    @Test
    fun redactionIsFailClosedOnVaultLikeSubstrings() {
        // `content://notosvault://x` is NOT vault media (its scheme is `content`), but the
        // redaction pattern still removes the `osvault:` run inside it. Over-redacting a
        // quarantine copy is the safe direction: it can lose an odd-looking substring but can
        // never leak a real vault reference.
        val raw = "content://notosvault://x"
        assertFalse(MediaIdentity.isVault(raw))
        assertFalse(VaultReferenceRedaction.redact(raw).lowercase().contains("osvault"))
    }
}
