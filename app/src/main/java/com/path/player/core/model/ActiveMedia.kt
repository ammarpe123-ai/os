package com.path.player.core.model

/**
 * Immutable identity and display metadata for the media currently selected by the UI.
 * The URI string is the stable key used by playback, history, and per-media settings.
 */
data class ActiveMedia(
    val uri: String,
    val displayName: String
) {
    init {
        require(uri.isNotBlank()) { "Active media URI must not be blank." }
        require(displayName.isNotBlank()) { "Active media display name must not be blank." }
    }
}
