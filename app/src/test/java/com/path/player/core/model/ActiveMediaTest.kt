package com.path.player.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ActiveMediaTest {
    @Test
    fun keepsStableUriAndDisplayName() {
        val media = ActiveMedia("content://media/video/42", "Sample.mp4")

        assertEquals("content://media/video/42", media.uri)
        assertEquals("Sample.mp4", media.displayName)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankUri() {
        ActiveMedia(" ", "Sample.mp4")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankDisplayName() {
        ActiveMedia("content://media/video/42", " ")
    }

    @Test
    fun differentUrisRepresentDifferentMedia() {
        assertNotEquals(
            ActiveMedia("content://media/video/1", "Same name.mp4"),
            ActiveMedia("content://media/video/2", "Same name.mp4")
        )
    }
}
