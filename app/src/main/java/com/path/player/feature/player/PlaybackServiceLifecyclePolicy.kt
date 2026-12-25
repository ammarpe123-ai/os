package com.path.player.feature.player

import androidx.media3.common.Player

/**
 * Decides whether the media session service must survive the task being swiped away.
 *
 * `isPlaying` is false while the player buffers (and before the first frame), so a task swipe
 * during buffering would tear down playback the user explicitly asked for. The real question is
 * whether the user still *intends* to play, which `playWhenReady`, a non-empty queue and a state
 * other than ENDED describe.
 */
object PlaybackServiceLifecyclePolicy {

    fun shouldKeepServiceAlive(
        playWhenReady: Boolean,
        mediaItemCount: Int,
        playbackState: Int
    ): Boolean = playWhenReady && mediaItemCount > 0 && playbackState != Player.STATE_ENDED
}
