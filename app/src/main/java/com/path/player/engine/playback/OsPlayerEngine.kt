package com.path.player.engine.playback

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Owns the ExoPlayer instance and its terminal release operation.
 *
 * The MediaSessionService owns this engine. UI clients must connect through a
 * MediaController and must never construct or release the underlying player.
 */
@OptIn(UnstableApi::class)
class OsPlayerEngine(context: Context) {
    private val released = AtomicBoolean(false)

    val player: ExoPlayer = ExoPlayer.Builder(
        context.applicationContext,
        DefaultRenderersFactory(context.applicationContext)
            .setEnableDecoderFallback(true)
    )
        .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
        .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
        .build()
        .apply {
            playWhenReady = false
        }

    /**
     * Releases the player at most once. Must be called from the player
     * application's main thread, matching Media3's player thread contract.
     */
    fun release() {
        if (released.compareAndSet(false, true)) {
            player.release()
        }
    }

    private companion object {
        const val SEEK_INCREMENT_MS = 10_000L
    }
}
