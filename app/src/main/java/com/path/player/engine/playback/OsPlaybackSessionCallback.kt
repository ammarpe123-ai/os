package com.path.player.engine.playback

import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Restricts full playback control to trusted Android controllers.
 *
 * MediaSessionService is exported so Android System UI, notification controls,
 * Bluetooth devices and other trusted system components can connect. Untrusted
 * third-party controllers are rejected rather than being granted playback access.
 */
@UnstableApi
internal class OsPlaybackSessionCallback : MediaSession.Callback {

    override fun onConnectAsync(
        session: MediaSession,
        controller: MediaSession.ControllerInfo
    ): ListenableFuture<MediaSession.ConnectionResult> {
        if (!controller.isTrusted) {
            return Futures.immediateFuture(MediaSession.ConnectionResult.reject())
        }
        return super.onConnectAsync(session, controller)
    }
}
