package com.path.player.services

import com.path.player.subtitles.TranslationTerm
import java.util.Locale
import kotlin.math.max

/** Category of a Persian↔English evaluation sentence. */
enum class TranslationEvalCategory {
    AMBIGUITY,
    IDIOM,
    COLLOQUIAL,
    NAMES,
    NUMBERS,
    MULTI_CUE,
    PUNCTUATION,
    MIXED_SCRIPT,
    LONG_CAPTION
}

/**
 * One engineering fixture. [reference] is a reviewed target-language sentence; it is not a claim
 * of production quality and it is not used to train anything.
 */
data class TranslationEvalSample(
    val id: String,
    val category: TranslationEvalCategory,
    val sourceLanguageTag: String,
    val targetLanguageTag: String,
    val source: String,
    val reference: String,
    /** Numbers that must survive translation; compared with Persian/Arabic digits normalised. */
    val requiredNumbers: List<String> = emptyList(),
    /** Terms that must survive (names, product names, pinned glossary terms). */
    val requiredTerms: List<String> = emptyList()
)

data class TranslationSampleScore(
    val id: String,
    val category: TranslationEvalCategory,
    val chrF: Double,
    val tokenF1: Double,
    val exactMatch: Boolean,
    val numbersPreserved: Boolean,
    val scriptCompliant: Boolean,
    val glossaryCompliant: Boolean
)

data class TranslationBenchmarkReport(
    val scores: List<TranslationSampleScore>,
    val meanChrF: Double,
    val meanTokenF1: Double,
    val exactMatches: Int,
    val numberPreservationRate: Double,
    val scriptComplianceRate: Double,
    val glossaryComplianceRate: Double,
    val byCategory: Map<TranslationEvalCategory, Double>
)

/**
 * Repeatable, provider-agnostic translation benchmark.
 *
 * It scores supplied hypotheses against a small engineering corpus. Automatic metrics are
 * supporting evidence only: they cannot prove human-level quality, and a high score does not
 * replace review by a qualified Persian/English speaker. The harness never downloads a model,
 * never calls a network and never invents a hypothesis.
 */
object TranslationBenchmark {
    private val PERSIAN_LETTER = Regex("[\u0600-\u06FF]")
    private val LATIN_LETTER = Regex("[A-Za-z]")
    private val DIGIT = Regex("[0-9\u06F0-\u06F9\u0660-\u0669]")

    fun parseTsv(text: String): List<TranslationEvalSample> =
        text.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .mapIndexed { index, line ->
                val columns = line.split('\t')
                require(columns.size == 8) {
                    "Expected 8 tab-separated columns on line ${index + 1}, got ${columns.size}."
                }
                TranslationEvalSample(
                    id = columns[0].trim(),
                    category = TranslationEvalCategory.valueOf(columns[1].trim().uppercase(Locale.ROOT)),
                    sourceLanguageTag = columns[2].trim(),
                    targetLanguageTag = columns[3].trim(),
                    source = columns[4],
                    reference = columns[5],
                    requiredNumbers = parseList(columns[6]),
                    requiredTerms = parseList(columns[7])
                )
            }
            .toList()

    private fun parseList(value: String): List<String> =
        value.split(',').map { it.trim() }.filter { it.isNotEmpty() && it != "-" }

    fun evaluate(
        samples: List<TranslationEvalSample>,
        hypotheses: Map<String, String>,
        glossary: List<TranslationTerm> = emptyList()
    ): TranslationBenchmarkReport {
        val scores = samples.map { sample ->
            val hypothesis = hypotheses[sample.id].orEmpty()
            TranslationSampleScore(
                id = sample.id,
                category = sample.category,
                chrF = chrF(sample.reference, hypothesis),
                tokenF1 = tokenF1(sample.reference, hypothesis),
                exactMatch = normalize(sample.reference) == normalize(hypothesis),
                numbersPreserved = sample.requiredNumbers.all { required ->
                    normalizeDigits(hypothesis).contains(normalizeDigits(required))
                },
                scriptCompliant = scriptCompliant(sample, hypothesis),
                glossaryCompliant = glossaryCompliant(sample, hypothesis, glossary)
            )
        }
        val byCategory = scores.groupBy { it.category }
            .mapValues { (_, values) -> values.map { it.chrF }.average() }
        return TranslationBenchmarkReport(
            scores = scores,
            meanChrF = scores.map { it.chrF }.average().takeUnless { it.isNaN() } ?: 0.0,
            meanTokenF1 = scores.map { it.tokenF1 }.average().takeUnless { it.isNaN() } ?: 0.0,
            exactMatches = scores.count { it.exactMatch },
            numberPreservationRate = scores.map { if (it.numbersPreserved) 1.0 else 0.0 }
                .average().takeUnless { it.isNaN() } ?: 0.0,
            scriptComplianceRate = scores.map { if (it.scriptCompliant) 1.0 else 0.0 }
                .average().takeUnless { it.isNaN() } ?: 0.0,
            glossaryComplianceRate = scores.map { if (it.glossaryCompliant) 1.0 else 0.0 }
                .average().takeUnless { it.isNaN() } ?: 0.0,
            byCategory = byCategory
        )
    }

    /** Character n-gram F1 (default 3-gram) on normalised text. */
    fun chrF(reference: String, hypothesis: String, n: Int = 3): Double {
        require(n >= 1)
        val ref = normalize(reference).replace(" ", "")
        val hyp = normalize(hypothesis).replace(" ", "")
        if (ref.isEmpty() || hyp.isEmpty()) return 0.0
        val refGrams = nGrams(ref, n)
        val hypGrams = nGrams(hyp, n)
        if (refGrams.isEmpty() || hypGrams.isEmpty()) return 0.0
        val overlap = refGrams.toMutableMap()
        var matches = 0
        hypGrams.forEach { (gram, count) ->
            val available = overlap[gram] ?: 0
            if (available > 0) {
                val used = minOf(available, count)
                matches += used
                overlap[gram] = available - used
            }
        }
        val precision = matches.toDouble() / hypGrams.values.sum()
        val recall = matches.toDouble() / refGrams.values.sum()
        return if (precision + recall == 0.0) 0.0 else 2 * precision * recall / (precision + recall)
    }

    fun tokenF1(reference: String, hypothesis: String): Double {
        val ref = normalize(reference).split(' ').filter { it.isNotEmpty() }
        val hyp = normalize(hypothesis).split(' ').filter { it.isNotEmpty() }
        if (ref.isEmpty() || hyp.isEmpty()) return 0.0
        val overlap = ref.groupingBy { it }.eachCount().toMutableMap()
        var matches = 0
        hyp.forEach { token ->
            val available = overlap[token] ?: 0
            if (available > 0) {
                matches++
                overlap[token] = available - 1
            }
        }
        val precision = matches.toDouble() / hyp.size
        val recall = matches.toDouble() / ref.size
        return if (precision + recall == 0.0) 0.0 else 2 * precision * recall / (precision + recall)
    }

    private fun scriptCompliant(sample: TranslationEvalSample, hypothesis: String): Boolean {
        if (hypothesis.isBlank()) return false
        val target = sample.targetLanguageTag.substringBefore('-').lowercase(Locale.ROOT)
        val hasLetters = hypothesis.any { it.isLetter() }
        if (!hasLetters) return true
        return when (target) {
            "fa" -> PERSIAN_LETTER.containsMatchIn(hypothesis)
            "en" -> LATIN_LETTER.containsMatchIn(hypothesis)
            else -> true
        }
    }

    private fun glossaryCompliant(
        sample: TranslationEvalSample,
        hypothesis: String,
        glossary: List<TranslationTerm>
    ): Boolean {
        val applicable = glossary.filter { term ->
            term.matchesPair(sample.sourceLanguageTag, sample.targetLanguageTag) &&
                containsWord(sample.source, term.source)
        }
        val terms = applicable.map { it.target } + sample.requiredTerms
        return terms.all { term -> containsWord(hypothesis, term) }
    }

    private fun containsWord(text: String, term: String): Boolean {
        if (term.isBlank()) return true
        val lowerText = text.lowercase(Locale.ROOT)
        val lowerTerm = term.lowercase(Locale.ROOT)
        var at = lowerText.indexOf(lowerTerm)
        while (at >= 0) {
            val before = lowerText.getOrNull(at - 1)
            val after = lowerText.getOrNull(at + lowerTerm.length)
            if ((before == null || !before.isLetterOrDigit()) &&
                (after == null || !after.isLetterOrDigit())
            ) {
                return true
            }
            at = lowerText.indexOf(lowerTerm, at + 1)
        }
        return false
    }

    private fun nGrams(text: String, n: Int): Map<String, Int> {
        if (text.length < n) return mapOf(text to 1)
        val grams = HashMap<String, Int>()
        for (index in 0..text.length - n) {
            val gram = text.substring(index, index + n)
            grams[gram] = (grams[gram] ?: 0) + 1
        }
        return grams
    }

    private fun normalize(text: String): String =
        text.trim().lowercase(Locale.ROOT)
            .replace('\u064A', '\u06CC')
            .replace('\u0643', '\u06A9')
            .replace('\u0629', '\u0647')
            .replace('\u200C', ' ')
            .replace(Regex("\\s+"), " ")

    private fun normalizeDigits(text: String): String =
        text.map { character ->
            when (character) {
                in '\u06F0'..'\u06F9' -> ('0' + (character - '\u06F0'))
                in '\u0660'..'\u0669' -> ('0' + (character - '\u0660'))
                else -> character
            }
        }.joinToString("")

    fun format(report: TranslationBenchmarkReport): String = buildString {
        append("samples=").append(report.scores.size)
        append(" meanChrF=").append(percent(report.meanChrF))
        append(" meanTokenF1=").append(percent(report.meanTokenF1))
        append(" exact=").append(report.exactMatches)
        append(" numbers=").append(percent(report.numberPreservationRate))
        append(" script=").append(percent(report.scriptComplianceRate))
        append(" glossary=").append(percent(report.glossaryComplianceRate))
    }

    private fun percent(value: Double): String =
        String.format(Locale.US, "%.3f", max(0.0, value))
}
