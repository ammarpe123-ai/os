package com.path.player.engine.playback

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.path.player.security.vault.VaultDataSourceFactory
import com.path.player.security.vault.VaultRepository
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

    private val vaultRepository: VaultRepository = VaultRepository.create(context)

    val player: ExoPlayer = ExoPlayer.Builder(
        context.applicationContext,
        DefaultRenderersFactory(context.applicationContext)
            .setEnableDecoderFallback(true)
    )
        // Decrypts osvault:// media inside the service; other schemes pass through.
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(VaultDataSourceFactory(context.applicationContext, vaultRepository))
        )
        .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
        .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
        // Local media only. Holding a wake lock while playing keeps screen-off audio
        // running and lets the sleep timer fire on time instead of after a deep sleep.
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true
        )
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
