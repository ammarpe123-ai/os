package com.path.player.data.library

import android.content.Context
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

    @Synchronized
    override fun all(): List<MediaLibraryEntry> {
        val raw = preferences.getString(KEY_ENTRIES, EMPTY_ARRAY) ?: EMPTY_ARRAY
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val uri = item.optString(FIELD_URI).takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null

                MediaLibraryEntry(
                    uri = uri,
                    displayName = item.optString(FIELD_NAME, DEFAULT_DISPLAY_NAME),
                    lastPositionMs = item.optLong(FIELD_POSITION, 0L).coerceAtLeast(0L),
                    durationMs = item.optLong(FIELD_DURATION, 0L).coerceAtLeast(0L),
                    lastPlayedAt = item.optLong(FIELD_PLAYED_AT, 0L).coerceAtLeast(0L)
                )
            }.sortedByDescending(MediaLibraryEntry::lastPlayedAt)
        }.getOrDefault(emptyList())
    }

    @Synchronized
    override fun upsert(entry: MediaLibraryEntry) {
        val entries = all().filterNot { it.uri == entry.uri }.toMutableList()
        entries.add(entry.copy(lastPlayedAt = System.currentTimeMillis()))
        persist(entries.sortedByDescending(MediaLibraryEntry::lastPlayedAt).take(MAX_ENTRIES))
    }

    @Synchronized
    override fun remove(uri: String) {
        persist(all().filterNot { it.uri == uri })
    }

    @Synchronized
    override fun clear() {
        preferences.edit().remove(KEY_ENTRIES).apply()
    }

    @Synchronized
    override fun replaceAll(entries: List<MediaLibraryEntry>) {
        persist(entries.sortedByDescending(MediaLibraryEntry::lastPlayedAt).take(MAX_ENTRIES))
    }

    private fun persist(entries: List<MediaLibraryEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(JSONObject().apply {
                put(FIELD_URI, entry.uri)
                put(FIELD_NAME, entry.displayName)
                put(FIELD_POSITION, entry.lastPositionMs)
                put(FIELD_DURATION, entry.durationMs)
                put(FIELD_PLAYED_AT, entry.lastPlayedAt)
            })
        }
        preferences.edit().putString(KEY_ENTRIES, array.toString()).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "os_media_library"
        const val KEY_ENTRIES = "entries"
        const val EMPTY_ARRAY = "[]"
        const val MAX_ENTRIES = 200
        const val DEFAULT_DISPLAY_NAME = "Video"
        const val FIELD_URI = "uri"
        const val FIELD_NAME = "name"
        const val FIELD_POSITION = "position"
        const val FIELD_DURATION = "duration"
        const val FIELD_PLAYED_AT = "playedAt"
    }
}
