package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySearchNormalizerTest {
    @Test
    fun arabicYehAndPersianYehMatch() {
        assertEquals(
            normalizeLibrarySearchText("فیلم ایرانی"),
            normalizeLibrarySearchText("فيلم ايراني")
        )
    }

    @Test
    fun arabicKafAndPersianKafMatch() {
        assertEquals(
            normalizeLibrarySearchText("کتاب"),
            normalizeLibrarySearchText("كتاب")
        )
    }

    @Test
    fun diacriticsTatweelAndZeroWidthNonJoinerDoNotBlockMatching() {
        val normalized = normalizeLibrarySearchText("مُـس‌تَند")
        assertTrue(normalized.contains(normalizeLibrarySearchText("مستند")))
    }

    @Test
    fun compatibilityCharactersAndLatinCaseAreNormalized() {
        assertEquals(
            normalizeLibrarySearchText("OS Player 2026"),
            normalizeLibrarySearchText("ＯＳ Ｐｌａｙｅｒ ２０２６")
        )
    }

    @Test
    fun blankAndWhitespaceQueriesRemainBlank() {
        assertEquals("", normalizeLibrarySearchText("  \t\n "))
    }

    @Test
    fun alefMaqsuraFoldsToPersianYeh() {
        assertEquals(normalizeLibrarySearchText("موسیقی"), normalizeLibrarySearchText("موسيق\u0649"))
    }

    @Test
    fun tatweelAndDiacriticsAreRemovedExactly() {
        assertEquals("سلام", normalizeLibrarySearchText("س\u0640\u0640لام"))
        assertEquals("کتب", normalizeLibrarySearchText("كَتَب"))
    }

    @Test
    fun zeroWidthNonJoinerIsRemovedExactly() {
        assertEquals("کتابها", normalizeLibrarySearchText("کتاب\u200Cها"))
    }

    @Test
    fun whitespaceRunsCollapseAndTheKeyIsTrimmed() {
        assertEquals("a b", normalizeLibrarySearchText("   a \t\n  b   "))
    }

    @Test
    fun ligaturesFoldThroughNfkc() {
        assertEquals("fi", normalizeLibrarySearchText("\uFB01"))
    }

    @Test
    fun emptyInputStaysEmpty() {
        assertEquals("", normalizeLibrarySearchText(""))
    }

    @Test
    fun normalizingTwiceIsStable() {
        val once = normalizeLibrarySearchText("  کتاب‌های  قدیمی\u0640 The Matrix  ")
        assertEquals(once, normalizeLibrarySearchText(once))
    }

    @Test
    fun fourSpellingsOfOneTitleCollapseToASingleKey() {
        val variants = listOf("موسيقي", "موسیقی", "موس\u064Aق\u0649", "  موسیقی ")
        assertEquals(1, variants.map(::normalizeLibrarySearchText).toSet().size)
    }

    @Test
    fun persianDigitsAreNotFoldedToAscii() {
        // Pinning current behaviour: this key does not convert numerals, so an ASCII query does not
        // match a Persian-numeral title. Changing that needs a deliberate product decision.
        assertEquals("۱۹۸۴", normalizeLibrarySearchText("۱۹۸۴"))
        assertTrue(normalizeLibrarySearchText("۱۹۸۴") != normalizeLibrarySearchText("1984"))
    }

    @Test
    fun everyLetterOfAPersianTitleSurvivesTheKey() {
        val key = normalizeLibrarySearchText("کتاب‌های قدیمی")
        assertTrue(key.contains("کتابهای"))
        assertTrue(key.contains("قدیمی"))
    }
}
