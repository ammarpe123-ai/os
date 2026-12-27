package com.path.player.sync

/**
 * The minimal playback surface a remote command touches. Kept as an interface so the
 * command→action mapping is unit-tested with a fake instead of a real Media3 player.
 */
interface RemotePlaybackController {
    val isAvailable: Boolean
    fun play()
    fun pause()
    fun stop()
    fun seekTo(positionMs: Long)
    fun setVolume(volume: Float)
    fun setSpeed(speed: Float)
    fun skipToNext()
    fun skipToPrevious()
}

/** Stand-in for "no player is attached", so the unavailable path is exercised through policy. */
object UnavailableRemoteController : RemotePlaybackController {
    override val isAvailable: Boolean get() = false
    override fun play() = noOp()
    override fun pause() = noOp()
    override fun stop() = noOp()
    override fun seekTo(positionMs: Long) = noOp()
    override fun setVolume(volume: Float) = noOp()
    override fun setSpeed(speed: Float) = noOp()
    override fun skipToNext() = noOp()
    override fun skipToPrevious() = noOp()
    private fun noOp() = Unit
}

/**
 * Applies an already-validated [RemoteCommand] to [controller].
 *
 * Throws when the controller is unavailable or a command cannot be applied, so the sync host
 * answers with an ERROR frame instead of acknowledging (ACK) a command that never took effect.
 * The host only emits an ACK when this returns normally — after the action ran on the player's
 * application looper.
 */
object RemoteCommandApplication {
    /** Upper bound the caller waits for the application-looper hop before failing the command. */
    const val APPLY_TIMEOUT_MS = 2_000L

    fun apply(controller: RemotePlaybackController, command: RemoteCommand) {
        if (!controller.isAvailable) {
            throw IllegalStateException("پخش‌کننده در دسترس نیست؛ فرمان اعمال نشد.")
        }
        when (command.type) {
            RemoteCommandType.PLAY -> controller.play()
            RemoteCommandType.PAUSE -> controller.pause()
            RemoteCommandType.STOP -> controller.stop()
            RemoteCommandType.SEEK_TO ->
                controller.seekTo(requireNotNull(command.value) { "دستور جست‌وجو مقدار ندارد." }.toLong())
            RemoteCommandType.SET_VOLUME ->
                controller.setVolume(requireNotNull(command.value) { "دستور صدا مقدار ندارد." }.toFloat())
            RemoteCommandType.SET_SPEED ->
                controller.setSpeed(requireNotNull(command.value) { "دستور سرعت مقدار ندارد." }.toFloat())
            RemoteCommandType.NEXT -> controller.skipToNext()
            RemoteCommandType.PREVIOUS -> controller.skipToPrevious()
        }
    }
}
