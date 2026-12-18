package com.path.player.subtitles.diarization

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakerEmbeddingTest {

    @Test
    fun `constant silence frames produce no embedding`() {
        val frames = Array(20) { FloatArray(13) { -10f } }

        assertNull(SpeakerEmbedding.fromMfcc(frames))
    }

    @Test
    fun `non-finite frames produce no embedding`() {
        val frames = Array(20) { index ->
            FloatArray(13) { coefficient ->
                if (index == 5 && coefficient == 3) Float.NaN else index.toFloat() + coefficient
            }
        }

        assertNull(SpeakerEmbedding.fromMfcc(frames))
    }

    @Test
    fun `varying finite frames remain usable`() {
        val frames = Array(20) { index ->
            FloatArray(13) { coefficient -> index.toFloat() * 0.1f + coefficient }
        }

        val embedding = SpeakerEmbedding.fromMfcc(frames)

        assertTrue(embedding != null)
        assertTrue(SpeakerEmbedding.isUsable(embedding!!))
        assertFalse(SpeakerEmbedding.cosine(embedding, embedding).isNaN())
    }
}
