package com.path.player.os4

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cross-phase integration guard for OS 6.0.
 *
 * Every delivered slice must stay represented in the single truthful capability catalog with a
 * runnable status (or an explicit blocker) and evidence that names the real module. This test does
 * not execute the features; it only stops the catalog from silently drifting away from the code the
 * application actually wires, which is the main integration risk after several independent phases.
 */
class OsFeatureCatalogIntegrationTest {

    @Test
    fun `os6 delivered slices are represented in the catalog`() {
        val required = mapOf(
            "library.series" to "SeriesModel.kt",
            "subtitles.workspace" to "SubtitleWorkspaceScreen.kt",
            "ux.prism.identity" to "OsIdentity.kt",
            "assistant.library.intelligence" to "MediaIntelligence.kt",
            "search.cue.fulltext" to "CueFullTextIndex.kt",
            "assistant.summary.grounded" to "SummaryGrounding.kt",
            "playback.chapters.edit" to "ChapterEditing.kt"
        )
        required.forEach { (id, evidence) ->
            val feature = OsFeatureCatalog.find(id)
            assertNotNull("missing catalog entry: $id", feature)
            assertTrue("$id evidence must cite $evidence", feature!!.evidence.contains(evidence))
            assertTrue(
                "$id must be runnable or explicitly blocked",
                feature.status.isRunnable || !feature.blocker.isNullOrBlank()
            )
        }
    }

    @Test
    fun `newly catalogued slices are implemented and runnable`() {
        listOf("library.series", "subtitles.workspace", "ux.prism.identity").forEach { id ->
            val feature = OsFeatureCatalog.find(id)!!
            assertEquals("$id status", OsFeatureStatus.IMPLEMENTED, feature.status)
            assertTrue("$id must be runnable", feature.status.isRunnable)
        }
    }

    @Test
    fun `unavailable and planned features always state a blocker`() {
        OsFeatureCatalog.features
            .filter { !it.status.isRunnable }
            .forEach { feature ->
                assertFalse("${feature.id} needs a blocker", feature.blocker.isNullOrBlank())
            }
    }

    @Test
    fun `every capability id is unique and evidenced`() {
        val ids = OsFeatureCatalog.features.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        OsFeatureCatalog.features.forEach { feature ->
            assertTrue("${feature.id} evidence", feature.evidence.isNotBlank())
        }
    }
}
