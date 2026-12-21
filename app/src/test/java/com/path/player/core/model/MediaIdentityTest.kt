package com.path.player.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaIdentityTest {
    @Test
    fun `fragment is ignored so the same playable item matches`() {
        assertTrue(MediaIdentity.same("content://media/1#t=10", "content://media/1"))
    }

    @Test
    fun `scheme casing is normalized`() {
        assertEquals("content://media/1", MediaIdentity.normalize("CONTENT://media/1"))
    }

    @Test
    fun `different documents never match`() {
        assertFalse(MediaIdentity.same("content://media/1", "content://media/2"))
    }

    @Test
    fun `blank identity is never usable`() {
        assertFalse(MediaIdentity.isUsable("   "))
        assertFalse(MediaIdentity.same("", ""))
    }

    @Test
    fun `plain file paths keep their exact value`() {
        assertEquals("/storage/emulated/0/video.mp4", MediaIdentity.normalize(" /storage/emulated/0/video.mp4 "))
    }

    @Test
    fun `vault scheme is recognized regardless of casing`() {
        assertTrue(MediaIdentity.isVault("OSVAULT://item-1"))
        assertFalse(MediaIdentity.isVault("content://media/1"))
    }

    @Test
    fun `every osvault form is treated as vault media`() {
        listOf(
            "osvault://item-1",
            "osvault:///item-1",
            "osvault:item-1",
            "OSVAULT://ITEM-1",
            // Malformed but still vault: storage boundaries must never treat it as ordinary
            // media, even when no item id can be parsed from it.
            "osvault://",
            "osvault://a/b",
            "osvault:"
        ).forEach { uri ->
            assertTrue(uri, MediaIdentity.isVault(uri))
        }
        listOf("content://media/1", "file:///tmp/a.mp4", "https://example.com/osvault://x", "")
            .forEach { uri ->
                assertFalse(uri, MediaIdentity.isVault(uri))
            }
    }

    @Test
    fun `vault item id is parsed canonically`() {
        listOf("osvault://item-1", "osvault:///item-1", "osvault:item-1", "OSVAULT://item-1")
            .forEach { uri ->
                assertEquals(uri, "item-1", MediaIdentity.vaultItemId(uri))
            }
        assertEquals("item-1", MediaIdentity.vaultItemId("osvault://item-1#t=5"))
    }

    @Test
    fun `malformed vault ids are rejected`() {
        listOf(
            "osvault://",
            "osvault:",
            "osvault://a/b",
            "osvault://../etc/passwd",
            "osvault://item 1",
            "osvault://" + "x".repeat(MediaIdentity.MAX_VAULT_ID_LENGTH + 1),
            "content://media/1"
        ).forEach { uri ->
            assertNull(uri, MediaIdentity.vaultItemId(uri))
        }
    }

    @Test
    fun `vault uri builder round-trips`() {
        val uri = MediaIdentity.vaultUri("item-1")
        assertEquals("osvault://item-1", uri)
        assertEquals("item-1", MediaIdentity.vaultItemId(uri))
        assertTrue(MediaIdentity.isVault(uri))
    }
}
