package com.path.player.core.model

/**
 * Platform-independent metadata for one item in the user's media library.
 *
 * Persisted legacy values are normalized by the data layer before construction.
 * This model keeps invalid identity and playback timing values out of the domain.
 */
data class MediaLibraryEntry(
    val uri: String,
    val displayName: String,
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val lastPlayedAt: Long = System.currentTimeMillis()
) {
    init {
        require(uri.isNotBlank()) { "Media URI must not be blank." }
        require(lastPositionMs >= 0L) { "Playback position must not be negative." }
        require(durationMs >= 0L) { "Media duration must not be negative." }
        require(lastPlayedAt >= 0L) { "Last-played timestamp must not be negative." }
    }
}
