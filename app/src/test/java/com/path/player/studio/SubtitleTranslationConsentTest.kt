package com.path.player.studio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleTranslationConsentTest {
    @Test
    fun `translation off needs no consent`() {
        assertFalse(SubtitleTranslationConsent.requiresConsent(null, "en"))
        assertFalse(SubtitleTranslationConsent.requiresConsent("", "en"))
    }

    @Test
    fun `automatic source asks because the source is still unknown`() {
        assertTrue(SubtitleTranslationConsent.requiresConsent("fa", null))
    }

    @Test
    fun `same source and target needs no consent`() {
        assertFalse(SubtitleTranslationConsent.requiresConsent("fa", "fa"))
        assertFalse(SubtitleTranslationConsent.requiresConsent("fa-IR", "fa"))
        assertFalse(SubtitleTranslationConsent.requiresConsent("en-US", "en"))
    }

    @Test
    fun `different source and target asks for consent`() {
        assertTrue(SubtitleTranslationConsent.requiresConsent("fa", "en"))
        assertTrue(SubtitleTranslationConsent.requiresConsent("en", "fa"))
    }
}
