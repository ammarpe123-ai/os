package com.path.player.ui.aurora2

import com.path.player.os4.OsExperienceMode
import com.path.player.ui.OsMainDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraNavigationModelTest {

    @Test
    fun `layout switches at the rail breakpoint`() {
        assertEquals(AuroraNavLayout.BOTTOM_BAR, AuroraNavigationModel.layoutFor(420))
        assertEquals(AuroraNavLayout.RAIL, AuroraNavigationModel.layoutFor(900))
    }

    @Test
    fun `bottom tabs follow the existing destination model`() {
        assertEquals(
            listOf(OsMainDestination.HOME, OsMainDestination.LIBRARY, OsMainDestination.PLAYLISTS),
            AuroraNavigationModel.bottomTabs(OsExperienceMode.ADVANCED)
        )
    }

    @Test
    fun `overflow rows include history only when it exists`() {
        val without = AuroraNavigationModel.overflowRows(OsExperienceMode.ADVANCED, historyAvailable = false)
        val with = AuroraNavigationModel.overflowRows(OsExperienceMode.ADVANCED, historyAvailable = true)

        assertFalse(without.any { it.isHistory })
        assertTrue(with.any { it.isHistory })
        assertEquals(without.size + 1, with.size)
    }

    @Test
    fun `simple mode keeps settings and hides studio`() {
        val rows = AuroraNavigationModel.overflowRows(OsExperienceMode.SIMPLE, historyAvailable = false)

        assertTrue(rows.any { it.destination == OsMainDestination.SETTINGS })
        assertFalse(rows.any { it.destination == OsMainDestination.STUDIO })
    }

    @Test
    fun `active tab mirrors the shared navigation model`() {
        assertEquals(OsMainDestination.HOME, AuroraNavigationModel.activeTab(OsMainDestination.HOME))
        assertTrue(AuroraNavigationModel.moreTabActive(OsMainDestination.STUDIO))
        assertFalse(AuroraNavigationModel.moreTabActive(OsMainDestination.LIBRARY))
    }
}
