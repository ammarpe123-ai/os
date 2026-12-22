package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationGlossaryTest {

    @Test
    fun `entries are trimmed deduplicated and validated`() {
        val glossary = TranslationGlossary.of(
            listOf(
                TranslationTerm("  Harry ", " هری "),
                TranslationTerm("harry", "هری دیگر"),
                TranslationTerm("H", "ه"),
                TranslationTerm("", "خالی"),
                TranslationTerm("Same", "same"),
                TranslationTerm("a".repeat(TranslationTerm.MAX_TERM_LENGTH + 1), "x")
            )
        )
        assertEquals(1, glossary.entries.size)
        assertEquals("Harry", glossary.entries.single().source)
        assertEquals("هری", glossary.entries.single().target)
    }

    @Test
    fun `a translation that keeps the agreed term is accepted unchanged`() {
        val glossary = TranslationGlossary.of(listOf(TranslationTerm("Harry", "هری")))
        val result = glossary.enforce("Harry arrived.", "هری رسید.")
        assertTrue(result is TermEnforcement.Accepted)
        assertEquals("هری رسید.", (result as TermEnforcement.Accepted).text)
        assertFalse(result.repaired)
    }

    @Test
    fun `a name the model left untouched is replaced deterministically`() {
        val glossary = TranslationGlossary.of(listOf(TranslationTerm("Harry", "هری")))
        val result = glossary.enforce("Harry arrived.", "Harry رسید.")
        assertTrue(result is TermEnforcement.Accepted)
        assertEquals("هری رسید.", (result as TermEnforcement.Accepted).text)
        assertTrue(result.repaired)
    }

    @Test
    fun `a dropped required term is rejected instead of showing a wrong name`() {
        val glossary = TranslationGlossary.of(listOf(TranslationTerm("Harry", "هری")))
        val result = glossary.enforce("Harry arrived.", "هاري رسید.")
        assertTrue(result is TermEnforcement.Rejected)
        assertEquals("Harry", (result as TermEnforcement.Rejected).missing.single().source)
    }

    @Test
    fun `an optional term never rejects the cue`() {
        val glossary = TranslationGlossary.of(
            listOf(TranslationTerm("Hogwarts", "هاگوارتز", required = false))
        )
        val result = glossary.enforce("Hogwarts is far.", "مدرسه دور است.")
        assertTrue(result is TermEnforcement.Accepted)
    }

    @Test
    fun `a term absent from the source line does not constrain its translation`() {
        val glossary = TranslationGlossary.of(listOf(TranslationTerm("Harry", "هری")))
        val result = glossary.enforce("Ron arrived.", "ران رسید.")
        assertTrue(result is TermEnforcement.Accepted)
    }

    @Test
    fun `a term is not matched inside a longer word`() {
        val glossary = TranslationGlossary.of(listOf(TranslationTerm("Ali", "علی")))
        val result = glossary.enforce("Alice left.", "Alice رفت.")
        assertTrue(result is TermEnforcement.Accepted)
        assertEquals("Alice رفت.", (result as TermEnforcement.Accepted).text)
        assertFalse(result.repaired)
    }

    @Test
    fun `a Persian term is not matched inside a longer Persian word`() {
        val glossary = TranslationGlossary.of(listOf(TranslationTerm("علی", "Ali")))
        val result = glossary.enforce("علیه ظلم ایستاد.", "علیه ظلم ایستاد.")
        assertTrue(result is TermEnforcement.Accepted)
        assertFalse((result as TermEnforcement.Accepted).repaired)
    }
}
