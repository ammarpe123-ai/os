package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SubtitleRepairRevisionsTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private class MemoryIndex : SubtitleAttachmentIndex {
        var records: Map<String, SubtitleAttachmentRecord> = emptyMap()
        override fun load(): Map<String, SubtitleAttachmentRecord> = records
        override fun save(records: Map<String, SubtitleAttachmentRecord>): Boolean {
            this.records = records.toMap()
            return true
        }
    }

    private val mediaUri = "file:///tmp/repaired.mp4"

    private val originalSrt = """
        1
        00:00:00,000 --> 00:00:02,000
        همان جمله

        2
        00:00:01,500 --> 00:00:04,000
        همان جمله

        3
        00:00:05,000 --> 00:00:07,000
        جملهٔ دیگر
    """.trimIndent() + "\n"

    private fun store(index: MemoryIndex = MemoryIndex()) =
        SubtitleAttachmentStore(temporaryFolder.root, index)

    private fun parse(text: String): List<SubtitleCue> =
        SubtitleDocumentParser.parse(text, SubtitleFormat.SRT).cues

    private fun timing(cues: List<SubtitleCue>) = cues.map { Triple(it.startMs, it.endMs, it.text) }

    @Test
    fun `a repair is recorded and undo restores the exact prior file`() {
        val index = MemoryIndex()
        val store = store(index)
        store.saveBytes(
            mediaUri = mediaUri,
            bytes = originalSrt.toByteArray(Charsets.UTF_8),
            extension = "srt",
            mimeType = "application/x-subrip",
            format = SubtitleFormat.SRT
        )
        val prior = parse(originalSrt)
        val repaired = SubtitleQualityFixer.removeDuplicateCues(prior).cues
        assertEquals(2, repaired.size)

        val revision = SubtitleRepairRevisions.commit(store, mediaUri, prior, repaired)
        assertNotNull(revision)
        val current = store.load(mediaUri)!!
        assertEquals(timing(repaired), timing(parse(current.file.readText())))

        val restored = SubtitleRepairRevisions.restoreLatest(store, mediaUri)
        assertNotNull(restored)
        val restoredCues = restored!!.cues
        assertEquals(timing(prior), timing(restoredCues))
        // The restored file is byte-for-byte the prior revision, not a reserialization.
        assertEquals(originalSrt, store.load(mediaUri)!!.file.readText())
    }

    @Test
    fun `undo is repeatable and toggles back to the repaired revision`() {
        val store = store()
        store.saveBytes(
            mediaUri = mediaUri,
            bytes = originalSrt.toByteArray(Charsets.UTF_8),
            extension = "srt",
            mimeType = "application/x-subrip",
            format = SubtitleFormat.SRT
        )
        val prior = parse(originalSrt)
        val repaired = SubtitleQualityFixer.removeDuplicateCues(prior).cues
        SubtitleRepairRevisions.commit(store, mediaUri, prior, repaired)

        val firstUndo = SubtitleRepairRevisions.restoreLatest(store, mediaUri)!!
        assertEquals(timing(prior), timing(firstUndo.cues))
        assertNotNull(firstUndo.replacedByVersionId)

        val secondUndo = SubtitleRepairRevisions.restoreLatest(store, mediaUri)!!
        assertEquals(timing(repaired), timing(secondUndo.cues))
    }

    @Test
    fun `a different attachment is never overwritten by a transcript repair`() {
        val store = store()
        store.saveBytes(
            mediaUri = mediaUri,
            bytes = originalSrt.toByteArray(Charsets.UTF_8),
            extension = "srt",
            mimeType = "application/x-subrip",
            format = SubtitleFormat.SRT
        )
        val before = store.load(mediaUri)!!.file.readText()
        val otherTranscript = parse(originalSrt).map { it.copy(text = "${it.text} ویرایش") }
        val repaired = SubtitleQualityFixer.removeDuplicateCues(otherTranscript).cues

        assertNull(SubtitleRepairRevisions.commit(store, mediaUri, otherTranscript, repaired))
        assertEquals(before, store.load(mediaUri)!!.file.readText())
        assertTrue(store.versions(mediaUri).isEmpty())
    }

    @Test
    fun `dedupe never changes the timing of surviving cues`() {
        val prior = parse(originalSrt)
        val repaired = SubtitleQualityFixer.removeDuplicateCues(prior).cues
        val originalTiming = prior.map { it.startMs to it.endMs }
        val repairedTiming = repaired.map { it.startMs to it.endMs }
        assertEquals(listOf(originalTiming[0], originalTiming[2]), repairedTiming)
    }

    @Test
    fun `no attachment means no revision and no undo`() {
        val store = store()
        val cues = listOf(SubtitleCue(0, 1_000, "یک"))
        assertNull(SubtitleRepairRevisions.commit(store, mediaUri, cues, cues))
        assertNull(SubtitleRepairRevisions.restoreLatest(store, mediaUri))
        assertTrue(!SubtitleRepairRevisions.canRecord(store, mediaUri))
    }

    @Test
    fun `a timing-shifted attachment is never rewritten by a repair`() {
        val store = store()
        store.saveBytes(
            mediaUri = mediaUri,
            bytes = originalSrt.toByteArray(Charsets.UTF_8),
            extension = "srt",
            mimeType = "application/x-subrip",
            format = SubtitleFormat.SRT
        )
        store.applyTimingOffset(
            mediaUri = mediaUri,
            offsetMs = 1_000L,
            fallbackBytes = null,
            fallbackExtension = "srt",
            fallbackMimeType = "application/x-subrip",
            fallbackFormat = SubtitleFormat.SRT
        )
        val before = store.load(mediaUri)!!
        val prior = parse(originalSrt)
        val repaired = SubtitleQualityFixer.removeDuplicateCues(prior).cues

        assertNull(SubtitleRepairRevisions.commit(store, mediaUri, prior, repaired))
        val after = store.load(mediaUri)!!
        assertEquals(before.file.readText(), after.file.readText())
        assertEquals(before.appliedOffsetMs, after.appliedOffsetMs)
        assertTrue(!SubtitleRepairRevisions.canRecord(store, mediaUri))
    }
}
