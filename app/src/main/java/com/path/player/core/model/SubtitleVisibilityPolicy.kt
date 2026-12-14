package com.path.player.core.model

/**
 * Separates a user's explicit "subtitles off" choice from a subtitle that was
 * just generated or imported. A new attachment is always shown; an existing
 * attachment stays hidden when the user turned subtitles off for that media.
 */
object SubtitleVisibilityPolicy {
    fun shouldAutoSelect(
        hasSubtitle: Boolean,
        userDisabledSubtitles: Boolean,
        forceVisible: Boolean
    ): Boolean = hasSubtitle && (!userDisabledSubtitles || forceVisible)

    fun shouldDisableTrack(
        userDisabledSubtitles: Boolean,
        forceVisible: Boolean
    ): Boolean = userDisabledSubtitles && !forceVisible
}
