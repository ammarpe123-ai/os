package com.path.player.os4

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OsFeatureCatalogTest {

    @Test
    fun `feature ids are unique`() {
        val ids = OsFeatureCatalog.features.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `every non-runnable feature states a blocker`() {
        OsFeatureCatalog.features
            .filterNot { it.status.isRunnable }
            .forEach { feature ->
                assertFalse("missing blocker for ${feature.id}", feature.blocker.isNullOrBlank())
            }
    }

    @Test
    fun `every pillar has at least one feature`() {
        OsFeaturePillar.entries.forEach { pillar ->
            assertTrue("pillar ${pillar.name}", OsFeatureCatalog.byPillar(pillar).isNotEmpty())
        }
    }

    @Test
    fun `status counts add up to the catalog size`() {
        val total = OsFeatureStatus.entries.sumOf { OsFeatureCatalog.count(it) }
        assertEquals(OsFeatureCatalog.features.size, total)
    }

    @Test
    fun `vault and experience modes are reported as implemented`() {
        val vault = OsFeatureCatalog.find("security.vault")
        assertNotNull(vault)
        assertEquals(OsFeatureStatus.IMPLEMENTED, vault!!.status)

        val modes = OsFeatureCatalog.find("ux.experience.modes")
        assertNotNull(modes)
        assertEquals(OsFeatureStatus.IMPLEMENTED, modes!!.status)
    }

    @Test
    fun `whisper and frame understanding are not claimed as runnable`() {
        assertFalse(OsFeatureCatalog.find("subtitles.whisper")!!.status.isRunnable)
        assertFalse(OsFeatureCatalog.find("assistant.frames")!!.status.isRunnable)
    }

    @Test
    fun `app lock is partial with a device blocker and smart timeline is implemented`() {
        val lock = OsFeatureCatalog.find("security.app.lock")
        assertNotNull(lock)
        assertEquals(OsFeatureStatus.PARTIAL, lock!!.status)
        assertFalse(lock.blocker.isNullOrBlank())

        val timeline = OsFeatureCatalog.find("playback.smart.timeline")
        assertNotNull(timeline)
        assertEquals(OsFeatureStatus.IMPLEMENTED, timeline!!.status)
    }

    @Test
    fun `new subtitle intelligence and export entries are truthful`() {
        assertEquals(OsFeatureStatus.IMPLEMENTED, OsFeatureCatalog.find("subtitles.quality")!!.status)
        assertEquals(OsFeatureStatus.IMPLEMENTED, OsFeatureCatalog.find("subtitles.glossary")!!.status)
        assertEquals(OsFeatureStatus.IMPLEMENTED, OsFeatureCatalog.find("subtitles.merge")!!.status)
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("subtitles.speaker.turns")!!.status)
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("studio.export.trim")!!.status)
        assertFalse(OsFeatureCatalog.find("studio.export.conversion")!!.status.isRunnable)
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("ecosystem.tv")!!.status)
    }
}
