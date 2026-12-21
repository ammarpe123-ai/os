package com.path.player.engine.playback

import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Restricts full playback control to trusted Android controllers and enforces the OS gates.
 *
 * MediaSessionService is exported so Android System UI, notification controls,
 * Bluetooth devices and other trusted system components can connect. Untrusted
 * third-party controllers are rejected rather than being granted playback access.
 *
 * Trusted controllers still cannot start or move gated playback: the app lock and the
 * private vault decide authorization in the Activity, and this callback applies it inside
 * the service, where it also works while the Activity is stopped or gone.
 */
@UnstableApi
internal class OsPlaybackSessionCallback(
    private val currentMediaUri: () -> String?
) : MediaSession.Callback {

    override fun onConnectAsync(
        session: MediaSession,
        controller: MediaSession.ControllerInfo
    ): ListenableFuture<MediaSession.ConnectionResult> {
        if (!controller.isTrusted) {
            return Futures.immediateFuture(MediaSession.ConnectionResult.reject())
        }
        return super.onConnectAsync(session, controller)
    }

    override fun onPlayerCommandRequest(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        playerCommand: Int
    ): Int {
        if (PlaybackAccessGate.isCommandBlocked(playerCommand, currentMediaUri())) {
            return SessionResult.RESULT_ERROR_PERMISSION_DENIED
        }
        return super.onPlayerCommandRequest(session, controller, playerCommand)
    }
}
