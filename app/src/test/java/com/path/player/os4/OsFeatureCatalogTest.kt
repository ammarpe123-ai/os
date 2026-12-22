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
    fun `whisper is blocked while frame understanding is a real on-device partial`() {
        assertFalse(OsFeatureCatalog.find("subtitles.whisper")!!.status.isRunnable)
        assertFalse(OsFeatureCatalog.find("subtitles.whisper")!!.blocker.isNullOrBlank())
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("assistant.frames")!!.status)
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
    fun `advanced engine entries reflect real implementations`() {
        // ML Kit runs offline after the model download, but its quality is not benchmarked on a
        // device in this environment and no alternative neural engine ships. Claiming
        // "implemented" would overstate it.
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("subtitles.translation")!!.status)
        assertEquals(OsFeatureStatus.IMPLEMENTED, OsFeatureCatalog.find("subtitles.translation.glossary")!!.status)
        assertEquals(OsFeatureStatus.UNAVAILABLE, OsFeatureCatalog.find("subtitles.translation.local.neural")!!.status)
        assertFalse(OsFeatureCatalog.find("subtitles.translation.local.neural")!!.blocker.isNullOrBlank())
        assertEquals(OsFeatureStatus.IMPLEMENTED, OsFeatureCatalog.find("subtitles.translation.bilingual")!!.status)
        assertEquals(OsFeatureStatus.IMPLEMENTED, OsFeatureCatalog.find("playback.dialogue.search")!!.status)
        assertEquals(OsFeatureStatus.IMPLEMENTED, OsFeatureCatalog.find("playback.queue.repeat")!!.status)
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("subtitles.diarization")!!.status)
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("playback.hdr")!!.status)
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("ecosystem.second.device")!!.status)
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("ecosystem.plugins")!!.status)
        assertEquals(OsFeatureStatus.UNAVAILABLE, OsFeatureCatalog.find("search.embedding")!!.status)
        assertFalse(OsFeatureCatalog.find("search.embedding")!!.blocker.isNullOrBlank())
        assertEquals(OsFeatureStatus.IMPLEMENTED, OsFeatureCatalog.find("assistant.semantic.search")!!.status)
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("vision.vqa")!!.status)
        assertEquals(OsFeatureStatus.IMPLEMENTED, OsFeatureCatalog.find("asr.offline.vosk")!!.status)
    }

    @Test
    fun `new subtitle intelligence and export entries are truthful`() {
        assertEquals(OsFeatureStatus.IMPLEMENTED, OsFeatureCatalog.find("subtitles.quality")!!.status)
        assertEquals(OsFeatureStatus.IMPLEMENTED, OsFeatureCatalog.find("subtitles.glossary")!!.status)
        assertEquals(OsFeatureStatus.IMPLEMENTED, OsFeatureCatalog.find("subtitles.merge")!!.status)
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("subtitles.speaker.turns")!!.status)
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("studio.export.trim")!!.status)
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("studio.export.conversion")!!.status)
        assertTrue(OsFeatureCatalog.find("studio.export.conversion")!!.status.isRunnable)
        assertEquals(OsFeatureStatus.PARTIAL, OsFeatureCatalog.find("ecosystem.tv")!!.status)
    }
}
