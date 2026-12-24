package com.path.player.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the shared accessibility vocabulary: no blank or duplicated labels, Persian text, and
 * the 48 dp touch floor. Authored for Phase 7; not executed in the Phase 7 authoring pass.
 */
class OsAccessibilityLabelsTest {

    private val persianBlock = "\u0600".."\u06FF"

    @Test
    fun `every action id has a non-blank persian label`() {
        OsActionId.entries.forEach { id ->
            val label = OsA11y.label(id)
            assertTrue("$id label is blank", label.isNotBlank())
            assertTrue(
                "$id label must be Persian: $label",
                label.any { it in persianBlock }
            )
        }
    }

    @Test
    fun `labels are unique so two different actions are never announced the same way`() {
        val labels = OsActionId.entries.map { OsA11y.label(it) }
        assertEquals(
            "duplicate labels: ${labels.groupBy { it }.filter { it.value.size > 1 }.keys}",
            labels.size,
            labels.toSet().size
        )
    }

    @Test
    fun `the touch target floor is the platform minimum`() {
        assertTrue(
            "icon-only actions must stay tappable",
            OsA11y.MIN_TOUCH_TARGET_DP >= 48
        )
        assertEquals(OsLayoutMetrics.MIN_TOUCH_TARGET_DP, OsA11y.MIN_TOUCH_TARGET_DP)
    }

    @Test
    fun `an action id lookup never falls back to an empty string`() {
        OsA11y.allLabels().forEach { (id, label) ->
            assertEquals(OsA11y.label(id), label)
            assertTrue(label.isNotEmpty())
        }
    }
}
