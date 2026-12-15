package com.path.player.feature.player

import com.path.player.core.model.MediaLibraryEntry

/**
 * Automatic queue transitions must not replace an existing resume point with the
 * incoming item's initial position. A first-time queue item still gets a baseline row.
 */
internal object PlaybackTransitionHistoryPolicy {
    fun shouldRecordBaseline(existing: MediaLibraryEntry?): Boolean = existing == null
}
