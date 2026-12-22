package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationGlossaryStoreTest {

    @Test
    fun `add remove and reload round-trip through the stored JSON`() {
        val store = TranslationGlossaryStore.inMemory()
        store.add(TranslationTerm("Harry", "هری"))
        store.add(TranslationTerm("Hogwarts", "هاگوارتز"))
        assertEquals(2, store.load().entries.size)

        store.remove("harry")
        assertEquals(1, store.load().entries.size)
        assertEquals("Hogwarts", store.load().entries.single().source)
    }

    @Test
    fun `a malformed or oversized store loads as empty instead of crashing`() {
        assertTrue(TranslationGlossaryStore.parse("{not json").isEmpty())
        assertTrue(TranslationGlossaryStore.parse("x".repeat(70 * 1024)).isEmpty())
        assertTrue(TranslationGlossaryStore.parse(null).isEmpty())
    }

    @Test
    fun `a stored entry keeps its required flag`() {
        val json = TranslationGlossaryStore.serialize(
            listOf(TranslationTerm("Harry", "هری", required = false))
        )
        val parsed = TranslationGlossaryStore.parse(json).single()
        assertEquals(false, parsed.required)
    }

    @Test
    fun `removing a scoped entry leaves the other language pair intact`() {
        val store = TranslationGlossaryStore.inMemory()
        store.add(
            TranslationTerm(
                "Sara", "سارا",
                sourceLanguageTag = "en", targetLanguageTag = "fa"
            )
        )
        store.add(
            TranslationTerm(
                "Sara", "Sarah",
                sourceLanguageTag = "fa", targetLanguageTag = "en"
            )
        )
        store.remove("Sara", "en", "fa")
        assertEquals(1, store.load().entries.size)
        assertEquals("en", store.load().entries.single().targetLanguageTag)
        assertEquals("Sarah", store.load().entries.single().target)
    }

    @Test
    fun `removing an unscoped entry does not delete a pair-scoped entry`() {
        val store = TranslationGlossaryStore.inMemory()
        store.add(TranslationTerm("Harry", "هری"))
        store.add(
            TranslationTerm(
                "Harry", "هری پاتر",
                sourceLanguageTag = "en", targetLanguageTag = "fa"
            )
        )
        store.remove("Harry")
        assertEquals(1, store.load().entries.size)
        assertEquals("هری پاتر", store.load().entries.single().target)
    }
}
