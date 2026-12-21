package com.path.player.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleLanguagePreferenceTest {
    @Test
    fun `persian is the default target`() {
        assertEquals("fa", SubtitleLanguagePreference.normalize(null))
        assertEquals("fa", SubtitleLanguagePreference.normalize(""))
        assertEquals("fa", SubtitleLanguagePreference.DEFAULT_TARGET_LANGUAGE)
    }

    @Test
    fun `off disables translation`() {
        assertNull(SubtitleLanguagePreference.normalize("off"))
    }

    @Test
    fun `supported tags are normalized`() {
        assertEquals("fa", SubtitleLanguagePreference.normalize("fa-IR"))
        assertEquals("en", SubtitleLanguagePreference.normalize("EN"))
    }

    @Test
    fun `unsupported tags fall back to persian instead of being stored`() {
        assertEquals("fa", SubtitleLanguagePreference.normalize("xx-unknown"))
    }

    @Test
    fun `options start with persian`() {
        val options = SubtitleLanguagePreference.options()
        assertEquals("fa", options.first())
        assertTrue(options.all { com.path.player.services.TranslationLanguages.isSupported(it) })
    }
}
