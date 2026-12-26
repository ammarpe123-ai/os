package com.path.player.data.library

import android.annotation.SuppressLint
import android.content.Context
import com.path.player.core.model.MediaIdentity
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.domain.library.MediaLibraryRepository
import org.json.JSONArray
import org.json.JSONObject

/**
 * SharedPreferences-backed implementation of the media library repository.
 *
 * The serialized schema intentionally matches the legacy store so existing
 * installations retain their playback history during this architectural move.
 */
class SharedPreferencesMediaLibraryRepository(context: Context) : MediaLibraryRepository {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    /**
     * True when the last [all] call found unparseable history. The raw value is preserved under
     * [KEY_QUARANTINE] before any later write, so a corrupt preference is never silently lost.
     */
    @Volatile
    var corruptionDetected: Boolean = false
        private set

    override fun all(): List<MediaLibraryEntry> = synchronized(LOCK) {
        val raw = preferences.getString(KEY_ENTRIES, EMPTY_ARRAY) ?: EMPTY_ARRAY
        var malformed = false
        var vaultRowsRemoved = false
        val parsed = runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index)
                if (item == null) {
                    malformed = true
                    return@mapNotNull null
                }
                val uri = item.optString(FIELD_URI).takeIf { it.isNotBlank() }
                if (uri == null || MediaIdentity.isVault(uri)) {
                    if (uri == null) malformed = true else vaultRowsRemoved = true
                    return@mapNotNull null
                }
                MediaLibraryEntry(
                    uri = uri,
                    displayName = item.optString(FIELD_NAME, DEFAULT_DISPLAY_NAME),
                    lastPositionMs = item.optLong(FIELD_POSITION, 0L).coerceAtLeast(0L),
                    durationMs = item.optLong(FIELD_DURATION, 0L).coerceAtLeast(0L),
                    lastPlayedAt = item.optLong(FIELD_PLAYED_AT, 0L).coerceAtLeast(0L)
                )
            }.sortedByDescending(MediaLibraryEntry::lastPlayedAt)
                // History is a per-media list: one row per URI. A legacy or restored payload that
                // repeats a URI would otherwise double-count in the UI and break every LazyColumn
                // keyed by URI.
                .distinctBy(MediaLibraryEntry::uri)
        }.getOrNull()
        when {
            parsed == null -> {
                corruptionDetected = true
                quarantine(raw)
                emptyList()
            }
            else -> {
                // A single malformed row must not let the next upsert erase the original payload.
                corruptionDetected = malformed
                if (malformed) quarantine(raw)
                // Remove legacy vault rows immediately; they must not remain readable in plain text.
                if (vaultRowsRemoved) persist(parsed)
                parsed
            }
        }
    }

    /** Raw payload kept aside after a parse failure; null when history parsed cleanly. */
    fun quarantinedHistory(): String? = preferences.getString(KEY_QUARANTINE, null)

    fun clearQuarantine() {
        preferences.edit().remove(KEY_QUARANTINE).remove(KEY_QUARANTINE_AT).apply()
    }

    /** Preserves the first corrupt payload so a later write cannot erase recoverable history. */
    private fun quarantine(raw: String) {
        if (preferences.contains(KEY_QUARANTINE)) return
        preferences.edit()
            .putString(KEY_QUARANTINE, quarantineSafePayload(raw))
            .putLong(KEY_QUARANTINE_AT, System.currentTimeMillis())
            .apply()
    }

    /** A corrupt history payload must not preserve vault URIs or titles in plain text. */
    private fun quarantineSafePayload(raw: String): String = runCatching {
        val array = JSONArray(raw)
        val filtered = JSONArray()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            if (!MediaIdentity.isVault(item.optString(FIELD_URI))) filtered.put(item)
        }
        filtered.toString()
    }.getOrElse {
        raw.replace(VAULT_URI_PATTERN, "[redacted]")
    }

    override fun upsert(entry: MediaLibraryEntry) = synchronized(LOCK) {
        if (MediaIdentity.isVault(entry.uri)) return@synchronized
        val entries = all().filterNot { it.uri == entry.uri }.toMutableList()
        entries.add(entry.copy(lastPlayedAt = System.currentTimeMillis()))
        persist(entries.sortedByDescending(MediaLibraryEntry::lastPlayedAt).take(MAX_ENTRIES))
    }

    override fun remove(uri: String) = synchronized(LOCK) {
        persist(all().filterNot { it.uri == uri })
    }

    override fun clear() = synchronized(LOCK) {
        // The quarantine belongs to this history store. Leaving it behind would resurrect
        // "recoverable" history after the user explicitly asked to delete everything.
        preferences.edit()
            .remove(KEY_ENTRIES)
            .remove(KEY_QUARANTINE)
            .remove(KEY_QUARANTINE_AT)
            .apply()
    }

    override fun replaceAll(entries: List<MediaLibraryEntry>) = synchronized(LOCK) {
        // A restore is reported as successful only after the whole list is durable; the
        // caller can then roll back if this throws.
        val normalized = entries.filterNot { MediaIdentity.isVault(it.uri) }
            .sortedByDescending(MediaLibraryEntry::lastPlayedAt)
            // A restore must not introduce a second row for a media URI; keep the newest one so
            // the persisted list stays a map keyed by URI, exactly like [upsert] keeps it.
            .distinctBy(MediaLibraryEntry::uri)
        require(normalized.size <= MAX_ENTRIES) {
            "تاریخچهٔ بازیابی‌شده از حد مجاز بیشتر است و ذخیره نشد."
        }
        persist(normalized, durable = true)
    }

    @SuppressLint("ApplySharedPref")
    private fun persist(entries: List<MediaLibraryEntry>, durable: Boolean = false) {
        val array = JSONArray()
        entries.filterNot { MediaIdentity.isVault(it.uri) }.forEach { entry ->
            array.put(JSONObject().apply {
                put(FIELD_URI, entry.uri)
                put(FIELD_NAME, entry.displayName)
                put(FIELD_POSITION, entry.lastPositionMs)
                put(FIELD_DURATION, entry.durationMs)
                put(FIELD_PLAYED_AT, entry.lastPlayedAt)
            })
        }
        val editor = preferences.edit().putString(KEY_ENTRIES, array.toString())
        if (durable) {
            check(editor.commit()) { "تاریخچهٔ پخش روی حافظه ذخیره نشد." }
        } else {
            editor.apply()
        }
    }

    private companion object {
        /**
         * Serializes every read-modify-write across all instances in the process. The class is
         * instantiated by the composition root, the backup screen and the restore journal, and an
         * instance-level monitor let a concurrent upsert overwrite a restored list with a stale copy.
         */
        val LOCK = Any()

        /**
         * Redaction fallback for a payload that cannot be parsed as JSON. It matches the same
         * grammar [MediaIdentity.isVault] accepts — including the opaque `osvault:<id>` form and
         * the `osvault:///<id>` form — so no vault reference survives in the quarantined copy.
         */
        val VAULT_URI_PATTERN = Regex("(?i)osvault:[^\\s\"',}\\]]*")

        const val PREFERENCES_NAME = "os_media_library"
        const val KEY_ENTRIES = "entries"
        const val KEY_QUARANTINE = "entries_quarantine"
        const val KEY_QUARANTINE_AT = "entries_quarantine_at"
        const val EMPTY_ARRAY = "[]"
        // Keep the history cap aligned with the backup schema so a restore is not silently truncated.
        const val MAX_ENTRIES = 1_000
        const val DEFAULT_DISPLAY_NAME = "Video"
        const val FIELD_URI = "uri"
        const val FIELD_NAME = "name"
        const val FIELD_POSITION = "position"
        const val FIELD_DURATION = "duration"
        const val FIELD_PLAYED_AT = "playedAt"
    }
}
