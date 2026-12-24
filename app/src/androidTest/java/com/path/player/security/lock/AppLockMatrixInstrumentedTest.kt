package com.path.player.security.lock

import android.app.KeyguardManager
import android.content.Context
import androidx.media3.common.Player
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.path.player.designsystem.SharedPreferencesOsPreferenceStore
import com.path.player.engine.playback.PlaybackAccessGate
import com.path.player.engine.playback.PlaybackAccessPolicy
import com.path.player.engine.playback.PlaybackAccessState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * OS 6.0 Phase 5 — app-lock matrix on a device.
 *
 * The matrix is: no secure lock screen, timeout, rotation, process death and notification
 * resume. Rotation and process death are asserted through the exact mechanism MainActivity
 * uses (`AppLockSessionState` inside `rememberSaveable` and `AppLockStore` on
 * SharedPreferences); `rememberSaveable` itself is Compose runtime behaviour and is not
 * re-implemented here.
 *
 * Authored with the phase and deliberately **not executed** in this increment: the user
 * deferred every Gradle task, test, lint, instrumentation run and device check until the
 * complete OS 6.0 build. Device state is never modified: the test uses its own preferences
 * file and clears the process-wide playback gate afterwards.
 */
@RunWith(AndroidJUnit4::class)
class AppLockMatrixInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferencesName = "os_app_lock_matrix_test"
    private val preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)

    @After
    @Suppress("ApplySharedPref") // Test cleanup must be durable before the next test starts.
    fun tearDown() {
        preferences.edit().clear().commit()
        PlaybackAccessGate.reset()
    }

    private fun store(): AppLockStore = AppLockStore(
        SharedPreferencesOsPreferenceStore(preferences, synchronousWrites = true)
    )

    @Test
    fun noSecureLockScreenIsReportedAndCannotEnableTheLock() {
        val gate = DeviceCredentialGate(context)
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        assertEquals(keyguard.isDeviceSecure, gate.isDeviceSecure())

        val requested = AppLockSettings(AppLockScope.ENTIRE_APP, AppLockTimeout.ONE_MINUTE)
        if (!gate.isDeviceSecure()) {
            assertNull(
                "the platform cannot prompt without a secure lock screen",
                gate.createPromptIntent("بازکردن OS", "قفل دستگاه را تأیید کن.")
            )
            assertEquals(
                AppLockSettings.DEFAULT,
                AppLockPolicy.enforceDeviceSecure(requested, deviceSecure = false)
            )
            assertFalse(AppLockPolicy.isUsable(requested, deviceSecure = false))
        } else {
            assertEquals(requested, AppLockPolicy.enforceDeviceSecure(requested, deviceSecure = true))
        }
    }

    @Test
    fun timeoutIsPersistedSynchronouslyAndRelocksAfterTheGraceWindow() {
        val settings = AppLockSettings(AppLockScope.VAULT_ONLY, AppLockTimeout.ONE_MINUTE)
        store().save(settings)

        // A fresh instance is what a rotation or a restored Activity reads.
        val reloaded = store().load()
        assertEquals(settings, reloaded)
        assertFalse(AppLockPolicy.shouldLockOnReturn(reloaded, 59_999L))
        assertTrue(AppLockPolicy.shouldLockOnReturn(reloaded, 60_000L))
    }

    @Test
    fun rotationKeepsTheUnlockedFlagForTheSameProcess() {
        val saved = AppLockSessionState.save(unlocked = false, processId = "process-rotation")
        assertEquals(false, AppLockSessionState.restore(saved, processId = "process-rotation"))
        // The settings themselves survive a recreated Activity.
        val settings = AppLockSettings(AppLockScope.ENTIRE_APP, AppLockTimeout.THIRTY_SECONDS)
        store().save(settings)
        assertEquals(settings, store().load())
    }

    @Test
    fun processDeathRestartsLockedAndDropsTheSavedFlag() {
        store().save(AppLockSettings(AppLockScope.ENTIRE_APP, AppLockTimeout.FIVE_MINUTES))
        val saved = AppLockSessionState.save(unlocked = false, processId = "process-before-death")
        // A new process has a new id, so the stale "unlocked" flag is discarded.
        assertNull(AppLockSessionState.restore(saved, processId = "process-after-death"))
        val persisted = store().load()
        assertTrue(AppLockPolicy.lockedAtStart(persisted))
    }

    @Test
    fun notificationResumeIsBlockedWhileTheGateIsArmed() {
        PlaybackAccessGate.update(
            PlaybackAccessState(
                vaultGateEnabled = true,
                vaultAuthorized = false,
                wholeAppGateEnabled = true,
                wholeAppAuthorized = false
            )
        )
        assertTrue(
            PlaybackAccessGate.isCommandBlocked(Player.COMMAND_PLAY_PAUSE, "osvault://item-1")
        )
        assertTrue(
            PlaybackAccessGate.isCommandBlocked(
                Player.COMMAND_PLAY_PAUSE,
                "content://media/external/video/7"
            )
        )
        assertFalse(
            PlaybackAccessGate.isCommandBlocked(Player.COMMAND_STOP, "osvault://item-1")
        )

        // Unlocking publishes an authorized state; the same command is then allowed.
        PlaybackAccessGate.update(
            PlaybackAccessState(
                vaultGateEnabled = true,
                vaultAuthorized = true,
                wholeAppGateEnabled = true,
                wholeAppAuthorized = true
            )
        )
        assertFalse(
            PlaybackAccessGate.isCommandBlocked(Player.COMMAND_PLAY_PAUSE, "osvault://item-1")
        )
        assertFalse(
            PlaybackAccessPolicy.isMediaBlocked(
                "content://media/external/video/7",
                PlaybackAccessGate.state()
            )
        )
    }
}
