package com.path.player.feature.library

/**
 * A user-owned, offline playlist. Entries reference existing media URIs; the playlist
 * never copies media files or assumes ownership of the underlying storage permission.
 */
data class LocalPlaylist(
    val id: String,
    val name: String,
    val videoUris: List<String>,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    init {
        require(id.isNotBlank()) { "Playlist ID must not be blank." }
        require(name.isNotBlank() && name == name.trim()) { "Playlist name must be trimmed and non-empty." }
        require(videoUris.all { it.isNotBlank() && it.length <= LocalPlaylistPolicy.MAX_URI_LENGTH }) { "Playlist media URI is blank or too long." }
        require(videoUris.distinct().size == videoUris.size) { "Playlist media URIs must be unique." }
        require(createdAtMs >= 0L && updatedAtMs >= createdAtMs) { "Playlist timestamps are invalid." }
    }
}

/** Pure, bounded operations shared by the persistence and UI layers. */
object LocalPlaylistPolicy {
    const val MAX_PLAYLISTS = 50
    const val MAX_NAME_LENGTH = 48
    const val MAX_ITEMS_PER_PLAYLIST = 1_000
    const val MAX_URI_LENGTH = 2_048

    private fun nextUpdatedAt(playlist: LocalPlaylist, nowMs: Long): Long {
        require(nowMs >= playlist.createdAtMs) { "زمان ویرایش فهرست نمی‌تواند قبل از ساخت آن باشد." }
        // Wall-clock corrections must never make the persisted modification time regress.
        return maxOf(nowMs, playlist.updatedAtMs)
    }

    fun normalizeName(raw: String): String {
        val name = raw.trim()
        require(name.isNotEmpty()) { "نام فهرست پخش نمی‌تواند خالی باشد." }
        require(name.length <= MAX_NAME_LENGTH) { "نام فهرست پخش حداکثر ۴۸ نویسه است." }
        require(name.none { Character.isISOControl(it) }) { "نام فهرست پخش نویسهٔ کنترلی دارد." }
        return name
    }

    fun create(
        existing: List<LocalPlaylist>,
        id: String,
        rawName: String,
        nowMs: Long
    ): LocalPlaylist {
        require(existing.size < MAX_PLAYLISTS) { "تعداد فهرست‌های پخش به سقف مجاز رسیده است." }
        require(id.isNotBlank() && existing.none { it.id == id }) { "شناسهٔ فهرست پخش تکراری یا نامعتبر است." }
        val name = normalizeName(rawName)
        require(existing.none { it.name.equals(name, ignoreCase = true) }) {
            "فهرستی با این نام از قبل وجود دارد."
        }
        require(nowMs >= 0L)
        return LocalPlaylist(id, name, emptyList(), nowMs, nowMs)
    }

    fun rename(existing: List<LocalPlaylist>, playlistId: String, rawName: String, nowMs: Long): List<LocalPlaylist> {
        val playlist = existing.firstOrNull { it.id == playlistId }
            ?: throw IllegalArgumentException("فهرست پخش پیدا نشد.")
        val name = normalizeName(rawName)
        require(existing.none { it.id != playlistId && it.name.equals(name, ignoreCase = true) }) {
            "فهرستی با این نام از قبل وجود دارد."
        }
        val updatedAt = nextUpdatedAt(playlist, nowMs)
        return existing.map { if (it.id == playlistId) it.copy(name = name, updatedAtMs = updatedAt) else it }
    }

    fun addVideo(playlist: LocalPlaylist, uri: String, nowMs: Long): LocalPlaylist {
        require(uri.isNotBlank() && uri.length <= MAX_URI_LENGTH) { "شناسهٔ ویدیو معتبر نیست یا بیش از حد طولانی است." }
        if (uri in playlist.videoUris) return playlist
        require(playlist.videoUris.size < MAX_ITEMS_PER_PLAYLIST) { "این فهرست پخش به سقف تعداد ویدیو رسیده است." }
        return playlist.copy(videoUris = playlist.videoUris + uri, updatedAtMs = nextUpdatedAt(playlist, nowMs))
    }

    fun removeVideo(playlist: LocalPlaylist, uri: String, nowMs: Long): LocalPlaylist {
        if (uri !in playlist.videoUris) return playlist
        return playlist.copy(videoUris = playlist.videoUris.filterNot { it == uri }, updatedAtMs = nextUpdatedAt(playlist, nowMs))
    }

    fun moveVideo(playlist: LocalPlaylist, fromIndex: Int, toIndex: Int, nowMs: Long): LocalPlaylist {
        require(fromIndex in playlist.videoUris.indices && toIndex in playlist.videoUris.indices) {
            "جایگاه ویدیو در فهرست پخش معتبر نیست."
        }
        if (fromIndex == toIndex) return playlist
        val items = playlist.videoUris.toMutableList()
        val moved = items.removeAt(fromIndex)
        items.add(toIndex, moved)
        return playlist.copy(videoUris = items, updatedAtMs = nextUpdatedAt(playlist, nowMs))
    }
}
