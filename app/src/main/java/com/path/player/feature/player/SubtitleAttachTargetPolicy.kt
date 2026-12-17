package com.path.player.feature.player

import com.path.player.core.model.MediaIdentity

/**
 * Guards the final step of an asynchronous subtitle attach.
 *
 * A transcription or import runs off the main thread and may finish after the user has
 * switched media. The completion is captured for one media identity, but the player may
 * already be showing another. The live player identity must therefore be re-read right
 * before the commit; a value captured when the job started is stale by definition.
 *
 * Pure and Android-free so the race can be unit-tested.
 */
object SubtitleAttachTargetPolicy {

    /**
     * True only when [completedMediaUri] is still the item the player is showing.
     * A missing live identity, a blank key or a vault target must never be attached
     * because vault media is excluded from unencrypted subtitle storage.
     */
    fun isActiveTarget(completedMediaUri: String, livePlayerMediaUri: String?): Boolean {
        if (completedMediaUri.isBlank() || livePlayerMediaUri.isNullOrBlank()) return false
        if (MediaIdentity.isVault(completedMediaUri)) return false
        return MediaIdentity.same(livePlayerMediaUri, completedMediaUri)
    }

    /** Repeated emissions of the same completed run must not re-attach or reload playback. */
    fun isDuplicateCompletion(completionKey: String, handledKey: String?): Boolean =
        completionKey.isNotBlank() && completionKey == handledKey
}
