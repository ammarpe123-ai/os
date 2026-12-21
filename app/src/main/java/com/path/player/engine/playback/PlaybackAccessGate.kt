package com.path.player.engine.playback

import androidx.media3.common.Player
import com.path.player.core.model.MediaIdentity

/**
 * Which OS gates currently apply to playback.
 *
 * [vaultAuthorized] and [wholeAppAuthorized] are decided by the Activity, which owns the
 * unlock flows. The playback service only reads them, so a media-notification or Bluetooth
 * command can never start decrypted vault audio while the app is locked or stopped.
 */
data class PlaybackAccessState(
    val vaultGateEnabled: Boolean = false,
    val wholeAppGateEnabled: Boolean = false,
    val vaultAuthorized: Boolean = true,
    val wholeAppAuthorized: Boolean = true
) {
    companion object {
        /** Conservative state used until the persisted lock settings are read. */
        fun fromPersistedGates(vaultGateEnabled: Boolean, wholeAppGateEnabled: Boolean) =
            PlaybackAccessState(
                vaultGateEnabled = vaultGateEnabled,
                wholeAppGateEnabled = wholeAppGateEnabled,
                vaultAuthorized = !vaultGateEnabled,
                wholeAppAuthorized = !wholeAppGateEnabled
            )
    }
}

/**
 * Pure rules shared by the session callback and the player listener.
 *
 * `COMMAND_PLAY_PAUSE` is blocked on purpose: a controller cannot say whether it is asking
 * to play or to pause, and letting it through would start decrypted vault audio. A gated item
 * is therefore never left running — [OsPlaybackService] pauses it the moment the gate arms —
 * and [Player.COMMAND_STOP] stays allowed so system UI can always end the session.
 */
object PlaybackAccessPolicy {

    /**
     * Commands that start, move or replace playback. Read-only commands and [Player.COMMAND_STOP]
     * stay allowed so system UI can still reflect and stop the session.
     */
    val MUTATING_COMMANDS: Set<Int> = setOf(
        Player.COMMAND_PLAY_PAUSE,
        Player.COMMAND_PREPARE,
        Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
        Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
        Player.COMMAND_SEEK_IN_CURRENT_WINDOW,
        Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
        Player.COMMAND_SEEK_TO_PREVIOUS_WINDOW,
        Player.COMMAND_SEEK_TO_PREVIOUS,
        Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
        Player.COMMAND_SEEK_TO_NEXT_WINDOW,
        Player.COMMAND_SEEK_TO_NEXT,
        Player.COMMAND_SEEK_TO_MEDIA_ITEM,
        Player.COMMAND_SEEK_TO_WINDOW,
        Player.COMMAND_SEEK_BACK,
        Player.COMMAND_SEEK_FORWARD,
        Player.COMMAND_SET_SPEED_AND_PITCH,
        Player.COMMAND_SET_MEDIA_ITEM,
        Player.COMMAND_CHANGE_MEDIA_ITEMS
    )

    /** True when this media may not start or move under the current gates. */
    fun isMediaBlocked(mediaUri: String?, state: PlaybackAccessState): Boolean =
        if (MediaIdentity.isVault(mediaUri.orEmpty())) {
            state.vaultGateEnabled && !state.vaultAuthorized
        } else {
            state.wholeAppGateEnabled && !state.wholeAppAuthorized
        }

    fun isCommandBlocked(
        command: Int,
        mediaUri: String?,
        state: PlaybackAccessState
    ): Boolean = command in MUTATING_COMMANDS && isMediaBlocked(mediaUri, state)
}

/**
 * Process-wide bridge between the Activity (writer) and the playback service (reader).
 *
 * Both live in the same application process. Listeners are notified on every change so the
 * service can pause immediately when a gate arms, even if the Activity is already gone.
 */
object PlaybackAccessGate {
    @Volatile
    private var current = PlaybackAccessState()

    private val listeners = LinkedHashSet<(PlaybackAccessState) -> Unit>()

    fun state(): PlaybackAccessState = current

    fun update(next: PlaybackAccessState) {
        current = next
        val snapshot = synchronized(listeners) { listeners.toList() }
        snapshot.forEach { listener -> listener(next) }
    }

    fun addListener(listener: (PlaybackAccessState) -> Unit) {
        synchronized(listeners) { listeners += listener }
    }

    fun removeListener(listener: (PlaybackAccessState) -> Unit) {
        synchronized(listeners) { listeners -= listener }
    }

    fun isMediaBlocked(mediaUri: String?): Boolean =
        PlaybackAccessPolicy.isMediaBlocked(mediaUri, current)

    fun isCommandBlocked(command: Int, mediaUri: String?): Boolean =
        PlaybackAccessPolicy.isCommandBlocked(command, mediaUri, current)

    /** Test-only reset so one test cannot leak a gate into another. */
    internal fun reset() {
        current = PlaybackAccessState()
        synchronized(listeners) { listeners.clear() }
    }
}
