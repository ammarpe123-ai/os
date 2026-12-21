package com.path.player.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslatedCueAlignerTest {
    private fun sources(vararg texts: String): List<String> = texts.toList()

    @Test
    fun `single cue keeps the whole translation`() {
        val aligned = TranslatedCueAligner.align("سلام.", sources("Hello there."))
        assertEquals(listOf("سلام."), aligned)
    }

    @Test
    fun `sentence boundaries map one translation to each cue`() {
        val aligned = TranslatedCueAligner.align(
            "سلام. حال شما چطور است؟",
            sources("Hello there.", "How are you?")
        )
        assertNotNull(aligned)
        assertEquals(2, aligned!!.size)
        assertEquals("سلام.", aligned[0])
        assertEquals("حال شما چطور است؟", aligned[1])
        assertEquals("سلام. حال شما چطور است؟", aligned.joinToString(" "))
    }

    @Test
    fun `three clauses preserve order`() {
        val aligned = TranslatedCueAligner.align(
            "یک. دو. سه.",
            sources("One.", "Two.", "Three.")
        )
        assertEquals(listOf("یک.", "دو.", "سه."), aligned)
    }

    @Test
    fun `missing sentence punctuation falls back to word proportional split`() {
        val aligned = TranslatedCueAligner.align(
            "سلام دوست من حال شما امروز چطور است",
            sources("Hello there my friend", "How are you today")
        )
        assertNotNull(aligned)
        assertEquals(2, aligned!!.size)
        assertTrue(aligned.all { it.isNotBlank() })
        assertEquals(
            "سلام دوست من حال شما امروز چطور است",
            aligned.joinToString(" ")
        )
    }

    @Test
    fun `too few words fails instead of duplicating content`() {
        assertNull(
            TranslatedCueAligner.align(
                "سلام",
                sources("Hello there my friend", "How are you today")
            )
        )
    }

    @Test
    fun `empty translation is rejected`() {
        assertNull(TranslatedCueAligner.align("   ", sources("Hello.")))
    }

    @Test
    fun `names are not split by the sentence splitter`() {
        val aligned = TranslatedCueAligner.align(
            "علی رضا به خانه رفت. او خوابید.",
            sources("Ali Reza went home.", "He slept.")
        )
        assertEquals(2, aligned!!.size)
        assertTrue(aligned[0].contains("علی رضا"))
    }
}
