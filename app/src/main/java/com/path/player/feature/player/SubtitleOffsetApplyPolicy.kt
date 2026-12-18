package com.path.player.feature.player

import com.path.player.core.model.MediaIdentity

/**
 * Decides whether an asynchronous subtitle-offset write may still be applied.
 *
 * The write can outlive the user's view: media or subtitle can change while the file is being
 * rewritten. Applying a stale result would restart the previous video and replace the queue, so
 * the request id and both identities must still match.
 */
object SubtitleOffsetApplyPolicy {

    fun isStillCurrent(
        requestId: Long,
        currentRequestId: Long,
        requestedMediaUri: String,
        currentMediaUri: String?,
        requestedSubtitleUri: String,
        currentSubtitleUri: String?
    ): Boolean =
        requestId == currentRequestId &&
            currentMediaUri != null &&
            MediaIdentity.same(currentMediaUri, requestedMediaUri) &&
            currentSubtitleUri != null &&
            currentSubtitleUri == requestedSubtitleUri
}
