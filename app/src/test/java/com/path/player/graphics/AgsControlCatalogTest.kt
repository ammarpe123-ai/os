package com.path.player.graphics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgsControlCatalogTest {

    @Test
    fun `applied controls are interactive and map to a real profile field`() {
        val applied = AgsControlCatalog.applied
        assertTrue(applied.isNotEmpty())
        applied.forEach { entry ->
            assertTrue("${entry.id} must be interactive", entry.status.interactive)
            assertNotNull("${entry.id} must map to a profile field", entry.field)
        }
    }

    @Test
    fun `informational controls are never interactive and never fake a field`() {
        val info = AgsControlCatalog.informational
        assertTrue(info.isNotEmpty())
        info.forEach { entry ->
            assertFalse("${entry.id} must not be interactive", entry.status.interactive)
            assertNull("${entry.id} must not map to a field", entry.field)
        }
    }

    @Test
    fun `control ids are unique`() {
        val ids = AgsControlCatalog.entries.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `every control has a non-blank title and reason`() {
        AgsControlCatalog.entries.forEach { entry ->
            assertTrue(entry.title.isNotBlank())
            assertTrue(entry.detail.isNotBlank())
        }
    }

    @Test
    fun `the five interface effects are present as applied controls`() {
        val fields = AgsControlCatalog.applied.mapNotNull { it.field }.toSet()
        assertEquals(AgsProfileField.entries.toSet(), fields)
    }

    @Test
    fun `video fit is listed as player-owned and never as an AGS control`() {
        val videoFit = AgsControlCatalog.entries.single { it.id == "video_fit" }
        assertEquals(AgsControlStatus.PLAYER_OWNED, videoFit.status)
        assertNull("AGS must not map video fit to a profile field", videoFit.field)
        assertFalse(videoFit.status.interactive)
        assertFalse(videoFit in AgsControlCatalog.applied)
        assertFalse(videoFit in AgsControlCatalog.informational)
        assertEquals(listOf(videoFit), AgsControlCatalog.playerOwned)
        // No profile field may describe a video property.
        assertTrue(AgsProfileField.entries.none { it.name.contains("VIDEO") })
    }

    @Test
    fun `unavailable rendering effects are listed as not applied`() {
        val ids = AgsControlCatalog.informational.map { it.id }.toSet()
        assertTrue(ids.containsAll(setOf("anti_aliasing", "shaders", "blur", "color")))
    }

    @Test
    fun `status labels are non-blank and only applied is interactive`() {
        AgsControlStatus.entries.forEach { assertTrue(it.label.isNotBlank()) }
        assertEquals(1, AgsControlStatus.entries.count { it.interactive })
        assertTrue(AgsControlStatus.APPLIED.interactive)
    }
}
