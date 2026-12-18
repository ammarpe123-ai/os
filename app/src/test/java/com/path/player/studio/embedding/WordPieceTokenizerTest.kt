package com.path.player.studio.embedding

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordPieceTokenizerTest {

    private val vocab = mapOf(
        "[PAD]" to 0,
        "[UNK]" to 100,
        "[CLS]" to 101,
        "[SEP]" to 102,
        "hello" to 5,
        "world" to 6,
        "##ing" to 7,
        "play" to 8
    )

    @Test
    fun `wraps tokens with cls and sep and pads`() {
        val encoded = WordPieceTokenizer(vocab, maxLength = 12).encode("hello world")
        assertEquals(101L, encoded.inputIds[0])
        assertEquals(5L, encoded.inputIds[1])
        assertEquals(6L, encoded.inputIds[2])
        assertEquals(102L, encoded.inputIds[3])
        assertEquals(4, encoded.tokenCount)
        assertEquals(12, encoded.inputIds.size)
        assertEquals(1L, encoded.attentionMask[3])
        assertEquals(0L, encoded.attentionMask[4])
    }

    @Test
    fun `splits unknown whole words into subword pieces`() {
        val tokenizer = WordPieceTokenizer(vocab, maxLength = 12)
        assertEquals(listOf(8, 7), tokenizer.wordPiece("playing"))
    }

    @Test
    fun `emits unknown id for out-of-vocabulary words`() {
        val tokenizer = WordPieceTokenizer(vocab, maxLength = 12)
        assertEquals(listOf(100), tokenizer.wordPiece("zzz"))
    }

    @Test
    fun `truncates to the maximum length keeping the trailing sep`() {
        val encoded = WordPieceTokenizer(vocab, maxLength = 8)
            .encode("hello world hello world hello world hello world")
        assertEquals(8, encoded.inputIds.size)
        assertEquals(102L, encoded.inputIds[7])
        assertEquals(8, encoded.tokenCount)
    }

    @Test
    fun `punctuation is separated from words`() {
        val tokens = WordPieceTokenizer.basicTokenize("hello, world!")
        assertTrue("hello" in tokens)
        assertTrue("," in tokens)
        assertTrue("!" in tokens)
    }

    @Test
    fun `vocabulary from lines uses line index as id`() {
        val map = WordPieceTokenizer.vocabularyFromLines(listOf("[PAD]", "[UNK]", "hello"))
        assertEquals(0, map["[PAD]"])
        assertEquals(2, map["hello"])
    }
}
