package com.path.player.designsystem

import androidx.compose.ui.unit.dp
import com.path.player.feature.player.OsPlayerControlScale
import com.path.player.feature.player.PlayerTouchTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps the 48 dp touch floor single-sourced. The floor is declared in [OsLayoutMetrics] and
 * mirrored by [OsA11y]; the player applies a scale factor to it, so a small factor must never be
 * able to shrink a hit area below the floor. A divergence there is invisible in a screenshot.
 *
 * Authored, not executed — Phase 7 policy forbids running Gradle.
 */
class OsTouchTargetAuditTest {

    @Test
    fun `every touch floor constant agrees with the layout metric`() {
        assertEquals(48, OsLayoutMetrics.MIN_TOUCH_TARGET_DP)
        assertEquals(OsLayoutMetrics.MIN_TOUCH_TARGET_DP, OsA11y.MIN_TOUCH_TARGET_DP)
    }

    @Test
    fun `no player control scale drops below the floor`() {
        OsPlayerControlScale.entries.forEach { scale ->
            assertTrue(
                "scale ${scale.storageValue} shrank the player control below the floor",
                PlayerTouchTarget.controlHeightDp(scale) >= OsLayoutMetrics.MIN_TOUCH_TARGET_DP
            )
        }
    }

    @Test
    fun `the standard control button is at least the touch floor`() {
        assertTrue(
            "OsSizing.controlButton must not be smaller than the floor",
            OsSizing.controlButton >= OsA11y.MIN_TOUCH_TARGET_DP.dp
        )
    }

    @Test
    fun `icon sizes stay inside the smallest touch target`() {
        val icons = listOf(
            OsSizing.iconXSmall, OsSizing.iconCompact, OsSizing.iconSmall,
            OsSizing.iconMedium, OsSizing.iconLarge, OsSizing.iconHero
        )
        icons.zipWithNext().forEach { (a, b) ->
            assertTrue("icon step $a must be smaller than $b", a < b)
        }
        assertTrue(
            "the largest glyph must leave padding inside a 48 dp target",
            icons.last() < OsA11y.MIN_TOUCH_TARGET_DP.dp
        )
    }
}
