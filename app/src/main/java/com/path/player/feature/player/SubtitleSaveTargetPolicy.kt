package com.path.player.feature.player

/** What a completed subtitle save should do to the live player. */
internal enum class SubtitleSaveAction {
    /** The saved subtitle belongs to the video that is still open: reload it with the track. */
    RELOAD_TARGET,

    /** No video is open yet; keep the file and let the next playback pick it up. */
    NO_MEDIA,

    /** The user switched videos while saving; never restart the previous video. */
    KEEP_FOR_LATER
}

/**
 * A subtitle downloaded or translated for the video that was open when the save started must
 * only be pushed into playback if that video is still open when the IO finishes.
 */
internal object SubtitleSaveTargetPolicy {
    fun afterSave(savedForMediaUri: String?, livePlayerMediaUri: String?): SubtitleSaveAction = when {
        savedForMediaUri == null -> SubtitleSaveAction.NO_MEDIA
        SubtitleAttachTargetPolicy.isActiveTarget(savedForMediaUri, livePlayerMediaUri) ->
            SubtitleSaveAction.RELOAD_TARGET
        else -> SubtitleSaveAction.KEEP_FOR_LATER
    }
}
