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
}
