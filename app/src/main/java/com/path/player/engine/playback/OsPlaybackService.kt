package com.path.player.engine.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat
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
    private var noisyReceiverRegistered = false

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != AudioManager.ACTION_AUDIO_BECOMING_NOISY) return
            val player = playbackEngine?.player ?: return
            when (AudioInterruptionPolicy.forBecomingNoisy(player.playWhenReady)) {
                AudioInterruptionAction.PAUSE -> player.pause()
                AudioInterruptionAction.KEEP_PLAYING, AudioInterruptionAction.NONE -> Unit
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        val engine = OsPlayerEngine(applicationContext)
        playbackEngine = engine
        mediaSession = MediaSession.Builder(this, engine.player)
            .setCallback(OsPlaybackSessionCallback())
            .build()
        registerNoisyReceiver()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = playbackEngine?.player
        if (player == null || !player.isPlaying) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        unregisterNoisyReceiver()
        mediaSession?.release()
        mediaSession = null

        playbackEngine?.release()
        playbackEngine = null

        super.onDestroy()
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                this,
                becomingNoisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        }
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        runCatching { unregisterReceiver(becomingNoisyReceiver) }
        noisyReceiverRegistered = false
    }
}
