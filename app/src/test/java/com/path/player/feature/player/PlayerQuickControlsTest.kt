package com.path.player.feature.player

import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsLayoutMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerQuickControlsTest {

    private fun input(
        hasMedia: Boolean = true,
        isPlaying: Boolean = false,
        isSeekable: Boolean = true,
        speed: Float = 1f,
        subtitleActive: Boolean = false,
        seekStepMs: Long = 10_000L
    ) = PlayerQuickControlsInput(
        hasMedia = hasMedia,
        isPlaying = isPlaying,
        isSeekable = isSeekable,
        speed = speed,
        subtitleActive = subtitleActive,
        seekStepMs = seekStepMs
    )

    @Test
    fun `play pause announces the current state and stays usable without a known duration`() {
        val playing = PlayerQuickControls.plan(input(isPlaying = true, isSeekable = false)).playPause
        val paused = PlayerQuickControls.plan(input(isPlaying = false)).playPause

        assertEquals(PlayerQuickActionId.PLAY_PAUSE, playing.id)
        assertEquals("توقف موقت", playing.contentDescription)
        assertEquals("پخش", paused.contentDescription)
        assertTrue(playing.enabled)
        assertTrue(paused.enabled)
    }

    @Test
    fun `play pause is disabled only when there is neither media nor playback`() {
        val idle = PlayerQuickControls.plan(input(hasMedia = false, isPlaying = false)).playPause
        val ending = PlayerQuickControls.plan(input(hasMedia = false, isPlaying = true)).playPause

        assertFalse(idle.enabled)
        assertTrue(ending.enabled)
    }

    @Test
    fun `seek controls are disabled when the media is not seekable`() {
        val notSeekable = PlayerQuickControls.plan(input(isSeekable = false))
        val seekable = PlayerQuickControls.plan(input(isSeekable = true))

        assertFalse(notSeekable.rewind.enabled)
        assertFalse(notSeekable.forward.enabled)
        assertTrue(seekable.rewind.enabled)
        assertTrue(seekable.forward.enabled)
    }

    @Test
    fun `seek descriptions carry the real step in isolated ltr`() {
        val plan = PlayerQuickControls.plan(input(seekStepMs = 10_000L))
        val step = OsBidiText.isolateLtr("10")

        assertEquals("عقب رفتن $step ثانیه", plan.rewind.contentDescription)
        assertEquals("جلو رفتن $step ثانیه", plan.forward.contentDescription)
    }

    @Test
    fun `fractional seek step keeps one decimal`() {
        val plan = PlayerQuickControls.plan(input(seekStepMs = 1_500L))

        assertTrue(plan.rewind.contentDescription.contains("1.5"))
    }

    @Test
    fun `transport cluster order is rewind, play-pause, forward`() {
        val plan = PlayerQuickControls.plan(input())

        assertEquals(
            listOf(
                PlayerQuickActionId.REWIND,
                PlayerQuickActionId.PLAY_PAUSE,
                PlayerQuickActionId.FORWARD
            ),
            plan.transport.map { it.id }
        )
    }

    @Test
    fun `speed label uses persian digits and drops whole decimals`() {
        assertEquals("۱×", PlayerQuickControls.speedLabel(1f))
        assertEquals("۲×", PlayerQuickControls.speedLabel(2f))
        assertEquals("۱٫۵×", PlayerQuickControls.speedLabel(1.5f))
        assertEquals("۰٫۲۵×", PlayerQuickControls.speedLabel(0.25f))
    }

    @Test
    fun `speed control is active only away from the default`() {
        val normal = PlayerQuickControls.plan(input(speed = 1f)).speed
        val fast = PlayerQuickControls.plan(input(speed = 1.5f)).speed

        assertFalse(normal.active)
        assertTrue(normal.contentDescription.contains("عادی"))
        assertTrue(fast.active)
        assertTrue(fast.contentDescription.contains("۱٫۵"))
    }

    @Test
    fun `speed control needs media`() {
        val noMedia = PlayerQuickControls.plan(input(hasMedia = false)).speed

        assertFalse(noMedia.enabled)
    }

    @Test
    fun `subtitle control states on or off and is active when a subtitle is showing`() {
        val off = PlayerQuickControls.plan(input(subtitleActive = false)).subtitle
        val on = PlayerQuickControls.plan(input(subtitleActive = true)).subtitle

        assertEquals("زیرنویس", off.label)
        assertFalse(off.active)
        assertTrue(off.contentDescription.contains("خاموش"))
        assertTrue(on.active)
        assertTrue(on.contentDescription.contains("روشن"))
    }

    @Test
    fun `subtitle control needs media`() {
        val noMedia = PlayerQuickControls.plan(input(hasMedia = false)).subtitle

        assertFalse(noMedia.enabled)
    }

    @Test
    fun `control height never drops below the touch target floor`() {
        OsPlayerControlScale.entries.forEach { scale ->
            val height = PlayerTouchTarget.controlHeightDp(scale)
            assertTrue("$scale produced $height", height >= OsLayoutMetrics.MIN_TOUCH_TARGET_DP)
        }
        assertEquals(OsLayoutMetrics.MIN_TOUCH_TARGET_DP, PlayerTouchTarget.controlHeightDp(OsPlayerControlScale.COMPACT))
        assertEquals(60, PlayerTouchTarget.controlHeightDp(OsPlayerControlScale.LARGE))
    }

    @Test
    fun `primary play pause target is at least as tall as the side controls`() {
        OsPlayerControlScale.entries.forEach { scale ->
            assertTrue(
                PlayerTouchTarget.primaryHeightDp(scale) >= PlayerTouchTarget.controlHeightDp(scale)
            )
        }
        assertTrue(PlayerTouchTarget.primaryHeightDp(OsPlayerControlScale.STANDARD) >= OsLayoutMetrics.MIN_TOUCH_TARGET_DP)
    }

    @Test
    fun `non finite speed falls back to normal and is never highlighted`() {
        listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY).forEach { speed ->
            val control = PlayerQuickControls.plan(input(speed = speed)).speed
            assertEquals("۱×", control.label)
            assertFalse(control.active)
        }
    }

    @Test
    fun `negative speed is clamped in the label`() {
        assertEquals("۰×", PlayerQuickControls.speedLabel(-1.5f))
    }

    @Test
    fun `a zero seek step is announced as zero, not a negative value`() {
        val plan = PlayerQuickControls.plan(input(seekStepMs = -5_000L))
        val zero = OsBidiText.isolateLtr("0")

        assertEquals("عقب رفتن $zero ثانیه", plan.rewind.contentDescription)
    }

    @Test
    fun `speed and subtitle highlights need media`() {
        val noMedia = PlayerQuickControls.plan(
            input(hasMedia = false, speed = 1.5f, subtitleActive = true)
        )

        assertFalse(noMedia.speed.active)
        assertFalse(noMedia.subtitle.active)
        assertFalse(noMedia.speed.enabled)
        assertFalse(noMedia.subtitle.enabled)
    }
}
