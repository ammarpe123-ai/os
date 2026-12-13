package com.path.player

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class PlaybackRecoveryEvent(
    val errorCode: Int,
    val positionMs: Long,
    val timestampMs: Long
)

/** Keeps a small, local diagnostic ring buffer; no media URI or personal path is stored. */
class PlaybackRecoveryHistory(private val preferences: SharedPreferences) {
    fun all(): List<PlaybackRecoveryEvent> = runCatching {
        val array = JSONArray(preferences.getString(KEY, "[]"))
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val errorCode = item.optInt("error_code", Int.MIN_VALUE)
                val positionMs = item.optLong("position_ms", -1L)
                val timestampMs = item.optLong("timestamp_ms", -1L)
                if (errorCode != Int.MIN_VALUE && positionMs >= 0L && timestampMs >= 0L) {
                    add(PlaybackRecoveryEvent(errorCode, positionMs, timestampMs))
                }
            }
        }
    }.getOrDefault(emptyList())

    fun append(event: PlaybackRecoveryEvent) {
        val updated = (all() + event).takeLast(MAX_EVENTS)
        val array = JSONArray()
        updated.forEach { entry ->
            array.put(
                JSONObject()
                    .put("error_code", entry.errorCode)
                    .put("position_ms", entry.positionMs)
                    .put("timestamp_ms", entry.timestampMs)
            )
        }
        preferences.edit().putString(KEY, array.toString()).apply()
    }

    private companion object {
        const val KEY = "recovery_events"
        const val MAX_EVENTS = 20
    }
}
