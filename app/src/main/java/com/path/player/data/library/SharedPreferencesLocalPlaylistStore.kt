package com.path.player.data.library

import android.content.Context
import com.path.player.core.model.MediaIdentity
import com.path.player.feature.library.LocalPlaylist
import com.path.player.feature.library.LocalPlaylistPolicy
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Small, offline-first playlist store. Media bytes are never copied or moved. */
class SharedPreferencesLocalPlaylistStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun all(): List<LocalPlaylist> = synchronized(LOCK) {
        val schemaVersion = preferences.getInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
        require(schemaVersion in 0..SCHEMA_VERSION) { "نسخهٔ فهرست پخش با این نسخهٔ برنامه سازگار نیست." }
        val raw = preferences.getString(KEY_PLAYLISTS, EMPTY_ARRAY) ?: EMPTY_ARRAY
        require(raw.length <= MAX_SERIALIZED_CHARACTERS) { "حجم اطلاعات فهرست پخش از حد مجاز بیشتر است." }
        runCatching {
            val array = JSONArray(raw)
            require(array.length() <= LocalPlaylistPolicy.MAX_PLAYLISTS)
            var containedVault = false
            val parsed = (0 until array.length()).map { index ->
                val item = array.optJSONObject(index)
                    ?: throw IllegalStateException("ساختار یکی از فهرست‌های پخش معتبر نیست.")
                val urisJson = item.optJSONArray(FIELD_URIS)
                    ?: throw IllegalStateException("فهرست ویدیوهای ذخیره‌شده معتبر نیست.")
                require(urisJson.length() <= LocalPlaylistPolicy.MAX_ITEMS_PER_PLAYLIST)
                val uris = (0 until urisJson.length()).map { uriIndex ->
                    urisJson.optString(uriIndex).also { uri ->
                        require(uri.isNotBlank() && uri.length <= LocalPlaylistPolicy.MAX_URI_LENGTH)
                    }
                }.filterNot(MediaIdentity::isVault)
                if (uris.size != urisJson.length()) containedVault = true
                val createdAt = item.optLong(FIELD_CREATED).coerceAtLeast(0L)
                LocalPlaylist(
                    id = item.optString(FIELD_ID),
                    name = LocalPlaylistPolicy.normalizeName(item.optString(FIELD_NAME)),
                    videoUris = uris,
                    createdAtMs = createdAt,
                    updatedAtMs = item.optLong(FIELD_UPDATED).coerceAtLeast(createdAt)
                )
            }
            require(parsed.map(LocalPlaylist::id).distinct().size == parsed.size)
            require(parsed.map { it.name.lowercase(java.util.Locale.ROOT) }.distinct().size == parsed.size)
            if (containedVault) persist(parsed)
            parsed.sortedBy(LocalPlaylist::createdAtMs)
        }.getOrElse { error ->
            throw IllegalStateException("اطلاعات فهرست‌های پخش قابل خواندن نیست؛ برای جلوگیری از حذف داده، تغییری ذخیره نشد.", error)
        }
    }

    fun create(name: String): LocalPlaylist = synchronized(LOCK) {
        val current = all()
        val playlist = LocalPlaylistPolicy.create(current, UUID.randomUUID().toString(), name, now())
        persist(current + playlist)
        playlist
    }

    fun rename(id: String, name: String): LocalPlaylist = synchronized(LOCK) {
        val current = all()
        val updated = LocalPlaylistPolicy.rename(current, id, name, now())
        persist(updated)
        updated.first { it.id == id }
    }

    fun replaceAll(playlists: List<LocalPlaylist>) = synchronized(LOCK) {
        require(playlists.size <= LocalPlaylistPolicy.MAX_PLAYLISTS)
        require(playlists.map { it.id }.distinct().size == playlists.size)
        require(playlists.map { it.name.lowercase(java.util.Locale.ROOT) }.distinct().size == playlists.size)
        // A restore is reported as successful only after the whole list is durable.
        persist(playlists, durable = true)
    }

    fun delete(id: String): Boolean = synchronized(LOCK) {
        val current = all()
        val updated = current.filterNot { it.id == id }
        if (updated.size == current.size) {
            false
        } else {
            persist(updated)
            true
        }
    }

    fun addVideo(id: String, uri: String): LocalPlaylist = synchronized(LOCK) {
        update(id) { LocalPlaylistPolicy.addVideo(it, uri, now()) }
    }

    fun addVideos(id: String, uris: List<String>): LocalPlaylist = synchronized(LOCK) {
        val current = all()
        val target = current.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("فهرست پخش پیدا نشد.")
        val timestamp = now()
        val updated = uris.distinct().fold(target) { playlist, uri ->
            LocalPlaylistPolicy.addVideo(playlist, uri, timestamp)
        }
        persist(current.map { if (it.id == id) updated else it })
        updated
    }

    fun removeVideo(id: String, uri: String): LocalPlaylist = synchronized(LOCK) {
        update(id) { LocalPlaylistPolicy.removeVideo(it, uri, now()) }
    }

    fun moveVideo(id: String, fromIndex: Int, toIndex: Int): LocalPlaylist = synchronized(LOCK) {
        update(id) { LocalPlaylistPolicy.moveVideo(it, fromIndex, toIndex, now()) }
    }

    private fun update(id: String, transform: (LocalPlaylist) -> LocalPlaylist): LocalPlaylist {
        val current = all()
        val target = current.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("فهرست پخش پیدا نشد.")
        val updatedTarget = transform(target)
        persist(current.map { if (it.id == id) updatedTarget else it })
        return updatedTarget
    }

    @android.annotation.SuppressLint("ApplySharedPref")
    private fun persist(playlists: List<LocalPlaylist>, durable: Boolean = false) {
        require(playlists.size <= LocalPlaylistPolicy.MAX_PLAYLISTS)
        val array = JSONArray()
        playlists.forEach { playlist ->
            // Vault media is never referenced from an unencrypted playlist.
            val uris = JSONArray().apply {
                playlist.videoUris.filterNot(MediaIdentity::isVault).forEach(::put)
            }
            array.put(JSONObject().apply {
                put(FIELD_ID, playlist.id)
                put(FIELD_NAME, playlist.name)
                put(FIELD_URIS, uris)
                put(FIELD_CREATED, playlist.createdAtMs)
                put(FIELD_UPDATED, playlist.updatedAtMs)
            })
        }
        val serialized = array.toString()
        require(serialized.length <= MAX_SERIALIZED_CHARACTERS) { "حجم فهرست پخش از حد مجاز بیشتر است." }
        val editor = preferences.edit()
            .putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            .putString(KEY_PLAYLISTS, serialized)
        if (durable) {
            check(editor.commit()) { "فهرست پخش روی حافظه ذخیره نشد." }
        } else {
            editor.apply()
        }
    }

    private fun now(): Long = System.currentTimeMillis().coerceAtLeast(0L)

    private companion object {
        /**
         * Serializes read-modify-write across every instance in the process. The restore path in
         * BackupScreen owns its own store instance, so an instance-level monitor let a concurrent
         * edit overwrite a restored playlist list.
         */
        val LOCK = Any()

        const val PREFERENCES_NAME = "os_local_playlists"
        const val KEY_PLAYLISTS = "playlists"
        const val KEY_SCHEMA_VERSION = "schema_version"
        const val SCHEMA_VERSION = 1
        const val MAX_SERIALIZED_CHARACTERS = 8 * 1024 * 1024
        const val EMPTY_ARRAY = "[]"
        const val FIELD_ID = "id"
        const val FIELD_NAME = "name"
        const val FIELD_URIS = "videoUris"
        const val FIELD_CREATED = "createdAtMs"
        const val FIELD_UPDATED = "updatedAtMs"
    }
}
