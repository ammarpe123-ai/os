package com.path.player.feature.player

import android.media.AudioDeviceInfo
import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioSurfaceModelTest {

    private fun input(
        hasMedia: Boolean = true,
        isAudioOnly: Boolean = true,
        isPlaying: Boolean = false,
        suppressionReason: Int = Player.PLAYBACK_SUPPRESSION_REASON_NONE,
        routes: AudioRouteSnapshot = AudioRouteSnapshot(
            routes = listOf(AudioOutputRoute.SPEAKER),
            primary = AudioOutputRoute.SPEAKER
        ),
        volume: Float = 1f,
        effects: AudioEffectSupport = AudioEffectSupport(false, false, false),
        hasTranscript: Boolean = false,
        queueSize: Int = 1
    ) = AudioSurfaceInput(
        hasMedia = hasMedia,
        isAudioOnly = isAudioOnly,
        isPlaying = isPlaying,
        suppressionReason = suppressionReason,
        routes = routes,
        volume = volume,
        effects = effects,
        hasTranscript = hasTranscript,
        queueSize = queueSize
    )

    @Test
    fun `device types map to real output routes`() {
        assertEquals(AudioOutputRoute.SPEAKER, AudioSurfaceModel.routeForDeviceType(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))
        assertEquals(AudioOutputRoute.EARPIECE, AudioSurfaceModel.routeForDeviceType(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE))
        assertEquals(AudioOutputRoute.WIRED_HEADPHONES, AudioSurfaceModel.routeForDeviceType(AudioDeviceInfo.TYPE_WIRED_HEADPHONES))
        assertEquals(AudioOutputRoute.WIRED_HEADSET, AudioSurfaceModel.routeForDeviceType(AudioDeviceInfo.TYPE_WIRED_HEADSET))
        assertEquals(AudioOutputRoute.BLUETOOTH, AudioSurfaceModel.routeForDeviceType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))
        assertEquals(AudioOutputRoute.BLUETOOTH, AudioSurfaceModel.routeForDeviceType(AudioDeviceInfo.TYPE_BLE_HEADSET))
        assertEquals(AudioOutputRoute.USB, AudioSurfaceModel.routeForDeviceType(AudioDeviceInfo.TYPE_USB_HEADSET))
        assertEquals(AudioOutputRoute.HEARING_AID, AudioSurfaceModel.routeForDeviceType(AudioDeviceInfo.TYPE_HEARING_AID))
        assertEquals(AudioOutputRoute.UNKNOWN, AudioSurfaceModel.routeForDeviceType(9999))
    }

    @Test
    fun `snapshot prefers the most specific external route`() {
        val snapshot = AudioSurfaceModel.routeSnapshot(
            listOf(
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
            )
        )

        assertEquals(AudioOutputRoute.BLUETOOTH, snapshot.primary)
        assertTrue(snapshot.hasExternal)
        assertTrue(snapshot.routes.contains(AudioOutputRoute.SPEAKER))
    }

    @Test
    fun `unknown device types are ignored and speaker alone is not external`() {
        val snapshot = AudioSurfaceModel.routeSnapshot(
            listOf(9999, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        )

        assertEquals(listOf(AudioOutputRoute.SPEAKER), snapshot.routes)
        assertFalse(snapshot.hasExternal)
        assertFalse(AudioRouteSnapshot.UNKNOWN.isKnown)
    }

    @Test
    fun `focus reflects the real suppression reason`() {
        assertEquals(
            AudioFocusState.TRANSIENT_LOSS,
            AudioSurfaceModel.focusState(
                hasMedia = true,
                isPlaying = false,
                suppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS
            )
        )
        assertEquals(
            AudioFocusState.OUTPUT_UNSUITABLE,
            AudioSurfaceModel.focusState(
                hasMedia = true,
                isPlaying = false,
                suppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_UNSUITABLE_AUDIO_OUTPUT
            )
        )
        assertEquals(AudioFocusState.ACTIVE, AudioSurfaceModel.focusState(true, true, Player.PLAYBACK_SUPPRESSION_REASON_NONE))
        assertEquals(AudioFocusState.PAUSED, AudioSurfaceModel.focusState(true, false, Player.PLAYBACK_SUPPRESSION_REASON_NONE))
        assertEquals(AudioFocusState.NO_MEDIA, AudioSurfaceModel.focusState(false, false, Player.PLAYBACK_SUPPRESSION_REASON_NONE))
    }

    @Test
    fun `volume is clamped and formatted with persian digits`() {
        assertEquals(0f, AudioSurfaceModel.clampVolume(-2f))
        assertEquals(1f, AudioSurfaceModel.clampVolume(4f))
        assertEquals(1f, AudioSurfaceModel.clampVolume(Float.NaN))
        assertEquals(55, AudioSurfaceModel.volumePercent(0.55f))

        val plan = AudioSurfaceModel.plan(input(volume = 0.55f))
        assertEquals(55, plan.volumePercent)
        assertEquals("۵۵٪", plan.volumeLabel)
        assertTrue(plan.volumeEnabled)
    }

    @Test
    fun `unsupported effects are disabled with a reason instead of a fake slider`() {
        val none = AudioSurfaceModel.plan(input(effects = AudioEffectSupport(false, false, false)))
        assertTrue(none.effectRows.none { it.available })
        assertEquals("افکت صوتی در دسترس نیست", none.effectsSummary)
        assertTrue(none.effectRows.all { it.hint.isNotBlank() })

        val some = AudioSurfaceModel.plan(input(effects = AudioEffectSupport(equalizer = true, bassBoost = false, loudness = true)))
        assertTrue(some.effectRows.first { it.label == "اکولایزر" }.available)
        assertFalse(some.effectRows.first { it.label == "تقویت باس" }.available)
        assertTrue(some.effectsSummary.contains("اکولایزر"))
        assertTrue(some.effectsSummary.contains("تقویت بلندی صدا"))
    }

    @Test
    fun `audio surface never claims an in-app route change`() {
        val plan = AudioSurfaceModel.plan(
            input(routes = AudioSurfaceModel.routeSnapshot(listOf(AudioDeviceInfo.TYPE_WIRED_HEADSET)))
        )

        assertFalse(plan.canChangeRouteInApp)
        assertTrue(plan.routeHint.contains("اندروید"))
        assertEquals("هدست سیمی", plan.routeLabel)
        assertEquals("هدست سیمی", plan.routeDetail)
    }

    @Test
    fun `status pills carry only facts that are true`() {
        val quiet = AudioSurfaceModel.plan(input())
        assertEquals(listOf("صدا"), quiet.statusPills)

        val full = AudioSurfaceModel.plan(
            input(
                routes = AudioSurfaceModel.routeSnapshot(listOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)),
                hasTranscript = true,
                queueSize = 4
            )
        )
        assertEquals(listOf("صدا", "بلوتوث", "متن موجود", "۴ در صف"), full.statusPills)
    }

    @Test
    fun `transient focus loss is surfaced as a notice`() {
        val plan = AudioSurfaceModel.plan(
            input(
                isPlaying = false,
                suppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS
            )
        )

        assertTrue(plan.showTransientFocusNotice)
        assertTrue(plan.focusLabel.contains("موقت"))
        assertTrue(plan.focusHint.contains("خودکار"))
    }

    @Test
    fun `audio only transport stays usable through the existing quick controls`() {
        val plan = PlayerQuickControls.plan(
            PlayerQuickControlsInput(
                hasMedia = true,
                isPlaying = false,
                isSeekable = true,
                speed = 1f,
                subtitleActive = false,
                seekStepMs = 10_000L
            )
        )
        val audio = AudioSurfaceModel.plan(input())

        assertTrue(audio.isAudioOnly)
        assertTrue(plan.playPause.enabled)
        assertTrue(plan.rewind.enabled)
        assertTrue(plan.forward.enabled)
    }
}
