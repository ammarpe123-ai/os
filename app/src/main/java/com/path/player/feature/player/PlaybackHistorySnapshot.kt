package com.path.player.feature.player

import com.path.player.core.model.ActiveMedia
import com.path.player.core.model.MediaIdentity
import com.path.player.core.model.MediaLibraryEntry

/**
 * Builds a history record only when the service player's actual item matches
 * the media currently selected by the presentation layer.
 *
 * This prevents delayed player callbacks and preflight work from assigning
 * one media item's playback position to another item's history record.
 */
internal object PlaybackHistorySnapshot {
    fun create(
        activeMedia: ActiveMedia?,
        playerMediaUri: String?,
        positionMs: Long,
        durationMs: Long
    ): MediaLibraryEntry? {
        val media = activeMedia ?: return null
        if (playerMediaUri == null || !MediaIdentity.same(playerMediaUri, media.uri)) return null
        if (MediaIdentity.isVault(media.uri)) return null

        return MediaLibraryEntry(
            uri = media.uri,
            displayName = media.displayName,
            lastPositionMs = positionMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(0L)
        )
    }
}
