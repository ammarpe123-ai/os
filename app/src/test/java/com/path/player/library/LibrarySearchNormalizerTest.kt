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
}
