package com.path.player.feature.player

import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerOrientationModeTest {

    @Test
    fun mapsModesToAndroidOrientationRequests() {
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, PlayerOrientationMode.SYSTEM.requestedOrientation)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, PlayerOrientationMode.PORTRAIT.requestedOrientation)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, PlayerOrientationMode.LANDSCAPE.requestedOrientation)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR, PlayerOrientationMode.SENSOR.requestedOrientation)
    }

    @Test
    fun manualOrientationOverridesNeverEscapeFullscreenPlayback() {
        PlayerOrientationMode.entries.forEach { mode ->
            assertEquals(
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
                requestedOrientationFor(isFullscreen = false, mode = mode)
            )
        }
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            requestedOrientationFor(isFullscreen = true, mode = PlayerOrientationMode.PORTRAIT)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            requestedOrientationFor(isFullscreen = true, mode = PlayerOrientationMode.LANDSCAPE)
        )
    }

    @Test
    fun restoresKnownStoredModesAndDefaultsUnknownValuesToSystem() {
        PlayerOrientationMode.entries.forEach { mode ->
            assertEquals(mode, PlayerOrientationMode.fromStoredValue(mode.storageValue))
        }
        assertEquals(PlayerOrientationMode.SYSTEM, PlayerOrientationMode.fromStoredValue(null))
        assertEquals(PlayerOrientationMode.SYSTEM, PlayerOrientationMode.fromStoredValue("unknown"))
    }
}
