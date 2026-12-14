package com.path.player.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OsNavigationModelTest {
    @Test
    fun `phone navigation exposes three primary tabs plus overflow`() {
        assertEquals(3, OsNavigationModel.primaryDestinations.size)
        assertEquals(
            listOf(
                OsMainDestination.HOME,
                OsMainDestination.LIBRARY,
                OsMainDestination.STUDIO
            ),
            OsNavigationModel.primaryDestinations
        )
        assertEquals(
            listOf(
                OsMainDestination.FOLDERS,
                OsMainDestination.PLAYLISTS,
                OsMainDestination.SETTINGS
            ),
            OsNavigationModel.overflowDestinations
        )
    }

    @Test
    fun `every destination is reachable exactly once`() {
        val reachable = OsNavigationModel.primaryDestinations + OsNavigationModel.overflowDestinations

        assertEquals(OsMainDestination.entries.toSet(), reachable.toSet())
        assertEquals(OsMainDestination.entries.size, reachable.size)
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
    fun `labels stay short enough for a bottom bar`() {
        OsMainDestination.entries.forEach { destination ->
            assertTrue(destination.label.isNotBlank())
            assertTrue("${destination.name} label is too long", destination.label.length <= 12)
        }
    }
}
