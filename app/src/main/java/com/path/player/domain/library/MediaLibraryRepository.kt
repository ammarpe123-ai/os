package com.path.player.domain.library

import com.path.player.core.model.MediaLibraryEntry

/**
 * Domain contract for reading and maintaining the user's playback library.
 *
 * Implementations belong to the data layer; callers depend only on this interface.
 */
interface MediaLibraryRepository {
    fun all(): List<MediaLibraryEntry>

    fun upsert(entry: MediaLibraryEntry)

    fun remove(uri: String)

    fun clear()

    /** Restores a validated backup while preserving recorded timestamps. */
    fun replaceAll(entries: List<MediaLibraryEntry>) {
        clear()
        entries.forEach(::upsert)
    }
}
