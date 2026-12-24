package com.path.player.ui.components

import com.path.player.designsystem.OsRadius
import com.path.player.designsystem.OsSpacing
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Guards the one behavioural contract the shared sheet had to keep when it replaced the private
 * player sheet: the pinned 28 dp top corner and the 16 dp inner padding. If either token moves,
 * the player sheet geometry changes, so this test fails loudly. Authored for Phase 7 slice 2;
 * NOT executed in this pass.
 */
class Aurora3SheetGeometryTest {

    @Test
    fun `sheet corner radius preserves the previous player sheet geometry`() {
        assertEquals(28f, OsRadius.sheet.value, 0.01f)
    }

    @Test
    fun `sheet inner padding uses the shared large spacing step`() {
        assertEquals(16f, OsSpacing.lg.value, 0.01f)
    }
}
