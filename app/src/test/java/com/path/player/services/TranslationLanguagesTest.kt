package com.path.player.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationLanguagesTest {

    @Test
    fun `supported set matches the bundled ML Kit runtime`() {
        assertEquals(59, TranslationLanguages.supportedBaseCodes.size)
        assertTrue(TranslationLanguages.isSupported("ht"))
        assertTrue(TranslationLanguages.isSupported("tl"))
    }

    @Test
    fun `reduces regional tags to base codes`() {
        assertEquals("fa", TranslationLanguages.baseCode("fa-IR"))
        assertEquals("en", TranslationLanguages.baseCode("en_US"))
        assertEquals("zh", TranslationLanguages.baseCode("zh-Hans-CN"))
    }

    @Test
    fun `persian is supported and maps to ml kit code`() {
        assertEquals("fa", TranslationLanguages.mlKitCode("fa-IR"))
        assertTrue(TranslationLanguages.isSupported("fa"))
    }

    @Test
    fun `unknown language is rejected`() {
        assertNull(TranslationLanguages.mlKitCode("xx"))
        assertFalse(TranslationLanguages.isSupported("klingon"))
    }

    @Test
    fun `persian and arabic are rtl`() {
        assertTrue(TranslationLanguages.isRtl("fa-IR"))
        assertTrue(TranslationLanguages.isRtl("ar"))
        assertFalse(TranslationLanguages.isRtl("en"))
    }

    @Test
    fun `translation requires two distinct supported languages`() {
        assertTrue(TranslationLanguages.canTranslate("en", "fa"))
        assertFalse(TranslationLanguages.canTranslate("fa", "fa-IR"))
        assertFalse(TranslationLanguages.canTranslate("xx", "fa"))
        assertFalse(TranslationLanguages.canTranslate("en", "yy"))
    }

    @Test
    fun `display name is localized for common languages`() {
        assertEquals("فارسی", TranslationLanguages.displayName("fa"))
        assertEquals("انگلیسی", TranslationLanguages.displayName("en-US"))
    }
}
