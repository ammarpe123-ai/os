package com.path.player.feature.player

import androidx.media3.ui.AspectRatioFrameLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The standalone video-fit control is untouched by the AGS refactor: it still owns every
 * Media3 resize mode, still normalises junk input and still cycles from the player overlay.
 */
class PlayerVideoFitTest {

    @Test
    fun `every supported mode is a real Media3 resize mode`() {
        assertEquals(
            listOf(
                AspectRatioFrameLayout.RESIZE_MODE_FIT,
                AspectRatioFrameLayout.RESIZE_MODE_FILL,
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH,
                AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
            ),
            PlayerVideoFit.supported
        )
        assertEquals(5, PlayerVideoFit.supported.toSet().size)
    }

    @Test
    fun `stored values survive a round trip`() {
        PlayerVideoFit.supported.forEach { mode ->
            assertEquals(mode, PlayerVideoFit.normalize(mode))
        }
    }

    @Test
    fun `unknown stored values fall back to fit instead of inventing a mode`() {
        assertEquals(AspectRatioFrameLayout.RESIZE_MODE_FIT, PlayerVideoFit.normalize(-1))
        assertEquals(AspectRatioFrameLayout.RESIZE_MODE_FIT, PlayerVideoFit.normalize(99))
    }

    @Test
    fun `the overlay button cycles fit then fill then zoom then back to fit`() {
        assertEquals(
            AspectRatioFrameLayout.RESIZE_MODE_FILL,
            PlayerVideoFit.next(AspectRatioFrameLayout.RESIZE_MODE_FIT)
        )
        assertEquals(
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
            PlayerVideoFit.next(AspectRatioFrameLayout.RESIZE_MODE_FILL)
        )
        assertEquals(
            AspectRatioFrameLayout.RESIZE_MODE_FIT,
            PlayerVideoFit.next(AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
        )
    }

    @Test
    fun `the cycle recovers from an unknown mode and never gets stuck`() {
        assertEquals(
            AspectRatioFrameLayout.RESIZE_MODE_FILL,
            PlayerVideoFit.next(42)
        )
        var mode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        val cycle = mutableListOf(mode)
        repeat(2) {
            mode = PlayerVideoFit.next(mode)
            cycle += mode
        }
        // Three distinct states, then the cycle returns to where it started.
        assertEquals(3, cycle.toSet().size)
        assertEquals(AspectRatioFrameLayout.RESIZE_MODE_FIT, PlayerVideoFit.next(mode))
    }

    @Test
    fun `fixed modes are valid but outside the short overlay cycle`() {
        listOf(
            AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH,
            AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
        ).forEach { mode ->
            assertTrue(mode in PlayerVideoFit.supported)
            assertEquals(AspectRatioFrameLayout.RESIZE_MODE_FIT, PlayerVideoFit.next(mode))
        }
    }

    @Test
    fun `the preference file is the player's own, not AGS`() {
        assertEquals("os_player_settings", PlayerVideoFit.PREFERENCES_NAME)
        assertEquals("resize_mode", PlayerVideoFit.KEY_RESIZE_MODE)
    }
}
