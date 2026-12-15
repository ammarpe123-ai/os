package com.path.player.studio

import com.path.player.library.normalizeLibrarySearchText
import kotlin.math.ln
import kotlin.math.sqrt

data class LearningFlashcard(
    val startMs: Long,
    val prompt: String,
    val answer: String
)

data class LearningQuizQuestion(
    val startMs: Long,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int
) {
    init {
        require(options.size >= 2) { "A quiz question needs at least two options." }
        require(correctIndex in options.indices) { "Correct option index is outside the list." }
    }
}

data class LearningDeck(
    val keyTerms: List<String>,
    val flashcards: List<LearningFlashcard>,
    val quiz: List<LearningQuizQuestion>,
    val summary: String
) {
    val isEmpty: Boolean get() = flashcards.isEmpty() && quiz.isEmpty()
}

/**
 * Derives study material from an existing transcript. Everything here is deterministic and
 * extractive: it selects real cues and real terms. It is not generative and does not invent
 * facts that are absent from the transcript.
 */
object LearningMode {
    const val MAX_FLASHCARDS = 12
    const val MAX_QUIZ = 6
    const val MAX_KEY_TERMS = 16

    fun build(transcript: VideoTranscript, maxItems: Int = MAX_FLASHCARDS): LearningDeck {
        require(maxItems in 1..100) { "Flashcard limit is outside the supported range." }
        val cues = transcript.cues
        if (cues.isEmpty()) {
            return LearningDeck(emptyList(), emptyList(), emptyList(), "متنی برای ساخت کارت مرور وجود ندارد.")
        }

        val tokenized = cues.map { tokenize(it.text) }
        val idf = inverseDocumentFrequency(tokenized)
        val keyTerms = keyTerms(tokenized, idf)

        val ranked = cues.indices
            .filter { tokenized[it].size >= MIN_CUE_TOKENS }
            .sortedWith(
                compareByDescending<Int> { importance(tokenized[it], idf) }
                    .thenBy { cues[it].startMs }
            )

        val flashcards = mutableListOf<LearningFlashcard>()
        val usedTerms = mutableSetOf<String>()
        for (index in ranked) {
            if (flashcards.size >= maxItems) break
            val cue = cues[index]
            val term = tokenized[index]
                .filter { it in keyTerms && it !in usedTerms }
                .maxByOrNull { idf[it] ?: 0.0 }
                ?: continue
            val prompt = cloze(cue.text, term)
            if (prompt == cue.text) continue
            usedTerms += term
            flashcards += LearningFlashcard(cue.startMs, prompt, term)
        }

        val quiz = flashcards.take(MAX_QUIZ).mapIndexed { position, card ->
            val distractors = keyTerms
                .filterNot { it == card.answer }
                .sortedBy { stableOrder(it, position) }
                .take(3)
            val options = (distractors + card.answer)
                .distinct()
                .sortedBy { stableOrder(it, position + 7) }
            LearningQuizQuestion(
                startMs = card.startMs,
                prompt = card.prompt,
                options = options,
                correctIndex = options.indexOf(card.answer)
            )
        }

        val summary = if (flashcards.isEmpty()) {
            "دیالوگ‌ها برای ساخت کارت مرور کوتاه‌اند یا واژهٔ کلیدی مشخصی ندارند."
        } else {
            "${flashcards.size} کارت مرور و ${quiz.size} پرسش از ${cues.size} دیالوگ موجود ساخته شد. " +
                "این محتوا فقط از متن زیرنویس استخراج شده است."
        }

        return LearningDeck(keyTerms, flashcards, quiz, summary)
    }

    private fun tokenize(text: String): List<String> =
        normalizeLibrarySearchText(text)
            .split(' ')
            .map { it.trim() }
            .filter { it.length >= MIN_TOKEN_LENGTH && it !in STOP_WORDS }

    private fun inverseDocumentFrequency(documents: List<List<String>>): Map<String, Double> {
        if (documents.isEmpty()) return emptyMap()
        val df = mutableMapOf<String, Int>()
        documents.forEach { tokens ->
            tokens.toSet().forEach { token -> df[token] = (df[token] ?: 0) + 1 }
        }
        val total = documents.size.toDouble()
        return df.mapValues { (_, frequency) -> ln((total + 1.0) / (frequency + 1.0)) + 1.0 }
    }

    private fun keyTerms(documents: List<List<String>>, idf: Map<String, Double>): List<String> {
        val frequency = mutableMapOf<String, Int>()
        documents.forEach { tokens ->
            tokens.forEach { token -> frequency[token] = (frequency[token] ?: 0) + 1 }
        }
        return frequency.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value * (idf[it.key] ?: 0.0) }
                    .thenBy { it.key }
            )
            .map { it.key }
            .take(MAX_KEY_TERMS)
    }

    private fun importance(tokens: List<String>, idf: Map<String, Double>): Double {
        if (tokens.isEmpty()) return 0.0
        return tokens.sumOf { idf[it] ?: 0.0 } / sqrt(tokens.size.toDouble())
    }

    private fun cloze(text: String, term: String): String {
        val pattern = Regex(Regex.escape(term), RegexOption.IGNORE_CASE)
        return pattern.replaceFirst(text, "____")
    }

    private fun stableOrder(token: String, salt: Int): Int = (token.hashCode() * 31 + salt).let {
        if (it == Int.MIN_VALUE) Int.MAX_VALUE else Math.abs(it)
    }

    private const val MIN_TOKEN_LENGTH = 3
    private const val MIN_CUE_TOKENS = 3

    private val STOP_WORDS = setOf(
        // Persian
        "و", "در", "به", "از", "که", "این", "را", "با", "است", "برای", "آن", "یک", "هم",
        "تا", "یا", "بر", "بود", "شد", "می", "نمی", "های", "ها", "او", "ما", "شما",
        "آنها", "خود", "کند", "کرد", "شده", "بودن", "دارد", "داشت", "میشود", "میکند",
        "نیست", "اما", "اگر", "چون", "پس", "چه", "هر", "همه", "دیگر", "باید", "شود",
        // English
        "the", "and", "for", "that", "this", "with", "you", "are", "was", "were",
        "have", "has", "not", "but", "they", "his", "her", "from", "what", "when",
        "will", "would", "there", "their", "them", "then", "than", "into", "your"
    )
}
