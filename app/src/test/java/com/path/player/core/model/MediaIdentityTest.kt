package com.path.player.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
