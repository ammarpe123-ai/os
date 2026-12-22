package com.path.player.services

import com.path.player.subtitles.TranslationTerm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationBenchmarkTest {

    private fun corpus(): List<TranslationEvalSample> {
        val text = javaClass.classLoader!!
            .getResourceAsStream("translation-eval/fa-en-corpus.tsv")!!
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        return TranslationBenchmark.parseTsv(text)
    }

    @Test
    fun `the corpus parses and covers both directions and every category`() {
        val samples = corpus()
        assertTrue(samples.size >= 15)
        assertTrue(samples.any { it.sourceLanguageTag == "en" && it.targetLanguageTag == "fa" })
        assertTrue(samples.any { it.sourceLanguageTag == "fa" && it.targetLanguageTag == "en" })
        assertEquals(
            TranslationEvalCategory.entries.toSet(),
            samples.map { it.category }.toSet()
        )
    }

    @Test
    fun `a perfect reference scores one and preserves every constraint`() {
        val samples = corpus()
        val report = TranslationBenchmark.evaluate(samples, samples.associate { it.id to it.reference })
        assertEquals(1.0, report.meanChrF, 0.0001)
        assertEquals(1.0, report.meanTokenF1, 0.0001)
        assertEquals(samples.size, report.exactMatches)
        assertEquals(1.0, report.numberPreservationRate, 0.0001)
        assertEquals(1.0, report.scriptComplianceRate, 0.0001)
        assertEquals(1.0, report.glossaryComplianceRate, 0.0001)
    }

    @Test
    fun `a degraded hypothesis loses numbers script and glossary compliance`() {
        val samples = corpus()
        val hypotheses = samples.associate { sample ->
            sample.id to when (sample.id) {
                "num-01" -> "قطار از سکوی ۳ حرکت می‌کند." // dropped 7:45
                "mixed-01" -> "فایل را باز کن." // dropped Microsoft/Word/Save
                "idiom-01" -> "شکستن پا" // wrong meaning, still Persian
                "long-02" -> "همه دویدند" // wrong target script
                else -> sample.reference
            }
        }
        val report = TranslationBenchmark.evaluate(samples, hypotheses)
        assertTrue(report.numberPreservationRate < 1.0)
        assertTrue(report.scriptComplianceRate < 1.0)
        assertTrue(report.glossaryComplianceRate < 1.0)
        assertTrue(report.meanChrF < 1.0)
    }

    @Test
    fun `glossary entries are checked with word boundaries`() {
        val sample = TranslationEvalSample(
            id = "g",
            category = TranslationEvalCategory.NAMES,
            sourceLanguageTag = "en",
            targetLanguageTag = "fa",
            source = "Ali left.",
            reference = "علی رفت.",
            requiredTerms = listOf("علی")
        )
        val exact = TranslationBenchmark.evaluate(
            listOf(sample),
            mapOf("g" to "علی رفت."),
            listOf(TranslationTerm("Ali", "علی"))
        )
        assertEquals(1.0, exact.glossaryComplianceRate, 0.0001)
        val insideWord = TranslationBenchmark.evaluate(
            listOf(sample),
            mapOf("g" to "علیه رفت."),
            listOf(TranslationTerm("Ali", "علی"))
        )
        assertEquals(0.0, insideWord.glossaryComplianceRate, 0.0001)
    }

    @Test
    fun `character and token metrics are symmetric for identical text`() {
        assertEquals(1.0, TranslationBenchmark.chrF("سلام دنیا", "سلام دنیا"), 0.0001)
        assertEquals(1.0, TranslationBenchmark.tokenF1("سلام دنیا", "سلام دنیا"), 0.0001)
        assertEquals(0.0, TranslationBenchmark.chrF("سلام", "hello"), 0.0001)
    }

    @Test
    fun `the report is printable for a ledger`() {
        val samples = corpus()
        val report = TranslationBenchmark.evaluate(samples, samples.associate { it.id to it.reference })
        val text = TranslationBenchmark.format(report)
        assertTrue(text.contains("samples="))
        assertTrue(text.contains("meanChrF=1.000"))
    }
}
