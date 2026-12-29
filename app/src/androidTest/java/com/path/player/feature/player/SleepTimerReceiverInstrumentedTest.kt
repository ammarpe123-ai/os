package com.path.player.feature.player

import android.content.ComponentName
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.path.player.engine.playback.OsPlaybackService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * APEX-03 on a real package manager: the sleep-timer entry point must be private while the
 * playback service stays exported for MediaSession clients.
 *
 * A genuine cross-app probe needs a second installed APK (a different uid), which this test APK
 * cannot provide — it runs inside the app process. The export flag is the boundary the platform
 * enforces for that probe, so it is asserted directly.
 *
 * Authored only: no device or emulator is available in the audit environment.
 */
@RunWith(AndroidJUnit4::class)
class SleepTimerReceiverInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private class Recorder : SleepTimerCommands.Target {
        val events = mutableListOf<String>()

        override fun arm(deadlineEpochMs: Long) {
            events += "arm:$deadlineEpochMs"
        }

        override fun cancel() {
            events += "cancel"
        }

        override fun expire() {
            events += "expire"
        }

        override fun pause() {
            events += "pause"
        }
    }

    private val recorder = Recorder()

    @After
    fun tearDown() {
        SleepTimerCommands.unregister(recorder)
    }

    @Test
    fun theSleepTimerReceiverIsNotExported() {
        val info = context.packageManager.getReceiverInfo(
            ComponentName(context, SleepTimerReceiver::class.java),
            0
        )
        assertFalse("foreign apps must not deliver sleep-timer commands", info.exported)
    }

    @Test
    fun thePlaybackServiceStaysExportedForMediaSessionClients() {
        val info = context.packageManager.getServiceInfo(
            ComponentName(context, OsPlaybackService::class.java),
            0
        )
        assertTrue("MediaSession clients must still reach the playback service", info.exported)
    }

    @Test
    fun anExplicitArmBroadcastReachesTheRegisteredTarget() {
        SleepTimerCommands.register(recorder)

        context.sendBroadcast(
            Intent(context, SleepTimerReceiver::class.java)
                .setAction(SleepTimerScheduler.ACTION_ARM)
                .putExtra(SleepTimerScheduler.EXTRA_DEADLINE_EPOCH_MS, 1_700_000_000_000L)
        )

        awaitEvents(1)
        assertEquals(listOf("arm:1700000000000"), recorder.events)
    }

    @Test
    fun anUnknownActionIsIgnored() {
        SleepTimerCommands.register(recorder)

        context.sendBroadcast(
            Intent(context, SleepTimerReceiver::class.java)
                .setAction("com.example.action.NOT_A_SLEEP_TIMER")
        )

        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        assertTrue("an unrecognised action must not reach the service", recorder.events.isEmpty())
    }

    /** Broadcasts are delivered on the main looper, so wait for the dispatch instead of sleeping. */
    private fun awaitEvents(expected: Int) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val deadline = System.currentTimeMillis() + 5_000L
        while (recorder.events.size < expected && System.currentTimeMillis() < deadline) {
            instrumentation.waitForIdleSync()
            Thread.sleep(20L)
        }
    }
}
