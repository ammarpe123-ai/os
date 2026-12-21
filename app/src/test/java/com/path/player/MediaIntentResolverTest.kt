package com.path.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaIntentResolverTest {
    @Test
    fun `VIEW resolves a content URI`() {
        val resolved = MediaIntentResolver.resolve(
            MediaIntentPayload(
                action = MediaIntentResolver.ACTION_VIEW,
                dataUri = "content://media/external/video/42"
            )
        )
        assertEquals("content://media/external/video/42", resolved)
    }

    @Test
    fun `SEND prefers the stream URI over text`() {
        val resolved = MediaIntentResolver.resolve(
            MediaIntentPayload(
                action = MediaIntentResolver.ACTION_SEND,
                streamUri = "file:///storage/emulated/0/Movies/a.mp4",
                text = "https://example.com/not-used.mp4"
            )
        )
        assertEquals("file:///storage/emulated/0/Movies/a.mp4", resolved)
    }

    @Test
    fun `SEND falls back to clip data`() {
        val resolved = MediaIntentResolver.resolve(
            MediaIntentPayload(
                action = MediaIntentResolver.ACTION_SEND,
                clipDataUri = "content://provider/video/7"
            )
        )
        assertEquals("content://provider/video/7", resolved)
    }

    @Test
    fun `SEND_MULTIPLE uses the first shared stream`() {
        assertEquals(
            "content://provider/video/first",
            MediaIntentResolver.resolve(
                MediaIntentPayload(
                    action = MediaIntentResolver.ACTION_SEND_MULTIPLE,
                    streamUri = "content://provider/video/first"
                )
            )
        )
    }

    @Test
    fun `SEND_MULTIPLE resolves every URI in sender order`() {
        val resolved = MediaIntentResolver.resolveAll(
            MediaIntentPayload(
                action = MediaIntentResolver.ACTION_SEND_MULTIPLE,
                streamUris = listOf(
                    "content://provider/video/first",
                    "https://cdn.example.com/second.mp4",
                    "file:///storage/emulated/0/Movies/third.mp4"
                )
            )
        )
        assertEquals(
            listOf(
                "content://provider/video/first",
                "https://cdn.example.com/second.mp4",
                "file:///storage/emulated/0/Movies/third.mp4"
            ),
            resolved
        )
    }

    @Test
    fun `SEND_MULTIPLE skips malformed and duplicate entries without losing valid ones`() {
        val resolved = MediaIntentResolver.resolveAll(
            MediaIntentPayload(
                action = MediaIntentResolver.ACTION_SEND_MULTIPLE,
                streamUris = listOf(
                    "content://provider/video/first",
                    "",
                    "javascript:alert(1)",
                    "content://provider/video/first",
                    "not a uri",
                    "content://provider/video/second"
                )
            )
        )
        assertEquals(
            listOf("content://provider/video/first", "content://provider/video/second"),
            resolved
        )
    }

    @Test
    fun `SEND_MULTIPLE with no streams falls back to text and is empty when nothing is valid`() {
        assertTrue(
            MediaIntentResolver.resolveAll(
                MediaIntentPayload(
                    action = MediaIntentResolver.ACTION_SEND_MULTIPLE,
                    streamUris = emptyList(),
                    text = "https://cdn.example.com/only.mp4"
                )
            ) == listOf("https://cdn.example.com/only.mp4")
        )
        assertTrue(
            MediaIntentResolver.resolveAll(
                MediaIntentPayload(
                    action = MediaIntentResolver.ACTION_SEND_MULTIPLE,
                    streamUris = listOf("", "mailto:a@b.c")
                )
            ).isEmpty()
        )
    }

    @Test
    fun `SEND can fall back to an explicit media link in text`() {
        assertEquals(
            "https://cdn.example.com/shared.mp4",
            MediaIntentResolver.resolve(
                MediaIntentPayload(
                    action = MediaIntentResolver.ACTION_SEND,
                    text = " https://cdn.example.com/shared.mp4 "
                )
            )
        )
    }

    @Test
    fun `plain shared text is not treated as media`() {
        assertNull(
            MediaIntentResolver.resolve(
                MediaIntentPayload(
                    action = MediaIntentResolver.ACTION_SEND,
                    text = "watch this later"
                )
            )
        )
    }

    @Test
    fun `unsafe schemes are rejected`() {
        assertNull(
            MediaIntentResolver.resolve(
                MediaIntentPayload(
                    action = MediaIntentResolver.ACTION_VIEW,
                    dataUri = "javascript:alert(1)"
                )
            )
        )
        assertNull(
            MediaIntentResolver.resolve(
                MediaIntentPayload(
                    action = MediaIntentResolver.ACTION_VIEW,
                    dataUri = "intent://evil#Intent;end"
                )
            )
        )
    }

    @Test
    fun `https media links remain supported`() {
        assertEquals(
            "https://cdn.example.com/movie.mp4",
            MediaIntentResolver.resolve(
                MediaIntentPayload(
                    action = MediaIntentResolver.ACTION_VIEW,
                    dataUri = "https://cdn.example.com/movie.mp4"
                )
            )
        )
    }
}
