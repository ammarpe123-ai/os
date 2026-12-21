package com.path.player.studio.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenLanguageDetectorTest {
    private fun observation(
        index: Int,
        text: String,
        samples: List<TextLanguageSample> = emptyList(),
        speechMs: Long = 8_000L,
        words: Int = 10,
        container: String? = null,
        probeModel: String? = null,
        confidence: Float? = null
    ) = LanguageObservation(
        windowIndex = index,
        startMs = index * 20_000L,
        endMs = index * 20_000L + 20_000L,
        containerLanguageTag = container,
        probeModelLanguageTag = probeModel,
        speechDurationMs = speechMs,
        recognizedWords = words,
        meanAsrConfidence = confidence,
        text = text,
        textSamples = samples
    )

    private fun en(confidence: Float = 0.9f) =
        TextLanguageSample("en", confidence, 120)

    private fun fa(confidence: Float = 0.9f) =
        TextLanguageSample("fa", confidence, 120)

    @Test
    fun `two agreeing ML Kit windows decide the language`() {
        val detection = SpokenLanguageDetector.detect(
            listOf(
                observation(0, "hello there how are you", listOf(en()), probeModel = "en"),
                observation(1, "this is a second window", listOf(en()), probeModel = "en")
            )
        )
        assertTrue(detection.decided)
        assertEquals("en", detection.primaryLanguageTag)
        assertEquals(0.9f, detection.mlKitConfidence!!)
        assertFalse(detection.codeSwitching)
        assertTrue(detection.evidenceSources.contains(LidEvidenceSource.TEXT_IDENTIFICATION))
    }

    @Test
    fun `container tag alone is accepted with a single window`() {
        val detection = SpokenLanguageDetector.detect(
            listOf(observation(0, "", container = "eng", speechMs = 60_000L)),
            config = SpokenLanguageDetectorConfig(minConsecutiveWindows = 1)
        )
        assertTrue(detection.decided)
        assertEquals("en", detection.primaryLanguageTag)
        assertNull(detection.mlKitConfidence)
        assertTrue(detection.evidenceSources.contains(LidEvidenceSource.CONTAINER_TAG))
    }

    @Test
    fun `declared container metadata works even when duration is unknown`() {
        val detection = SpokenLanguageDetector.detect(
            listOf(observation(0, "", container = "eng", speechMs = 0L, words = 1)),
            config = SpokenLanguageDetectorConfig(
                minSpeechDurationMs = 0L,
                minConsecutiveWindows = 1,
                switchConsecutiveWindows = 1
            )
        )
        assertTrue(detection.decided)
        assertEquals("en", detection.primaryLanguageTag)
        assertTrue(detection.evidenceSources.contains(LidEvidenceSource.CONTAINER_TAG))
    }

    @Test
    fun `silence and music produce no language`() {
        val detection = SpokenLanguageDetector.detect(
            listOf(
                observation(0, "", speechMs = 0L, words = 0),
                observation(1, "", speechMs = 200L, words = 0)
            )
        )
        assertFalse(detection.decided)
        assertEquals(LanguageDetectionReason.NO_SPEECH, detection.reason)
    }

    @Test
    fun `very short speech is ignored`() {
        val detection = SpokenLanguageDetector.detect(
            listOf(
                observation(0, "hi", listOf(en()), speechMs = 400L, words = 1),
                observation(1, "ok", listOf(en()), speechMs = 300L, words = 1)
            )
        )
        assertFalse(detection.decided)
        assertEquals(LanguageDetectionReason.NO_SPEECH, detection.reason)
    }

    @Test
    fun `one contradictory window does not flip the decision`() {
        val detection = SpokenLanguageDetector.detect(
            listOf(
                observation(0, "hello there my friend", listOf(en()), probeModel = "en"),
                observation(1, "this is another line", listOf(en()), probeModel = "en"),
                observation(2, "سلام این یک خط است", listOf(fa()), probeModel = "fa"),
                observation(3, "and back to english", listOf(en()), probeModel = "en")
            )
        )
        assertTrue(detection.decided)
        assertEquals("en", detection.primaryLanguageTag)
        assertFalse(detection.languageChanged)
    }

    @Test
    fun `sustained change is accepted after hysteresis`() {
        val detection = SpokenLanguageDetector.detect(
            listOf(
                observation(0, "hello there my friend", listOf(en()), probeModel = "en"),
                observation(1, "this is another line", listOf(en()), probeModel = "en"),
                observation(2, "سلام این یک خط فارسی", listOf(fa()), probeModel = "fa"),
                observation(3, "و این هم خط دوم", listOf(fa()), probeModel = "fa")
            )
        )
        assertTrue(detection.decided)
        assertEquals("fa", detection.primaryLanguageTag)
        assertTrue(detection.languageChanged)
    }

    @Test
    fun `balanced evidence stays undecided`() {
        val detection = SpokenLanguageDetector.detect(
            listOf(
                observation(0, "hello there my friend", listOf(en()), probeModel = "en"),
                observation(1, "سلام این یک خط فارسی", listOf(fa()), probeModel = "fa")
            )
        )
        assertFalse(detection.decided)
        assertNull(detection.primaryLanguageTag)
        assertEquals(LanguageDetectionReason.AMBIGUOUS, detection.reason)
    }

    @Test
    fun `code switching is reported when both languages have enough windows`() {
        val detection = SpokenLanguageDetector.detect(
            listOf(
                observation(0, "hello there my friend", listOf(en()), probeModel = "en"),
                observation(1, "this is another line", listOf(en()), probeModel = "en"),
                observation(2, "سلام این یک خط فارسی", listOf(fa()), probeModel = "fa"),
                observation(3, "و این هم خط دوم", listOf(fa()), probeModel = "fa"),
                observation(4, "back to english again", listOf(en()), probeModel = "en"),
                observation(5, "one more english line", listOf(en()), probeModel = "en")
            )
        )
        assertTrue(detection.decided)
        assertEquals("en", detection.primaryLanguageTag)
        assertTrue(detection.codeSwitching)
        assertEquals("fa", detection.secondaryLanguageTag)
    }

    @Test
    fun `unsupported languages are ignored`() {
        val detection = SpokenLanguageDetector.detect(
            listOf(
                observation(0, "guten tag wie geht es", listOf(TextLanguageSample("de", 0.95f, 120))),
                observation(1, "das ist ein test", listOf(TextLanguageSample("de", 0.95f, 120)))
            )
        )
        assertFalse(detection.decided)
    }

    @Test
    fun `container metadata outweighs weak text disagreement`() {
        val detection = SpokenLanguageDetector.detect(
            listOf(
                observation(0, "سلام این خط", listOf(fa(0.6f)), container = "eng", probeModel = "fa"),
                observation(1, "و خط دوم", listOf(fa(0.6f)), container = "eng", probeModel = "fa")
            )
        )
        assertTrue(detection.decided)
        assertEquals("en", detection.primaryLanguageTag)
    }

    @Test
    fun `strong acoustic evidence overrides a wrong container tag`() {
        val detection = SpokenLanguageDetector.detect(
            listOf(
                observation(0, "این یک متن فارسی روشن است ".repeat(5), listOf(fa(0.95f)), container = "eng", probeModel = "fa", confidence = 0.9f),
                observation(1, "و این هم خط دوم فارسی است ".repeat(5), listOf(fa(0.95f)), container = "eng", probeModel = "fa", confidence = 0.9f)
            )
        )
        assertTrue(detection.decided)
        assertEquals("fa", detection.primaryLanguageTag)
    }

    @Test
    fun `legacy language names normalize to base codes`() {
        assertEquals("en", SpokenLanguageDetector.normalizeTag("English"))
        assertEquals("fa", SpokenLanguageDetector.normalizeTag("fas"))
        assertEquals("fa", SpokenLanguageDetector.normalizeTag("fa-IR"))
        assertEquals("en", SpokenLanguageDetector.normalizeTag("en_US"))
        assertNull(SpokenLanguageDetector.normalizeTag("und"))
        assertNull(SpokenLanguageDetector.normalizeTag("zxx"))
    }
}
