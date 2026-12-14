package com.path.player.designsystem

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.path.player.ui.components.OsFilterChip
import com.path.player.ui.components.OsSegmentedControl
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumentation coverage for the reusable appearance controls. Compiled and executed on a
 * device/emulator only; the CI job compiles this source set.
 */
@RunWith(AndroidJUnit4::class)
class OsThemeUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun segmentedControlReportsSelection() {
        var selected = OsThemeMode.SYSTEM
        composeRule.setContent {
            OsTheme(appearance = OsAppearance.DEFAULT) {
                OsSegmentedControl(
                    options = OsThemeMode.entries,
                    selected = selected,
                    label = { it.label },
                    onSelect = { selected = it }
                )
            }
        }

        composeRule.onNodeWithText(OsThemeMode.LIGHT.label).performClick()

        composeRule.runOnIdle { assertEquals(OsThemeMode.LIGHT, selected) }
    }

    @Test
    fun filterChipExposesSelectedState() {
        composeRule.setContent {
            OsTheme(appearance = OsAppearance.DEFAULT) {
                OsFilterChip(text = "علاقه‌مندی‌ها", selected = true, onClick = {})
            }
        }

        composeRule.onNodeWithText("علاقه‌مندی‌ها").assertIsSelected()
    }

    @Test
    fun lightThemeRendersEveryDestinationLabel() {
        composeRule.setContent {
            OsTheme(appearance = OsAppearance(themeMode = OsThemeMode.LIGHT, accent = OsAccent.MINT)) {
                androidx.compose.foundation.layout.Column {
                    com.path.player.ui.OsMainDestination.entries.forEach {
                        androidx.compose.material3.Text(it.label)
                    }
                }
            }
        }

        com.path.player.ui.OsMainDestination.entries.forEach { destination ->
            composeRule.onNodeWithText(destination.label).assertExists()
        }
    }
}
