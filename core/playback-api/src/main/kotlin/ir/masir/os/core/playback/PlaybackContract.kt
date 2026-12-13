package ir.masir.os.core.playback

import ir.masir.os.core.common.OsResult
import ir.masir.os.core.media.VideoId

@JvmInline
value class PlaybackSessionId(val value: String) {
    init { require(value.isNotBlank()) }
}

enum class PlaybackPhase { IDLE, PREPARING, READY, PLAYING, PAUSED, ENDED, FAILED }

data class PlaybackSnapshot(
    val sessionId: PlaybackSessionId,
    val generation: Long,
    val videoId: VideoId?,
    val phase: PlaybackPhase,
    val positionMs: Long,
    val durationMs: Long?,
) {
    init {
        require(generation >= 0)
        require(positionMs >= 0)
        require(durationMs == null || durationMs >= 0)
    }
}

/** Commands are intents; the playback platform module owns execution and MediaSession lifecycle. */
sealed interface PlaybackCommand {
    data class Open(val videoId: VideoId) : PlaybackCommand
    data object Play : PlaybackCommand
    data object Pause : PlaybackCommand
    data class SeekTo(val positionMs: Long) : PlaybackCommand {
        init { require(positionMs >= 0) }
    }
    data class SetPlaybackSpeed(val speed: Float) : PlaybackCommand {
        init { require(speed.isFinite() && speed > 0f) }
    }
    data object Stop : PlaybackCommand
}

/** Platform adapters own command execution; expected failures use the shared result contract. */
interface PlaybackController {
    suspend fun dispatch(command: PlaybackCommand): OsResult<PlaybackSnapshot>
    suspend fun currentSnapshot(): OsResult<PlaybackSnapshot>
}
