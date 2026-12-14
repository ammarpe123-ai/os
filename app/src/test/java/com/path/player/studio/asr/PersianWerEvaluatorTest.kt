package com.path.player.studio.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianWerEvaluatorTest {

    @Test
    fun `identical text scores zero errors`() {
        val (word, character) = PersianWerEvaluator.score("سلام دنیا", "سلام دنیا")
        assertEquals(0, word.errors)
        assertEquals(0, character.distance)
    }

    @Test
    fun `counts substitutions deletions and insertions`() {
        assertEquals(1, PersianWerEvaluator.score("کتاب من", "کتاب تو").first.substitutions)
        assertEquals(1, PersianWerEvaluator.score("کتاب من", "کتاب").first.deletions)
        assertEquals(1, PersianWerEvaluator.score("کتاب", "کتاب من").first.insertions)
    }

    @Test
    fun `normalization prevents false errors from arabic letter variants`() {
        val (word, character) = PersianWerEvaluator.score("\u0643\u062A\u0627\u0628 \u0645\u0646", "\u06A9\u062A\u0627\u0628 \u0645\u0646")
        assertEquals(0, word.errors)
        assertEquals(0, character.distance)
    }

    @Test
    fun `tokenizer drops surrounding punctuation`() {
        assertEquals(listOf("سلام", "دنیا"), PersianWerEvaluator.tokenize("سلام، دنیا!"))
    }

    @Test
    fun `corpus parser accepts two and three column rows`() {
        val samples = PersianWerCorpus.parseTsv(
            """
            # a comment
            سلام دنیا	سلام دنیا
            s2	کتاب من	کتاب تو
            """.trimIndent()
        )
        assertEquals(2, samples.size)
        assertEquals("line-2", samples[0].id)
        assertEquals("s2", samples[1].id)
        assertThrows(IllegalArgumentException::class.java) {
            PersianWerCorpus.parseTsv("only-one-column")
        }
    }

    @Test
    fun `rejects an utterance too long for bounded exact alignment`() {
        val longReference = List(2_001) { "کلمه" }.joinToString(" ")
        assertThrows(IllegalArgumentException::class.java) {
            PersianWerEvaluator.score(longReference, "کلمه")
        }
    }

    @Test
    fun `aggregate report matches hand computed totals and prints metrics`() {
        val samples = listOf(
            PersianEvaluationSample("a", "اب پت", "اب پت"),
            PersianEvaluationSample("b", "اب پت", "اب تت"),
            PersianEvaluationSample("c", "سلام", "سلام دنیا")
        )
        val report = PersianWerEvaluator.evaluateCorpus(samples)

        assertEquals(3, report.utterances)
        assertEquals(5, report.word.referenceWords)
        assertEquals(1, report.word.substitutions)
        assertEquals(0, report.word.deletions)
        assertEquals(1, report.word.insertions)
        assertEquals(0.4, report.wer, 1e-9)

        assertEquals(12, report.character.referenceCharacters)
        assertEquals(1, report.character.substitutions)
        assertEquals(4, report.character.insertions)
        assertEquals(5.0 / 12.0, report.cer, 1e-9)

        val formatted = PersianWerEvaluator.format(report)
        assertTrue(formatted.contains("WER=0.4000"))
        assertTrue(formatted.contains("CER=0.4167"))
        println("Persian evaluation self-check: $formatted")
    }
}
