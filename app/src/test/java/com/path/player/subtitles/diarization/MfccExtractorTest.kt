package com.path.player.subtitles.diarization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class MfccExtractorTest {

    private fun tone(freq: Double, seconds: Double, sampleRate: Int = 16_000): FloatArray {
        val count = (seconds * sampleRate).toInt()
        return FloatArray(count) { index ->
            (0.5 * sin(2.0 * PI * freq * index / sampleRate)).toFloat()
        }
    }

    @Test
    fun `fft of an impulse is flat`() {
        val re = doubleArrayOf(1.0, 0.0, 0.0, 0.0)
        val im = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
        MfccExtractor.fft(re, im)
        re.forEach { assertEquals(1.0, it, 1e-9) }
    }

    @Test
    fun `short clip produces no frames`() {
        val extractor = MfccExtractor()
        assertTrue(extractor.compute(FloatArray(100)).isEmpty())
    }

    @Test
    fun `longer clip produces aligned frames with the expected coefficient count`() {
        val extractor = MfccExtractor()
        val frames = extractor.compute(tone(440.0, 0.5))
        assertTrue(frames.isNotEmpty())
        assertTrue(frames.all { it.size == MfccExtractor.DEFAULT_CEPSTRA })
    }

    @Test
    fun `different tones yield different cepstra`() {
        val extractor = MfccExtractor()
        val low = SpeakerEmbedding.fromMfcc(extractor.compute(tone(200.0, 1.0)))
        val high = SpeakerEmbedding.fromMfcc(extractor.compute(tone(2_000.0, 1.0)))
        assertTrue(low != null && high != null)
        val similarity = SpeakerEmbedding.cosine(low!!, high!!)
        assertTrue("Expected distinct spectra, similarity=$similarity", similarity < 0.98)
    }
}
