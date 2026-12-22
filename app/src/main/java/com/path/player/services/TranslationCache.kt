package com.path.player.services

/**
 * Identity of one cached translation.
 *
 * Every field that can change the output is part of the key: the language pair, the provider and
 * its model version, the glossary revision, the exact source text and an optional context
 * fingerprint for a joined sentence. Changing a glossary entry therefore never serves an old
 * translation that ignored the new term.
 */
data class TranslationCacheKey(
    val sourceLanguageTag: String,
    val targetLanguageTag: String,
    val providerId: String,
    val modelVersion: String,
    val glossaryVersion: String,
    val text: String,
    val contextFingerprint: String = ""
) {
    init {
        require(sourceLanguageTag.isNotBlank() && targetLanguageTag.isNotBlank())
        require(providerId.isNotBlank())
        require(text.isNotBlank()) { "Only non-blank source text is cached." }
    }
}

/**
 * Bounded, in-memory translation cache.
 *
 * It is deliberately process-local: subtitle text is user content, so nothing is written to
 * disk or synced. The character cap prevents a long movie from growing memory without bound.
 * Access is synchronized because callers translate from IO dispatchers.
 */
class TranslationCache(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val maxCharacters: Int = DEFAULT_MAX_CHARACTERS
) {
    init {
        require(maxEntries > 0) { "maxEntries must be positive." }
        require(maxCharacters > 0) { "maxCharacters must be positive." }
    }

    private val entries = object : LinkedHashMap<TranslationCacheKey, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TranslationCacheKey, String>): Boolean {
            if (size <= maxEntries) return false
            characters -= eldest.key.text.length + eldest.value.length
            return true
        }
    }
    private var characters = 0

    @Synchronized
    fun get(key: TranslationCacheKey): String? = entries[key]

    @Synchronized
    fun put(key: TranslationCacheKey, value: String) {
        if (value.isBlank()) return
        val weight = key.text.length + value.length
        if (weight > maxCharacters) return
        val previous = entries.put(key, value)
        if (previous != null) characters -= key.text.length + previous.length
        characters += weight
        while (characters > maxCharacters && entries.isNotEmpty()) {
            val eldest = entries.entries.iterator().next()
            characters -= eldest.key.text.length + eldest.value.length
            entries.remove(eldest.key)
        }
    }

    @Synchronized
    fun clear() {
        entries.clear()
        characters = 0
    }

    @get:Synchronized
    val size: Int get() = entries.size

    @get:Synchronized
    val characterCount: Int get() = characters

    companion object {
        const val DEFAULT_MAX_ENTRIES = 2_000
        const val DEFAULT_MAX_CHARACTERS = 500_000

        /** Short, stable revision string for a glossary. Empty glossary is "0". */
        fun glossaryVersion(entries: List<com.path.player.subtitles.TranslationTerm>): String {
            if (entries.isEmpty()) return "0"
            return entries.joinToString(";") { entry ->
                "${entry.sourceLanguageTag.orEmpty()}>${entry.targetLanguageTag.orEmpty()}:" +
                    "${entry.source}=${entry.target}:${if (entry.required) 1 else 0}"
            }.hashCode().toUInt().toString(16)
        }
    }
}
