package com.path.player.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationChunkerTest {

    @Test
    fun `short text stays a single chunk`() {
        assertEquals(listOf("Hello world."), TranslationChunker.chunks("  Hello world.  ", 100))
    }

    @Test
    fun `long text splits on sentence boundaries and preserves order`() {
        val text = "First sentence. Second sentence! Third sentence?"
        val chunks = TranslationChunker.chunks(text, 20)

        assertTrue(chunks.all { it.length <= 20 })
        assertEquals(
            listOf("First sentence.", "Second sentence!", "Third sentence?"),
            chunks
        )
    }

    @Test
    fun `a long sentence splits on word boundaries without losing words`() {
        val text = "alpha beta gamma delta epsilon zeta"
        val chunks = TranslationChunker.chunks(text, 12)

        assertTrue(chunks.all { it.length <= 12 })
        assertEquals(
            text.split(" "),
            chunks.joinToString(" ").split(" ")
        )
    }

    @Test
    fun `a single token longer than the limit is hard split in order`() {
        val text = "abcdefghij"
        val chunks = TranslationChunker.chunks(text, 4)

        assertEquals(listOf("abcd", "efgh", "ij"), chunks)
    }

    @Test
    fun `empty text has no chunks`() {
        assertTrue(TranslationChunker.chunks("   ", 10).isEmpty())
    }
}
