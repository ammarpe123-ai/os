package com.path.player.subtitles.diarization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiarizationEvaluatorTest {

    @Test
    fun `perfect prediction scores one`() {
        val score = DiarizationEvaluator.score(
            reference = listOf(0, 1, 0, 1),
            predicted = listOf(0, 1, 0, 1)
        )
        assertEquals(1.0, score.accuracy, 1e-9)
        assertEquals(2, score.referenceSpeakers)
        assertEquals(0, score.speakerCountError)
    }

    @Test
    fun `relabeled prediction still scores one`() {
        // Predicted ids 7/9 correspond to reference 0/1; order-independent scoring must accept it.
        val score = DiarizationEvaluator.score(
            reference = listOf(0, 1, 0, 1),
            predicted = listOf(9, 7, 9, 7)
        )
        assertEquals(1.0, score.accuracy, 1e-9)
    }

    @Test
    fun `unknown predictions count as errors`() {
        val score = DiarizationEvaluator.score(
            reference = listOf(0, 1, 0, 1),
            predicted = listOf(0, -1, 0, -1)
        )
        assertEquals(0.5, score.accuracy, 1e-9)
    }

    @Test
    fun `wrong grouping reduces accuracy`() {
        val score = DiarizationEvaluator.score(
            reference = listOf(0, 1, 0, 1),
            predicted = listOf(0, 0, 1, 1)
        )
        assertTrue(score.accuracy < 1.0)
    }
}
