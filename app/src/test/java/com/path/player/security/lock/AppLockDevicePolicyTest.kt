package com.path.player.security.lock

import androidx.media3.common.Player
import com.path.player.engine.playback.PlaybackAccessPolicy
import com.path.player.engine.playback.PlaybackAccessState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * OS 6.0 Phase 5 — app-lock matrix that does not need a UI.
 *
 * Authored with the phase and deliberately **not executed** in this increment: the user
 * deferred every Gradle task, test, lint and device check until the complete OS 6.0 build.
 */
class AppLockDevicePolicyTest {

    private val vaultMedia = "osvault://item-1"
    private val plainMedia = "content://media/external/video/7"

    @Test
    fun `an enabled lock is stored as off on a device without a secure lock screen`() {
        listOf(AppLockScope.ENTIRE_APP, AppLockScope.VAULT_ONLY).forEach { scope ->
            val requested = AppLockSettings(scope, AppLockTimeout.ONE_MINUTE)
            assertEquals(
                AppLockSettings.DEFAULT,
                AppLockPolicy.enforceDeviceSecure(requested, deviceSecure = false)
            )
        }
    }

    @Test
    fun `a secure device keeps the requested scope and timeout`() {
        val requested = AppLockSettings(AppLockScope.VAULT_ONLY, AppLockTimeout.FIVE_MINUTES)
        assertEquals(requested, AppLockPolicy.enforceDeviceSecure(requested, deviceSecure = true))
    }

    @Test
    fun `turning the lock off is always persisted`() {
        val off = AppLockSettings(AppLockScope.OFF, AppLockTimeout.ONE_MINUTE)
        assertEquals(
            AppLockSettings.DEFAULT,
            AppLockPolicy.enforceDeviceSecure(off, deviceSecure = false)
        )
    }

    @Test
    fun `rotation keeps an unlocked session because the saved process id matches`() {
        val saved = AppLockSessionState.save(unlocked = false, processId = "process-a")
        assertEquals(false, AppLockSessionState.restore(saved, processId = "process-a"))
        val locked = AppLockSessionState.save(unlocked = true, processId = "process-a")
        assertEquals(true, AppLockSessionState.restore(locked, processId = "process-a"))
    }

    @Test
    fun `process death discards the saved unlock flag`() {
        val saved = AppLockSessionState.save(unlocked = false, processId = "process-a")
        assertNull(AppLockSessionState.restore(saved, processId = "process-b"))
        // A malformed saved list is not trusted either.
        assertNull(AppLockSessionState.restore(emptyList(), processId = "process-a"))
    }

    @Test
    fun `a cold start with the lock enabled begins locked`() {
        val settings = AppLockSettings(AppLockScope.ENTIRE_APP, AppLockTimeout.FIVE_MINUTES)
        assertTrue(AppLockPolicy.lockedAtStart(settings))
        assertFalse(AppLockPolicy.lockedAtStart(AppLockSettings.DEFAULT))
    }

    @Test
    fun `the return timeout matrix matches the selected grace window`() {
        val immediate = AppLockSettings(AppLockScope.ENTIRE_APP, AppLockTimeout.IMMEDIATE)
        assertTrue(AppLockPolicy.shouldLockOnReturn(immediate, 0L))
        val thirty = AppLockSettings(AppLockScope.ENTIRE_APP, AppLockTimeout.THIRTY_SECONDS)
        assertFalse(AppLockPolicy.shouldLockOnReturn(thirty, 29_999L))
        assertTrue(AppLockPolicy.shouldLockOnReturn(thirty, 30_000L))
        val five = AppLockSettings(AppLockScope.VAULT_ONLY, AppLockTimeout.FIVE_MINUTES)
        assertFalse(AppLockPolicy.shouldLockOnReturn(five, 299_999L))
        assertTrue(AppLockPolicy.shouldLockOnReturn(five, 300_000L))
    }

    @Test
    fun `a notification resume cannot start or pause a lock-gated item`() {
        val state = PlaybackAccessState(
            vaultGateEnabled = true,
            vaultAuthorized = false,
            wholeAppGateEnabled = true,
            wholeAppAuthorized = false
        )
        listOf(vaultMedia, plainMedia).forEach { media ->
            assertTrue(
                PlaybackAccessPolicy.isCommandBlocked(Player.COMMAND_PLAY_PAUSE, media, state)
            )
            assertTrue(
                PlaybackAccessPolicy.isCommandBlocked(Player.COMMAND_PREPARE, media, state)
            )
        }
        // STOP is a safety command: a gate must never trap a running session.
        assertFalse(PlaybackAccessPolicy.isCommandBlocked(Player.COMMAND_STOP, plainMedia, state))
    }
}
