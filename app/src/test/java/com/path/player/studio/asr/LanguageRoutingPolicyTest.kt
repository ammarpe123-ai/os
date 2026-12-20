package com.path.player.studio.asr

import com.path.player.studio.InstalledLocalModel
import com.path.player.studio.LocalModelFormat
import com.path.player.studio.LocalModelKind
import com.path.player.studio.ModelDefinition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageRoutingPolicyTest {
    private fun model(id: String, languageTag: String?) = InstalledLocalModel(
        id = id,
        kind = LocalModelKind.SPEECH_TO_TEXT,
        displayName = id,
        fileName = "$id.zip",
        sizeBytes = 1_000L,
        sha256 = "a".repeat(64),
        importedAtMs = 1L,
        format = LocalModelFormat.VOSK_DIRECTORY,
        languageTag = languageTag
    )

    private fun definition(id: String, languageTag: String) = ModelDefinition(
        id = id,
        kind = LocalModelKind.SPEECH_TO_TEXT,
        displayName = id,
        description = "",
        approximateSizeBytes = 1_000L,
        license = "Apache-2.0",
        projectUrl = "https://example.com",
        expectedFileName = "$id.zip",
        format = LocalModelFormat.VOSK_DIRECTORY,
        languageTag = languageTag
    )

    private val catalog = listOf(
        definition("vosk-en", "en-US"),
        definition("vosk-fa", "fa-IR")
    )
    private val installed = listOf(model("vosk-en", "en-US"), model("vosk-fa", "fa-IR"))
    private val supports: (String, String) -> Boolean = { source, target ->
        source in setOf("en", "fa") && target in setOf("en", "fa") && source != target
    }

    @Test
    fun `english source with persian target translates with english model`() {
        val routing = LanguageRoutingPolicy.route("en", "fa", installed, catalog, supports)
        assertTrue(routing is LanguageRouting.Ready)
        routing as LanguageRouting.Ready
        assertEquals("vosk-en", routing.modelId)
        assertEquals("fa", routing.targetLanguageTag)
        assertTrue(routing.translate)
    }

    @Test
    fun `persian source with persian target only transcribes`() {
        val routing = LanguageRoutingPolicy.route("fa", "fa", installed, catalog, supports)
        routing as LanguageRouting.Ready
        assertEquals("vosk-fa", routing.modelId)
        assertEquals(false, routing.translate)
        assertTrue(routing.warnings.isNotEmpty())
    }

    @Test
    fun `missing same language model is an actionable failure`() {
        val onlyPersian = listOf(model("vosk-fa", "fa-IR"))
        val routing = LanguageRoutingPolicy.route("en", "fa", onlyPersian, catalog, supports)
        assertTrue(routing is LanguageRouting.NeedsModel)
        assertTrue((routing as LanguageRouting.NeedsModel).message.contains("انگلیسی"))
    }

    @Test
    fun `unknown source stays undecided instead of guessing`() {
        assertTrue(LanguageRoutingPolicy.route(null, "fa", installed, catalog, supports) is LanguageRouting.Undecided)
        assertTrue(LanguageRoutingPolicy.route("und", "fa", installed, catalog, supports) is LanguageRouting.Undecided)
    }

    @Test
    fun `regional source tags route to the base language model`() {
        val routing = LanguageRoutingPolicy.route("en-US", "fa-IR", installed, catalog, supports)
        routing as LanguageRouting.Ready
        assertEquals("vosk-en", routing.modelId)
        assertEquals("fa", routing.targetLanguageTag)
    }

    @Test
    fun `unsupported source language is rejected`() {
        val routing = LanguageRoutingPolicy.route("de", "fa", installed, catalog, supports)
        assertTrue(routing is LanguageRouting.Unsupported)
    }

    @Test
    fun `unsupported translation pair is rejected`() {
        val routing = LanguageRoutingPolicy.route("en", "fa", installed, catalog) { _, _ -> false }
        assertTrue(routing is LanguageRouting.Unsupported)
    }

    @Test
    fun `model language falls back to the catalog definition`() {
        val withoutTag = listOf(model("vosk-fa", null))
        val routing = LanguageRoutingPolicy.route("fa", "en", withoutTag, catalog, supports)
        routing as LanguageRouting.Ready
        assertEquals("vosk-fa", routing.modelId)
    }
}
