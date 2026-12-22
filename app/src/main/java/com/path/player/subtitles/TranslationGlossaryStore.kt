package com.path.player.subtitles

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-only terminology memory. Entries never leave the device and are not part of the vault;
 * they contain user-chosen names and phrases, not media content.
 */
class TranslationGlossaryStore private constructor(
    private val raw: () -> String?,
    private val write: (String) -> Unit
) {
    fun load(): TranslationGlossary = parse(raw()).let(TranslationGlossary::of)

    fun save(glossary: TranslationGlossary) {
        write(serialize(glossary.entries))
    }

    fun add(entry: TranslationTerm): TranslationGlossary {
        val next = TranslationGlossary.of(load().entries + entry)
        save(next)
        return next
    }

    fun remove(
        source: String,
        sourceLanguageTag: String? = null,
        targetLanguageTag: String? = null
    ): TranslationGlossary {
        val sourceTag = TranslationTerm.normalizeTag(sourceLanguageTag)
        val targetTag = TranslationTerm.normalizeTag(targetLanguageTag)
        val next = TranslationGlossary.of(
            load().entries.filterNot { entry ->
                entry.source.equals(source.trim(), ignoreCase = true) &&
                    entry.sourceLanguageTag == sourceTag &&
                    entry.targetLanguageTag == targetTag
            }
        )
        save(next)
        return next
    }

    companion object {
        const val PREFERENCES_NAME = "os_translation_glossary"
        private const val KEY_ENTRIES = "entries"
        private const val MAX_SERIALIZED_BYTES = 64 * 1024

        fun create(context: Context): TranslationGlossaryStore {
            val preferences = context.applicationContext
                .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            return TranslationGlossaryStore(
                raw = { preferences.getString(KEY_ENTRIES, null) },
                write = { value -> preferences.edit().putString(KEY_ENTRIES, value).apply() }
            )
        }

        fun inMemory(initial: String? = null): TranslationGlossaryStore {
            var value = initial
            return TranslationGlossaryStore(raw = { value }, write = { value = it })
        }

        internal fun serialize(entries: List<TranslationTerm>): String {
            val array = JSONArray()
            entries.take(TranslationTerm.MAX_ENTRIES).forEach { entry ->
                val row = JSONObject()
                    .put("source", entry.source)
                    .put("target", entry.target)
                    .put("required", entry.required)
                entry.sourceLanguageTag?.let { row.put("sourceLanguage", it) }
                entry.targetLanguageTag?.let { row.put("targetLanguage", it) }
                array.put(row)
            }
            return array.toString()
        }

        internal fun parse(value: String?): List<TranslationTerm> {
            val text = value?.trim().orEmpty()
            if (text.isEmpty() || text.length > MAX_SERIALIZED_BYTES) return emptyList()
            val array = runCatching { JSONArray(text) }.getOrNull() ?: return emptyList()
            return buildList {
                for (index in 0 until array.length()) {
                    val row = array.optJSONObject(index) ?: continue
                    add(
                        TranslationTerm(
                            source = row.optString("source"),
                            target = row.optString("target"),
                            required = row.optBoolean("required", true),
                            sourceLanguageTag = row.optStringOrNull("sourceLanguage"),
                            targetLanguageTag = row.optStringOrNull("targetLanguage")
                        )
                    )
                }
            }
        }

        private fun JSONObject.optStringOrNull(key: String): String? =
            if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
    }
}
