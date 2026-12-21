package com.path.player.studio.asr

import com.path.player.core.model.MediaIdentity

/**
 * Separates "a transcription is running" from "a transcription is running for the video
 * this panel is showing".
 *
 * The transcription service is a single foreground job with a process-wide state flow, so a
 * job started for video A keeps reporting progress after the user opens video B. Showing that
 * progress under B would be false; the panel must say the other video is busy instead.
 */
object TranscriptionPresentationPolicy {

    fun belongsToCurrentMedia(runningMediaUri: String?, selectedMediaUri: String?): Boolean {
        if (runningMediaUri.isNullOrBlank() || selectedMediaUri.isNullOrBlank()) return false
        return MediaIdentity.same(runningMediaUri, selectedMediaUri)
    }

    fun isOtherMediaRunning(runningMediaUri: String?, selectedMediaUri: String?): Boolean =
        !runningMediaUri.isNullOrBlank() && !belongsToCurrentMedia(runningMediaUri, selectedMediaUri)
}
