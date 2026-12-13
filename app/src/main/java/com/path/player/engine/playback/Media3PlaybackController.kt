package com.path.player.engine.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import ir.masir.os.core.common.OsError
import ir.masir.os.core.common.OsResult
import ir.masir.os.core.media.VideoId
import ir.masir.os.core.playback.PlaybackCommand
import ir.masir.os.core.playback.PlaybackController
import ir.masir.os.core.playback.PlaybackPhase
import ir.masir.os.core.playback.PlaybackSessionId
import ir.masir.os.core.playback.PlaybackSnapshot
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Maps Media3's player state to the platform-neutral playback phase.
 * IDLE is intentionally distinct from PREPARING: stop() returns Media3 to
 * STATE_IDLE and must not leave the UI showing an indefinite loading state.
 */
internal fun playbackPhaseFor(
    playbackState: Int,
    isPlaying: Boolean,
    hasError: Boolean
): PlaybackPhase = when {
    hasError -> PlaybackPhase.FAILED
    playbackState == Player.STATE_ENDED -> PlaybackPhase.ENDED
    playbackState == Player.STATE_IDLE -> PlaybackPhase.IDLE
    playbackState == Player.STATE_BUFFERING -> PlaybackPhase.PREPARING
    playbackState == Player.STATE_READY && isPlaying -> PlaybackPhase.PLAYING
    playbackState == Player.STATE_READY -> PlaybackPhase.PAUSED
    else -> PlaybackPhase.PREPARING
}

/** Monotonic generation counter advanced for every Media3 item transition. */
internal class PlaybackGenerationTracker {
    private val value = AtomicLong(0L)

    fun onMediaItemTransition() {
        value.incrementAndGet()
    }

    fun current(): Long = value.get()
}

/**
 * Media3 client adapter for the platform-neutral playback contract.
 *
 * The MediaSessionService remains the sole ExoPlayer owner. This adapter only
 * operates on the Activity's connected MediaController (which implements Player).
 * Opening media deliberately remains with MainActivity's preflight pipeline.
 */
internal class Media3PlaybackController(
    private val player: Player
) : PlaybackController, AutoCloseable {

    private val sessionId = PlaybackSessionId(UUID.randomUUID().toString())
    private val generation = PlaybackGenerationTracker()
    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            generation.onMediaItemTransition()
        }
    }

    init {
        player.addListener(listener)
    }

    override suspend fun dispatch(command: PlaybackCommand): OsResult<PlaybackSnapshot> =
        safely {
            withContext(Dispatchers.Main.immediate) {
                when (command) {
                    is PlaybackCommand.Open ->
                        return@withContext OsResult.Failure(
                            OsError.Unsupported("open_requires_media_preflight")
                        )
                    PlaybackCommand.Play -> player.play()
                    PlaybackCommand.Pause -> player.pause()
                    is PlaybackCommand.SeekTo -> player.seekTo(command.positionMs)
                    is PlaybackCommand.SetPlaybackSpeed -> player.setPlaybackSpeed(command.speed)
                    PlaybackCommand.Stop -> player.stop()
                }
                OsResult.Success(snapshot())
            }
        }

    override suspend fun currentSnapshot(): OsResult<PlaybackSnapshot> = safely {
        withContext(Dispatchers.Main.immediate) {
            OsResult.Success(snapshot())
        }
    }

    override fun close() {
        player.removeListener(listener)
    }

    private fun snapshot(): PlaybackSnapshot {
        val mediaItem = player.currentMediaItem
        // A URI is a media locator, not the domain VideoId. Only expose an ID
        // when the Media3 item carries an explicit stable mediaId.
        val videoId = mediaItem?.mediaId?.takeIf { it.isNotBlank() }?.let(::VideoId)
        val phase = playbackPhaseFor(
            playbackState = player.playbackState,
            isPlaying = player.isPlaying,
            hasError = player.playerError != null
        )
        return PlaybackSnapshot(
            sessionId = sessionId,
            generation = generation.current(),
            videoId = videoId,
            phase = phase,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.takeIf { it >= 0L }
        )
    }

    private suspend fun safely(block: suspend () -> OsResult<PlaybackSnapshot>): OsResult<PlaybackSnapshot> = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: SecurityException) {
        OsResult.Failure(OsError.PermissionDenied)
    } catch (_: IllegalArgumentException) {
        OsResult.Failure(OsError.Validation("invalid_playback_command"))
    } catch (_: IllegalStateException) {
        OsResult.Failure(OsError.ProviderUnavailable("media3_session"))
    } catch (_: Exception) {
        OsResult.Failure(OsError.IoFailure)
    }
}
