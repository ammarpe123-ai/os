package com.path.player.services

import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class OsTranslationProviderTest {
    @Test
    fun acceptsSecureServerAndLocalDevelopmentHosts() {
        assertEquals("https://os.example", OsTranslationProvider.normalizeBaseUrl(" https://os.example/ "))
        assertEquals("http://127.0.0.1:8787", OsTranslationProvider.normalizeBaseUrl("http://127.0.0.1:8787"))
        assertEquals("http://10.0.2.2:8787", OsTranslationProvider.normalizeBaseUrl("http://10.0.2.2:8787"))
    }

    @Test
    fun rejectsInsecureRemoteAndCredentialBearingUrls() {
        assertThrows(IllegalArgumentException::class.java) {
            OsTranslationProvider.normalizeBaseUrl("http://public.example")
        }
        assertThrows(IllegalArgumentException::class.java) {
            OsTranslationProvider.normalizeBaseUrl("https://user:pass@os.example")
        }
        assertThrows(IllegalArgumentException::class.java) {
            OsTranslationProvider.normalizeBaseUrl("https://os.example?token=secret")
        }
    }

    @Test
    fun parsesTranslationAndPreservesBothCueBoundaries() {
        val source = listOf(SubtitleCue(100L, 800L, "Hello"))
        val result = OsTranslationProvider.parseResponse(
            """{"cues":[{"start_ms":100,"end_ms":800,"text":"سلام"}]}""",
            source
        )
        assertEquals(100L, result.single().startMs)
        assertEquals(800L, result.single().endMs)
        assertEquals("سلام", result.single().text)
    }

    @Test
    fun rejectsChangedTimingMissingCuesAndEmptyText() {
        val source = listOf(SubtitleCue(100L, 800L, "Hello"))
        assertThrows(java.io.IOException::class.java) {
            OsTranslationProvider.parseResponse(
                """{"cues":[{"start_ms":100,"end_ms":900,"text":"سلام"}]}""", source
            )
        }
        assertThrows(java.io.IOException::class.java) {
            OsTranslationProvider.parseResponse("""{"cues":[]}""", source)
        }
        assertThrows(java.io.IOException::class.java) {
            OsTranslationProvider.parseResponse(
                """{"cues":[{"start_ms":100,"end_ms":800,"text":" "}]}""", source
            )
        }
    }
}
