package com.path.player.subtitles

import com.path.player.library.normalizeLibrarySearchText
import kotlin.math.ln

/** One place a glossary term was spoken. [context] is the real cue text, never invented. */
data class GlossaryOccurrence(
    val cueIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val context: String
)

/**
 * A term extracted from the transcript with its real occurrences. No dictionary definition is
 * attached because none ships with the app; the context sentence is the explanation.
 */
data class GlossaryEntry(
    val term: String,
    val normalizedTerm: String,
    val frequency: Int,
    val cueCount: Int,
    val score: Double,
    val occurrences: List<GlossaryOccurrence>
)

/**
 * Extractive glossary builder. It ranks repeated informative unigrams and two-word phrases
 * from the existing cues and keeps their context. It never writes definitions or translates.
 */
object SubtitleGlossary {
    const val MAX_TERMS = 40
    const val MAX_OCCURRENCES_PER_TERM = 5
    const val MAX_CONTEXT_CHARACTERS = 160
    private const val MIN_TERM_LENGTH = 3
    private const val MAX_TERM_LENGTH = 40
    private const val MIN_BIGRAM_FREQUENCY = 2
    private val TOKEN_REGEX = Regex("[\\p{L}\\p{N}\\u200C]+")

    fun build(cues: List<SubtitleCue>, maxTerms: Int = MAX_TERMS): List<GlossaryEntry> {
        require(maxTerms in 1..200) { "Glossary term limit is outside the supported range." }
        if (cues.isEmpty()) return emptyList()

        val ordered = cues.sortedBy { it.startMs }
        val cueTokens = ordered.map { tokenize(it.text) }
        val documentFrequency = HashMap<String, Int>()
        val termFrequency = HashMap<String, Int>()
        val displayForms = HashMap<String, MutableMap<String, Int>>()
        val bigramFrequency = HashMap<String, Int>()
        val bigramDisplay = HashMap<String, String>()

        cueTokens.forEach { tokens ->
            tokens.toSet().forEach { token -> documentFrequency[token] = (documentFrequency[token] ?: 0) + 1 }
            tokens.forEach { token ->
                termFrequency[token] = (termFrequency[token] ?: 0) + 1
                displayForms.getOrPut(token) { HashMap() }
                    .merge(originalForm(token), 1, Int::plus)
            }
            tokens.zipWithNext().forEach { (left, right) ->
                val key = "$left $right"
                bigramFrequency[key] = (bigramFrequency[key] ?: 0) + 1
                bigramDisplay.putIfAbsent(key, "${originalForm(left)} ${originalForm(right)}")
            }
        }

        val totalCues = ordered.size.toDouble()
        val candidates = ArrayList<GlossaryEntry>()

        termFrequency.forEach { (term, frequency) ->
            val idf = ln((totalCues + 1.0) / ((documentFrequency[term] ?: 0) + 1.0)) + 1.0
            val display = displayForms[term]?.maxByOrNull { it.value }?.key ?: term
            candidates += GlossaryEntry(
                term = display,
                normalizedTerm = term,
                frequency = frequency,
                cueCount = documentFrequency[term] ?: 0,
                score = frequency * idf,
                occurrences = occurrencesFor(term, ordered, cueTokens)
            )
        }

        bigramFrequency.forEach { (key, frequency) ->
            if (frequency < MIN_BIGRAM_FREQUENCY) return@forEach
            val parts = key.split(' ')
            val idf = parts.sumOf { part ->
                ln((totalCues + 1.0) / ((documentFrequency[part] ?: 0) + 1.0)) + 1.0
            }
            val occurrences = occurrencesFor(key, ordered, cueTokens)
            candidates += GlossaryEntry(
                term = bigramDisplay[key] ?: key,
                normalizedTerm = key,
                frequency = frequency,
                // Count every cue that contains the phrase; occurrences are capped for display.
                cueCount = cueFrequency(key, cueTokens),
                score = frequency * idf * 1.1,
                occurrences = occurrences
            )
        }

        return candidates
            .filter { it.frequency > 1 || it.normalizedTerm.contains(' ') }
            .sortedWith(
                compareByDescending<GlossaryEntry> { it.score }
                    .thenByDescending { it.frequency }
                    .thenBy { it.normalizedTerm }
            )
            .distinctBy { it.normalizedTerm }
            .take(maxTerms)
    }

    /** Normalized informative tokens; shared with tests so the term contract is explicit. */
    fun tokenize(text: String): List<String> =
        TOKEN_REGEX.findAll(text)
            .map { normalizeLibrarySearchText(it.value) }
            .filter { token ->
                token.length in MIN_TERM_LENGTH..MAX_TERM_LENGTH &&
                    token !in STOP_WORDS &&
                    token.any { it.isLetter() }
            }
            .toList()

    private fun occurrencesFor(
        term: String,
        cues: List<SubtitleCue>,
        cueTokens: List<List<String>>
    ): List<GlossaryOccurrence> {
        val parts = term.split(' ')
        val result = ArrayList<GlossaryOccurrence>()
        for (index in cues.indices) {
            val tokens = cueTokens[index]
            val matches = if (parts.size == 1) {
                parts[0] in tokens
            } else {
                tokens.windowed(parts.size).any { window -> window == parts }
            }
            if (!matches) continue
            val cue = cues[index]
            result += GlossaryOccurrence(
                cueIndex = index,
                startMs = cue.startMs,
                endMs = cue.endMs,
                context = cue.text.replace(Regex("\\s+"), " ").trim().take(MAX_CONTEXT_CHARACTERS)
            )
            if (result.size >= MAX_OCCURRENCES_PER_TERM) break
        }
        return result
    }

    private fun cueFrequency(term: String, cueTokens: List<List<String>>): Int {
        val parts = term.split(' ')
        return cueTokens.count { tokens ->
            if (parts.size == 1) {
                parts[0] in tokens
            } else {
                tokens.windowed(parts.size).any { window -> window == parts }
            }
        }
    }

    private fun originalForm(token: String): String =
        TOKEN_REGEX.find(token)?.value ?: token

    private val STOP_WORDS = setOf(
        // Persian function words and common verbs
        "و", "در", "به", "از", "که", "این", "را", "با", "است", "برای", "آن", "یک", "هم",
        "تا", "یا", "بر", "بود", "شد", "می", "نمی", "های", "ها", "او", "ما", "شما",
        "آنها", "خود", "کند", "کرد", "شده", "بودن", "دارد", "داشت", "میشود", "میکند",
        "نیست", "اما", "اگر", "چون", "پس", "چه", "هر", "همه", "دیگر", "باید", "شود",
        "کردم", "کردی", "کنم", "کنی", "کنیم", "کنید", "شدم", "شدی", "شویم", "شوید",
        "بودم", "بودی", "بودیم", "بودید", "دارم", "داری", "داریم", "دارید", "دهد",
        "داد", "دادم", "دادیم", "گفت", "گفتم", "گفتی", "بگو", "اینکه", "چیزی", "کسی",
        "جایی", "وقتی", "حالا", "اینجا", "آنجا", "مثل", "طور", "خیلی", "بسیار", "فقط",
        "هنوز", "دوباره", "شاید", "حتما", "واقعا", "البته", "بله", "نه", "آره", "خب",
        // English function words
        "the", "and", "for", "that", "this", "with", "you", "are", "was", "were",
        "have", "has", "not", "but", "they", "his", "her", "from", "what", "when",
        "will", "would", "there", "their", "them", "then", "than", "into", "your",
        "she", "him", "our", "out", "all", "can", "just", "like", "about", "know",
        "think", "going", "get", "got", "one", "now", "how", "why", "who", "its"
    )
}
