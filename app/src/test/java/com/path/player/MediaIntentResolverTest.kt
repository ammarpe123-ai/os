package com.path.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
