package com.path.player.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationContextPolicyTest {

    private fun capabilities(context: Int) = TranslationCapabilities(
        providerId = "fake",
        displayName = "Fake provider",
        offlineAfterDownload = true,
        requiresNetworkForFirstUse = false,
        requiresNetworkAlways = false,
        contextWindowCues = context,
        supportsGlossaryVerification = false,
        modelDownloadBytes = null,
        notes = ""
    )

    @Test
    fun `ml kit is always a single cue provider`() {
        val mlKit = MlKitTranslationProvider.CAPABILITIES
        assertEquals(listOf(1), TranslationContextPolicy.supportedWindowSizes(mlKit))
        assertFalse(TranslationContextPolicy.supportsContext(mlKit))
        assertEquals(1, TranslationContextPolicy.resolve(null, mlKit))
        assertEquals(1, TranslationContextPolicy.resolve(3, mlKit))
    }

    @Test
    fun `the os server is always a single cue provider`() {
        val server = OsTranslationProvider.CAPABILITIES
        assertEquals(listOf(1), TranslationContextPolicy.supportedWindowSizes(server))
        assertFalse(TranslationContextPolicy.supportsContext(server))
        assertEquals(1, TranslationContextPolicy.resolve(3, server))
    }

    @Test
    fun `a capable provider offers every window up to its real limit`() {
        val provider = capabilities(3)
        assertEquals(listOf(1, 2, 3), TranslationContextPolicy.supportedWindowSizes(provider))
        assertTrue(TranslationContextPolicy.supportsContext(provider))
        assertEquals(3, TranslationContextPolicy.resolve(null, provider))
        assertEquals(2, TranslationContextPolicy.resolve(2, provider))
        assertEquals(3, TranslationContextPolicy.resolve(9, provider))
    }

    @Test
    fun `a malformed request never turns context off for a capable provider accidentally`() {
        val provider = capabilities(3)
        assertEquals(1, TranslationContextPolicy.resolve(0, provider))
        assertEquals(1, TranslationContextPolicy.resolve(-4, provider))
    }

    @Test
    fun `a provider wider than the engine cap is clamped`() {
        val provider = capabilities(8)
        assertEquals(listOf(1, 2, 3), TranslationContextPolicy.supportedWindowSizes(provider))
        assertEquals(3, TranslationContextPolicy.resolve(8, provider))
        assertEquals(3, TranslationContextPolicy.resolve(null, provider))
    }

    @Test
    fun `a single cue provider is never asked for context`() {
        val provider = capabilities(1)
        assertEquals(listOf(1), TranslationContextPolicy.supportedWindowSizes(provider))
        assertEquals(1, TranslationContextPolicy.resolve(3, provider))
    }
}
