package com.path.player.studio.asr

import com.path.player.studio.InstalledLocalModel
import com.path.player.studio.LocalModelCatalog
import com.path.player.studio.LocalModelFormat
import com.path.player.studio.LocalModelKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrLanguagePolicyTest {

    private fun installed(id: String, languageTag: String?): InstalledLocalModel =
        InstalledLocalModel(
            id = id,
            kind = LocalModelKind.SPEECH_TO_TEXT,
            displayName = id,
            fileName = "$id/model",
            sizeBytes = 1L,
            sha256 = "a".repeat(64),
            importedAtMs = 1L,
            format = LocalModelFormat.VOSK_DIRECTORY,
            languageTag = languageTag
        )

    @Test
    fun `maps known language tags`() {
        assertEquals(AsrLanguage.PERSIAN, AsrLanguagePolicy.languageOf("fa-IR"))
        assertEquals(AsrLanguage.PERSIAN, AsrLanguagePolicy.languageOf("fa"))
        assertEquals(AsrLanguage.ENGLISH, AsrLanguagePolicy.languageOf("en-US"))
        assertEquals(AsrLanguage.UNKNOWN, AsrLanguagePolicy.languageOf("de-DE"))
        assertEquals(AsrLanguage.UNKNOWN, AsrLanguagePolicy.languageOf(null))
    }

    @Test
    fun `accepts a matching persian model`() {
        val model = installed("vosk-small-fa-0.42", "fa-IR")
        val definition = LocalModelCatalog.definition("vosk-small-fa-0.42")
        val result = AsrLanguagePolicy.checkModel("fa-IR", model, definition)
        assertTrue(result.compatible)
        assertNull(result.reason)
    }

    @Test
    fun `rejects a persian request on an english model`() {
        val model = installed("vosk-small-en-us-0.15", "en-US")
        val definition = LocalModelCatalog.definition("vosk-small-en-us-0.15")
        val result = AsrLanguagePolicy.checkModel("fa-IR", model, definition)
        assertFalse(result.compatible)
        assertNotNull(result.reason)
    }

    @Test
    fun `rejects a model whose stored language disagrees with the catalog`() {
        val model = installed("vosk-small-fa-0.42", "fa-IR")
        val definition = LocalModelCatalog.definition("vosk-small-en-us-0.15")
        val result = AsrLanguagePolicy.checkModel(null, model, definition)
        assertFalse(result.compatible)
    }

    @Test
    fun `rejects an unknown model language`() {
        val model = installed("imported", null)
        val result = AsrLanguagePolicy.checkModel(null, model, null)
        assertFalse(result.compatible)
    }

    @Test
    fun `detects an obvious script mismatch`() {
        assertNotNull(AsrLanguagePolicy.detectScriptMismatch(AsrLanguage.PERSIAN, "hello world"))
        assertNotNull(AsrLanguagePolicy.detectScriptMismatch(AsrLanguage.ENGLISH, "سلام دنیا"))
        assertNull(AsrLanguagePolicy.detectScriptMismatch(AsrLanguage.PERSIAN, "سلام دنیا"))
        assertNull(AsrLanguagePolicy.detectScriptMismatch(AsrLanguage.UNKNOWN, "hello"))
    }
}
