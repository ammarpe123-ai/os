package com.path.player.services

import com.path.player.services.TranslatedCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class OsSpeechRecognitionProviderTest {
    @Test
    fun acceptsSecureAndLocalDevelopmentUrls() {
        assertEquals("https://os.example", OsSpeechRecognitionProvider.normalizeBaseUrl(" https://os.example/ "))
        assertEquals("http://127.0.0.1:8787", OsSpeechRecognitionProvider.normalizeBaseUrl("http://127.0.0.1:8787"))
    }

    @Test
    fun rejectsInsecureRemoteAndCredentialUrls() {
        assertThrows(IllegalArgumentException::class.java) {
            OsSpeechRecognitionProvider.normalizeBaseUrl("http://public.example")
        }
        assertThrows(IllegalArgumentException::class.java) {
            OsSpeechRecognitionProvider.normalizeBaseUrl("https://user:pass@os.example")
        }
        assertThrows(IllegalArgumentException::class.java) {
            OsSpeechRecognitionProvider.normalizeBaseUrl("https://os.example?secret=1")
        }
    }

    @Test
    fun parsesTimestampedSegmentsIntoSubtitleCues() {
        val cues = OsSpeechRecognitionProvider.parseResponse(
            """{"language":"en","cues":[{"start_ms":250,"end_ms":1400,"text":"Hello"},{"start_ms":1600,"end_ms":2300,"text":"World"}]}"""
        )
        assertEquals(2, cues.size)
        assertEquals(TranslatedCue(250L, 1400L, "Hello"), cues[0])
        assertEquals(250L, cues[0].startMs)
        assertEquals(1400L, cues[0].endMs)
        assertEquals("World", cues[1].text)
    }

    @Test
    fun rejectsEmptyMissingUnorderedOrInvalidSegments() {
        assertThrows(java.io.IOException::class.java) {
            OsSpeechRecognitionProvider.parseResponse("""{"cues":[]}""")
        }
        assertThrows(java.io.IOException::class.java) {
            OsSpeechRecognitionProvider.parseResponse("""{"cues":[{"start_ms":0,"end_ms":0,"text":"bad"}]}""")
        }
        assertThrows(java.io.IOException::class.java) {
            OsSpeechRecognitionProvider.parseResponse("""{"cues":[{"start_ms":100,"end_ms":200,"text":"later"},{"start_ms":0,"end_ms":50,"text":"earlier"}]}""")
        }
    }
}
