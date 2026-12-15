package com.path.player.studio.asr

import java.io.File
import java.util.Locale

data class WordErrorReport(
    val referenceWords: Int,
    val substitutions: Int,
    val deletions: Int,
    val insertions: Int
) {
    val errors: Int get() = substitutions + deletions + insertions
    val wer: Double get() = if (referenceWords == 0) 0.0 else errors.toDouble() / referenceWords
}

data class CharacterErrorReport(
    val referenceCharacters: Int,
    val substitutions: Int,
    val deletions: Int,
    val insertions: Int
) {
    val distance: Int get() = substitutions + deletions + insertions
    val cer: Double get() = if (referenceCharacters == 0) 0.0 else distance.toDouble() / referenceCharacters
}

data class PersianEvaluationReport(
    val utterances: Int,
    val word: WordErrorReport,
    val character: CharacterErrorReport
) {
    val wer: Double get() = word.wer
    val cer: Double get() = character.cer
}

data class PersianEvaluationSample(
    val id: String?,
    val reference: String,
    val hypothesis: String
)

/**
 * Reference-based Persian WER/CER measurement.
 *
 * Both sides go through the same deterministic normalization before scoring, so
 * Arabic/Persian letter variants and spacing do not create false errors. The
 * evaluator only compares a reference a user supplied with a hypothesis; it
 * never generates a reference and never claims accuracy without a corpus.
 */
object PersianWerEvaluator {
    private val TOKEN_BOUNDARY = Regex("\\s+")
    private const val MAX_ALIGNMENT_ITEMS = 2_000

    fun tokenize(text: String): List<String> {
        val normalized = PersianTextNormalizer.normalize(text).normalized
        return normalized.split(TOKEN_BOUNDARY)
            .map { token -> token.trim { character -> !character.isLetterOrDigit() && character != '\u200C' } }
            .filter { token -> token.isNotBlank() && token.any { it.isLetterOrDigit() } }
    }

    fun characters(text: String): List<Char> {
        val normalized = PersianTextNormalizer.normalize(text).normalized
        return normalized.filter { it.isLetterOrDigit() || it == '\u200C' }.toList()
    }

    fun score(reference: String, hypothesis: String): Pair<WordErrorReport, CharacterErrorReport> {
        val referenceWords = tokenize(reference)
        val hypothesisWords = tokenize(hypothesis)
        val wordEdits = align(referenceWords, hypothesisWords)
        val wordReport = WordErrorReport(
            referenceWords = referenceWords.size,
            substitutions = wordEdits.substitutions,
            deletions = wordEdits.deletions,
            insertions = wordEdits.insertions
        )
        val referenceChars = characters(reference)
        val hypothesisChars = characters(hypothesis)
        val charEdits = align(referenceChars, hypothesisChars)
        val characterReport = CharacterErrorReport(
            referenceCharacters = referenceChars.size,
            substitutions = charEdits.substitutions,
            deletions = charEdits.deletions,
            insertions = charEdits.insertions
        )
        return wordReport to characterReport
    }

    fun evaluateCorpus(samples: List<PersianEvaluationSample>): PersianEvaluationReport {
        var referenceWords = 0
        var wordSubstitutions = 0
        var wordDeletions = 0
        var wordInsertions = 0
        var referenceChars = 0
        var charSubstitutions = 0
        var charDeletions = 0
        var charInsertions = 0
        samples.forEach { sample ->
            val (word, character) = score(sample.reference, sample.hypothesis)
            referenceWords += word.referenceWords
            wordSubstitutions += word.substitutions
            wordDeletions += word.deletions
            wordInsertions += word.insertions
            referenceChars += character.referenceCharacters
            charSubstitutions += character.substitutions
            charDeletions += character.deletions
            charInsertions += character.insertions
        }
        return PersianEvaluationReport(
            utterances = samples.size,
            word = WordErrorReport(referenceWords, wordSubstitutions, wordDeletions, wordInsertions),
            character = CharacterErrorReport(
                referenceChars, charSubstitutions, charDeletions, charInsertions
            )
        )
    }

    fun format(report: PersianEvaluationReport): String = String.format(
        Locale.US,
        "utterances=%d | WER=%.4f (%d/%d: S=%d D=%d I=%d) | CER=%.4f (%d/%d: S=%d D=%d I=%d)",
        report.utterances,
        report.wer,
        report.word.errors,
        report.word.referenceWords,
        report.word.substitutions,
        report.word.deletions,
        report.word.insertions,
        report.cer,
        report.character.distance,
        report.character.referenceCharacters,
        report.character.substitutions,
        report.character.deletions,
        report.character.insertions
    )

    private data class EditCounts(val substitutions: Int, val deletions: Int, val insertions: Int)

    private fun align(reference: List<Any>, hypothesis: List<Any>): EditCounts {
        val n = reference.size
        val m = hypothesis.size
        require(n <= MAX_ALIGNMENT_ITEMS && m <= MAX_ALIGNMENT_ITEMS) {
            "Utterance is too long for exact alignment; split the corpus into shorter lines " +
                "(max $MAX_ALIGNMENT_ITEMS tokens or characters)."
        }
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (index in 0..n) dp[index][0] = index
        for (index in 0..m) dp[0][index] = index
        for (i in 1..n) {
            for (j in 1..m) {
                val cost = if (reference[i - 1] == hypothesis[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        var i = n
        var j = m
        var substitutions = 0
        var deletions = 0
        var insertions = 0
        while (i > 0 || j > 0) {
            when {
                i > 0 && j > 0 && reference[i - 1] == hypothesis[j - 1] && dp[i][j] == dp[i - 1][j - 1] -> {
                    i--
                    j--
                }
                i > 0 && j > 0 && dp[i][j] == dp[i - 1][j - 1] + 1 -> {
                    substitutions++
                    i--
                    j--
                }
                i > 0 && dp[i][j] == dp[i - 1][j] + 1 -> {
                    deletions++
                    i--
                }
                else -> {
                    insertions++
                    j--
                }
            }
        }
        return EditCounts(substitutions, deletions, insertions)
    }
}

/**
 * Loads a local evaluation corpus. Each non-empty, non-comment line is either
 * `reference<TAB>hypothesis` or `id<TAB>reference<TAB>hypothesis`. The corpus
 * is user-provided; no audio or text leaves the device.
 */
object PersianWerCorpus {
    fun parseTsv(text: String): List<PersianEvaluationSample> = buildList {
        text.lineSequence().forEachIndexed { index, rawLine ->
            val line = rawLine.trimEnd('\r')
            if (line.isBlank() || line.trimStart().startsWith("#")) return@forEachIndexed
            val columns = line.split('\t')
            when (columns.size) {
                2 -> {
                    val reference = columns[0].trim()
                    val hypothesis = columns[1].trim()
                    if (reference.isNotEmpty()) {
                        add(PersianEvaluationSample(id = "line-${index + 1}", reference = reference, hypothesis = hypothesis))
                    }
                }
                3 -> {
                    val id = columns[0].trim().ifBlank { "line-${index + 1}" }
                    val reference = columns[1].trim()
                    val hypothesis = columns[2].trim()
                    if (reference.isNotEmpty()) {
                        add(PersianEvaluationSample(id = id, reference = reference, hypothesis = hypothesis))
                    }
                }
                else -> throw IllegalArgumentException(
                    "خط ${index + 1} باید دو یا سه ستون جداشده با Tab داشته باشد."
                )
            }
        }
    }

    fun parseTsv(file: File): List<PersianEvaluationSample> = parseTsv(file.readText(Charsets.UTF_8))
}
