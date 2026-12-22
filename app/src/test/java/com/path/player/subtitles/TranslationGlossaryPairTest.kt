package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationGlossaryPairTest {

    @Test
    fun `the same source can have different targets for different pairs`() {
        val glossary = TranslationGlossary.of(
            listOf(
                TranslationTerm("Sara", "سارا", sourceLanguageTag = "en", targetLanguageTag = "fa"),
                TranslationTerm("Sara", "Sarah", sourceLanguageTag = "fa", targetLanguageTag = "en")
            )
        )
        assertEquals(2, glossary.entries.size)
        val toPersian = glossary.forPair("en", "fa")
        assertEquals("سارا", toPersian.entries.single().target)
        val toEnglish = glossary.forPair("fa", "en")
        assertEquals("Sarah", toEnglish.entries.single().target)
    }

    @Test
    fun `unscoped entries keep applying to every pair`() {
        val glossary = TranslationGlossary.of(listOf(TranslationTerm("Harry", "هری")))
        assertEquals(1, glossary.forPair("en", "fa").entries.size)
        assertEquals(1, glossary.forPair("fa", "en").entries.size)
    }

    @Test
    fun `a pair filter never returns an entry scoped to another pair`() {
        val glossary = TranslationGlossary.of(
            listOf(
                TranslationTerm("Sara", "سارا", sourceLanguageTag = "en", targetLanguageTag = "fa")
            )
        )
        assertTrue(glossary.forPair("fa", "en").isEmpty())
    }

    @Test
    fun `two targets for one pair are reported as a conflict and the first is kept`() {
        val glossary = TranslationGlossary.of(
            listOf(
                TranslationTerm("Harry", "هری", sourceLanguageTag = "en", targetLanguageTag = "fa"),
                TranslationTerm("Harry", "هري", sourceLanguageTag = "en", targetLanguageTag = "fa")
            )
        )
        assertEquals(1, glossary.entries.size)
        assertEquals("هری", glossary.entries.single().target)
        assertEquals(1, glossary.conflicts.size)
        assertEquals("هري", glossary.conflicts.single().ignoredTarget)
        assertEquals("en→fa", glossary.conflicts.single().pairLabel)
    }

    @Test
    fun `the same spelling in two pairs is not a conflict`() {
        val glossary = TranslationGlossary.of(
            listOf(
                TranslationTerm("Sara", "سارا", sourceLanguageTag = "en", targetLanguageTag = "fa"),
                TranslationTerm("Sara", "سارا", sourceLanguageTag = "fa", targetLanguageTag = "ar")
            )
        )
        assertTrue(glossary.conflicts.isEmpty())
    }

    @Test
    fun `an invalid language tag rejects the entry instead of applying it everywhere`() {
        val glossary = TranslationGlossary.of(
            listOf(TranslationTerm("Harry", "هری", sourceLanguageTag = "english!"))
        )
        assertTrue(glossary.isEmpty())
    }

    @Test
    fun `regional tags normalize to their base language`() {
        val glossary = TranslationGlossary.of(
            listOf(TranslationTerm("Harry", "هری", sourceLanguageTag = "en-US", targetLanguageTag = "fa-IR"))
        )
        assertEquals("en", glossary.entries.single().sourceLanguageTag)
        assertEquals("fa", glossary.entries.single().targetLanguageTag)
        assertEquals(1, glossary.forPair("en-GB", "fa").entries.size)
    }
}
