package com.path.player.engine.playback

/** Action the playback service takes for an external audio interruption. */
enum class AudioInterruptionAction { PAUSE, KEEP_PLAYING, NONE }

/**
 * Pure policy for headphone unplug and audio-focus interruptions.
 *
 * Audio focus itself is delegated to ExoPlayer (`handleAudioFocus = true`), which
 * pauses on transient loss and resumes when focus returns while `playWhenReady`
 * is still true. A noisy event is different: the output route disappeared, so the
 * service pauses and never resumes automatically — the user must press play again.
 */
object AudioInterruptionPolicy {
    /**
     * `playWhenReady` is used instead of `isPlaying` because a player that is still
     * buffering would otherwise start on the loudspeaker after the headset is gone.
     */
    fun forBecomingNoisy(playWhenReady: Boolean): AudioInterruptionAction =
        if (playWhenReady) AudioInterruptionAction.PAUSE else AudioInterruptionAction.NONE

    fun shouldResumeAfterNoisy(): Boolean = false

    fun shouldResumeAfterFocusGain(playWhenReady: Boolean): Boolean = playWhenReady
}
