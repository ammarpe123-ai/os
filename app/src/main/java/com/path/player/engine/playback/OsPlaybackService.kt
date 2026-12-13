package com.path.player.engine.playback

import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Process-level owner for OS Ultimate playback.
 *
 * The Activity connects to this service through a MediaController. This service
 * owns the single ExoPlayer instance for foreground and background playback.
 */
@UnstableApi
class OsPlaybackService : MediaSessionService() {

    private var playbackEngine: OsPlayerEngine? = null
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()

        val engine = OsPlayerEngine(applicationContext)
        playbackEngine = engine
        mediaSession = MediaSession.Builder(this, engine.player)
            .setCallback(OsPlaybackSessionCallback())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null

        playbackEngine?.release()
        playbackEngine = null

        super.onDestroy()
    }
}
