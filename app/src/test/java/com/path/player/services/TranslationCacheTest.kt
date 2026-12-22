package com.path.player.services

import com.path.player.subtitles.TranslationTerm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TranslationCacheTest {

    private fun key(
        text: String = "hello",
        provider: String = "p",
        model: String = "1",
        glossary: String = "0",
        context: String = ""
    ) = TranslationCacheKey("en", "fa", provider, model, glossary, text, context)

    @Test
    fun `a stored translation is returned for the same key`() {
        val cache = TranslationCache()
        cache.put(key(), "سلام")
        assertEquals("سلام", cache.get(key()))
    }

    @Test
    fun `provider model and glossary revisions are part of the key`() {
        val cache = TranslationCache()
        cache.put(key(), "سلام")
        assertNull(cache.get(key(provider = "other")))
        assertNull(cache.get(key(model = "2")))
        assertNull(cache.get(key(glossary = "abc")))
        assertNull(cache.get(key(context = "joined sentence")))
    }

    @Test
    fun `the least recently used entry is evicted at the entry cap`() {
        val cache = TranslationCache(maxEntries = 2, maxCharacters = 10_000)
        cache.put(key("one"), "یک")
        cache.put(key("two"), "دو")
        assertEquals("یک", cache.get(key("one")))
        cache.put(key("three"), "سه")
        assertEquals(2, cache.size)
        assertNull(cache.get(key("two")))
        assertEquals("سه", cache.get(key("three")))
    }

    @Test
    fun `the character cap keeps memory bounded`() {
        val cache = TranslationCache(maxEntries = 100, maxCharacters = 30)
        cache.put(key("a".repeat(20)), "ب".repeat(20))
        assertEquals(0, cache.size)
    }

    @Test
    fun `a blank translation is never cached`() {
        val cache = TranslationCache()
        cache.put(key(), "   ")
        assertNull(cache.get(key()))
    }

    @Test
    fun `glossary revision changes when an entry changes`() {
        val first = TranslationCache.glossaryVersion(listOf(TranslationTerm("Harry", "هری")))
        val same = TranslationCache.glossaryVersion(listOf(TranslationTerm("Harry", "هری")))
        val changed = TranslationCache.glossaryVersion(listOf(TranslationTerm("Harry", "هری پاتر")))
        assertEquals(first, same)
        assertNotEquals(first, changed)
        assertEquals("0", TranslationCache.glossaryVersion(emptyList()))
    }
}
