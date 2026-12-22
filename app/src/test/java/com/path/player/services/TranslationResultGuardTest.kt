package com.path.player.services

import com.path.player.subtitles.BilingualLineOrder
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** OS 5.2 audit UI-1: a pending translation is only valid for the form that produced it. */
class TranslationResultGuardTest {

    private val original = TranslationRequestSignature(
        sourceLanguageTag = "en",
        targetLanguageTag = "fa",
        bilingual = false,
        lineOrder = BilingualLineOrder.TRANSLATION_FIRST,
        onDevice = true,
        serverUrl = ""
    )

    @Test
    fun `the result guard rejects a changed language order or engine`() {
        assertTrue(TranslationResultGuard.isCurrent(original, original.copy()))
        assertFalse(TranslationResultGuard.isCurrent(original, original.copy(targetLanguageTag = "ar")))
        assertFalse(TranslationResultGuard.isCurrent(original, original.copy(sourceLanguageTag = "de")))
        assertFalse(TranslationResultGuard.isCurrent(original, original.copy(bilingual = true)))
        assertFalse(
            TranslationResultGuard.isCurrent(
                original,
                original.copy(lineOrder = BilingualLineOrder.SOURCE_FIRST)
            )
        )
        assertFalse(TranslationResultGuard.isCurrent(original, original.copy(onDevice = false)))
        assertFalse(
            TranslationResultGuard.isCurrent(
                original,
                original.copy(serverUrl = "https://os.example")
            )
        )
    }
}
