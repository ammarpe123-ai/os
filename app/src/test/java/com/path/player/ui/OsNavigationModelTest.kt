package com.path.player.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.path.player.os4.OsExperienceMode

class OsNavigationModelTest {
    @Test
    fun `phone navigation exposes three primary tabs plus overflow`() {
        assertEquals(3, OsNavigationModel.primaryDestinations.size)
        assertEquals(
            listOf(
                OsMainDestination.HOME,
                OsMainDestination.LIBRARY,
                OsMainDestination.PLAYLISTS
            ),
            OsNavigationModel.primaryDestinations
        )
        assertEquals(
            listOf(
                OsMainDestination.STUDIO,
                OsMainDestination.SETTINGS
            ),
            OsNavigationModel.overflowDestinations
        )
    }

    @Test
    fun `every destination is reachable exactly once`() {
        val reachable = OsNavigationModel.primaryDestinations + OsNavigationModel.overflowDestinations
        // Folders are folded into the Library hub, so they are intentionally not a nav row.
        val expected = OsMainDestination.entries.toSet() - OsMainDestination.FOLDERS

        assertEquals(expected, reachable.toSet())
        assertEquals(expected.size, reachable.size)
    }

    @Test
    fun `primary destinations select themselves`() {
        OsNavigationModel.primaryDestinations.forEach { destination ->
            assertTrue(OsNavigationModel.isPrimary(destination))
            assertEquals(destination, OsNavigationModel.activeTab(destination))
        }
    }

    @Test
    fun `overflow destinations select the more tab`() {
        OsNavigationModel.overflowDestinations.forEach { destination ->
            assertFalse(OsNavigationModel.isPrimary(destination))
            assertNull(OsNavigationModel.activeTab(destination))
        }
    }

    @Test
    fun `simple mode hides folder management and falls back to home`() {
        val overflow = OsNavigationModel.overflowFor(OsExperienceMode.SIMPLE)
        assertFalse(overflow.contains(OsMainDestination.FOLDERS))
        assertTrue(overflow.contains(OsMainDestination.SETTINGS))
        assertEquals(
            OsMainDestination.LIBRARY,
            OsNavigationModel.effectiveDestination(OsMainDestination.FOLDERS, OsExperienceMode.SIMPLE)
        )
        assertEquals(
            OsMainDestination.LIBRARY,
            OsNavigationModel.effectiveDestination(OsMainDestination.LIBRARY, OsExperienceMode.SIMPLE)
        )
    }

    @Test
    fun `simple overflow does not duplicate a primary tab`() {
        val primary = OsNavigationModel.primaryFor(OsExperienceMode.SIMPLE)
        val overflow = OsNavigationModel.overflowFor(OsExperienceMode.SIMPLE)

        assertTrue(overflow.none { it in primary })
        assertEquals(listOf(OsMainDestination.SETTINGS), overflow)
    }

    @Test
    fun `advanced mode keeps every destination reachable`() {
        val reachable = OsNavigationModel.primaryFor(OsExperienceMode.ADVANCED) +
            OsNavigationModel.overflowFor(OsExperienceMode.ADVANCED)
        assertEquals(
            OsMainDestination.entries.toSet() - OsMainDestination.FOLDERS,
            reachable.toSet()
        )
    }

    @Test
    fun `labels stay short enough for a bottom bar`() {
        OsMainDestination.entries.forEach { destination ->
            assertTrue(destination.label.isNotBlank())
            assertTrue("${destination.name} label is too long", destination.label.length <= 12)
        }
    }
}
