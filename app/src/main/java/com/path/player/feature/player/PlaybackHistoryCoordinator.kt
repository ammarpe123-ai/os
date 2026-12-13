package com.path.player.feature.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.path.player.core.model.ActiveMedia
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.domain.library.MediaLibraryRepository

/**
 * Owns playback-history state and coordinates persistence.
 *
 * Compose observes [entries]; callers do not keep a second copy of the library
 * list in an Activity or screen.
 */
internal class PlaybackHistoryCoordinator(
    private val repository: MediaLibraryRepository
) {
    var entries by mutableStateOf(repository.all())
        private set

    fun load(): List<MediaLibraryEntry> {
        entries = repository.all()
        return entries
    }

    fun save(
        activeMedia: ActiveMedia?,
        playerMediaUri: String?,
        positionMs: Long,
        durationMs: Long,
        publishState: Boolean = true
    ): Boolean {
        val entry = PlaybackHistorySnapshot.create(
            activeMedia = activeMedia,
            playerMediaUri = playerMediaUri,
            positionMs = positionMs,
            durationMs = durationMs
        ) ?: return false

        repository.upsert(entry)
        if (publishState) entries = repository.all()
        return true
    }

    fun remove(uri: String): List<MediaLibraryEntry> {
        repository.remove(uri)
        entries = repository.all()
        return entries
    }

    fun clear(): List<MediaLibraryEntry> {
        repository.clear()
        entries = repository.all()
        return entries
    }
}
