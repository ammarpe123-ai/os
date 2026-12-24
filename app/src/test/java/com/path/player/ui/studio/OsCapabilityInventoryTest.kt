package com.path.player.ui.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OsCapabilityInventoryTest {

    @Test
    fun `every studio page has exactly one management home`() {
        val pages = OsCapabilityInventory.studioPages()
        val expected = StudioPage.entries.toSet() - StudioPage.HOME
        assertEquals(expected, pages.toSet())
        assertEquals("a page is reachable twice", expected.size, pages.size)
    }

    @Test
    fun `management capabilities point at a real studio page`() {
        OsCapabilityInventory.capabilities
            .filter { it.home == CapabilityHome.STUDIO_MANAGEMENT }
            .forEach { capability ->
                assertTrue("${capability.id} has no destination", capability.studioPage != null)
            }
    }

    @Test
    fun `in-player tools do not also live in the management hub`() {
        val inPlayer = OsCapabilityInventory.inPlayer()
        assertTrue(inPlayer.size >= 6)
        inPlayer.forEach { capability ->
            assertTrue("${capability.id} is duplicated in Studio", capability.studioPage == null)
        }
    }

    @Test
    fun `required playback tools are present in the player`() {
        val ids = OsCapabilityInventory.inPlayer().map { it.id }.toSet()
        listOf(
            "player.speed",
            "player.tracks",
            "player.subtitles",
            "player.audio",
            "player.sleep",
            "player.details",
            "player.chapters",
            "player.queue"
        ).forEach { required ->
            assertTrue("$required is missing from the player", required in ids)
        }
    }

    @Test
    fun `capability ids are unique`() {
        val ids = OsCapabilityInventory.capabilities.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `every capability has a non-blank title`() {
        OsCapabilityInventory.capabilities.forEach { capability ->
            assertTrue(capability.id, capability.title.isNotBlank())
        }
    }

    @Test
    fun `backup has a single home in studio management`() {
        val studioBackup = OsCapabilityInventory.capabilities.filter { it.id == "studio.backup" }
        assertEquals(1, studioBackup.size)
        assertEquals(CapabilityHome.STUDIO_MANAGEMENT, studioBackup.single().home)
        assertFalse(
            "backup must not also claim a Settings entry point",
            OsCapabilityInventory.capabilities.any {
                it.home == CapabilityHome.SETTINGS && it.id.contains("backup", ignoreCase = true)
            }
        )
    }
}
