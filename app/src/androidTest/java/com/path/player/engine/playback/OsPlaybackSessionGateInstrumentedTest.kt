package com.path.player.engine.playback

import android.content.Context
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real MediaSession/MediaController check of the OS gate enforcement.
 *
 * This is the integration half of [PlaybackAccessGateTest]: it proves that a blocked
 * command is rejected by the session callback itself, not only by the Activity's own
 * listener. It needs a device or emulator; the JVM suite covers the pure policy.
 */
@UnstableApi
@RunWith(AndroidJUnit4::class)
class OsPlaybackSessionGateInstrumentedTest {

    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private var session: MediaSession? = null
    private var controller: MediaController? = null
    private var testPlayer: TestPlayer? = null

    @Before
    fun setUp() {
        PlaybackAccessGate.reset()
    }

    @After
    fun tearDown() {
        controller?.release()
        controller = null
        session?.release()
        session = null
        PlaybackAccessGate.reset()
    }

    private fun buildSession(currentUri: String?) {
        val player = TestPlayer()
        testPlayer = player
        session = MediaSession.Builder(context, player)
            .setCallback(OsPlaybackSessionCallback { currentUri })
            .build()
    }

    private fun connectController(): MediaController {
        val token = SessionToken.createSessionToken(context, session!!.platformToken).get()
        val future = MediaController.Builder(context, token).buildAsync()
        return future.get().also { controller = it }
    }

    @Test
    fun lockedVaultMediaRejectsPlayFromAController() {
        buildSession("osvault://item-1")
        PlaybackAccessGate.update(
            PlaybackAccessState(vaultGateEnabled = true, vaultAuthorized = false)
        )
        val connected = connectController()

        val failure = runCatching { connected.play() }.exceptionOrNull()
        assertTrue("play() must fail while the vault gate is armed", failure != null)
        assertEquals(false, testPlayer!!.wantsToPlay)
    }

    @Test
    fun authorizedVaultMediaAcceptsPlayFromAController() {
        buildSession("osvault://item-1")
        PlaybackAccessGate.update(
            PlaybackAccessState(vaultGateEnabled = true, vaultAuthorized = true)
        )
        val connected = connectController()

        connected.play()
        assertEquals(true, testPlayer!!.wantsToPlay)
    }

    @Test
    fun wholeAppGateRejectsOrdinaryMediaFromAController() {
        buildSession("content://media/external/video/7")
        PlaybackAccessGate.update(
            PlaybackAccessState(wholeAppGateEnabled = true, wholeAppAuthorized = false)
        )
        val connected = connectController()

        val failure = runCatching { connected.play() }.exceptionOrNull()
        assertTrue("play() must fail while the app gate is armed", failure != null)
        assertEquals(false, testPlayer!!.wantsToPlay)
    }

    @Test
    fun gateLifecycleAppliesToTheSameConnectedController() {
        buildSession("osvault://item-1")
        PlaybackAccessGate.update(
            PlaybackAccessState(vaultGateEnabled = true, vaultAuthorized = true)
        )
        val connected = connectController()
        connected.play()
        assertEquals(true, testPlayer!!.wantsToPlay)
        connected.pause()

        // Re-arming the gate (background, timeout) must block the already connected controller.
        PlaybackAccessGate.update(
            PlaybackAccessState(vaultGateEnabled = true, vaultAuthorized = false)
        )
        assertTrue(runCatching { connected.play() }.exceptionOrNull() != null)
        assertEquals(false, testPlayer!!.wantsToPlay)

        // A successful unlock publishes an authorized state again.
        PlaybackAccessGate.update(
            PlaybackAccessState(vaultGateEnabled = true, vaultAuthorized = true)
        )
        connected.play()
        assertEquals(true, testPlayer!!.wantsToPlay)
    }

    @Test
    fun readOnlyCommandsStayAvailableWhileGated() {
        buildSession("osvault://item-1")
        PlaybackAccessGate.update(
            PlaybackAccessState(vaultGateEnabled = true, vaultAuthorized = false)
        )
        val connected = connectController()

        assertTrue(runCatching { connected.currentMediaItem }.isSuccess)
        assertTrue(runCatching { connected.currentPosition }.isSuccess)
        assertTrue(runCatching { connected.currentTimeline }.isSuccess)
    }

    @Test
    fun stoppingGatedMediaStaysAllowed() {
        buildSession("osvault://item-1")
        PlaybackAccessGate.update(
            PlaybackAccessState(vaultGateEnabled = true, vaultAuthorized = false)
        )
        val connected = connectController()

        // Stop is a safety command; a gate must never trap a playing session.
        connected.stop()
    }

    /** Minimal player so the session has a real state without media codecs. */
    private class TestPlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        var wantsToPlay = false
        private var state = State.Builder()
            .setAvailableCommands(Player.Commands.Builder().addAllCommands().build())
            .build()

        override fun getState(): State = state

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
            wantsToPlay = playWhenReady
            state = state.buildUpon()
                .setPlayWhenReady(playWhenReady, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .build()
            invalidateState()
            return Futures.immediateVoidFuture()
        }

        override fun handlePrepare(): ListenableFuture<*> = Futures.immediateVoidFuture()

        override fun handleStop(): ListenableFuture<*> {
            wantsToPlay = false
            return Futures.immediateVoidFuture()
        }

        override fun handleSetMediaItems(
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<*> = Futures.immediateVoidFuture()

        override fun handleRelease(): ListenableFuture<*> = Futures.immediateVoidFuture()
    }
}
