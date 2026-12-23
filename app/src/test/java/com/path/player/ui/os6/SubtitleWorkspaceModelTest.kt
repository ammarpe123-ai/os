package com.path.player.ui.os6

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleWorkspaceModelTest {

    @Test
    fun `an empty workspace offers no action and says so`() {
        val snapshot = SubtitleWorkspaceSnapshot()
        assertFalse(snapshot.hasSource)
        assertFalse(snapshot.canTranslate)
        assertFalse(snapshot.canAnalyze)
        assertFalse(snapshot.canExport)
        assertFalse(snapshot.canRecordRevision)
        assertFalse(snapshot.canUndoRepair)
        assertEquals(SubtitleSourceKind.NONE, snapshot.sourceKind)
        assertEquals("بدون زیرنویس", snapshot.statusText)
        SubtitleWorkspaceTab.entries.forEach { tab ->
            assertTrue(snapshot.tabHint(tab).isNotBlank())
        }
    }

    @Test
    fun `a stored transcript is the source and enables every section`() {
        val snapshot = SubtitleWorkspaceSnapshot(
            mediaUri = "content://video/1",
            cueCount = 12,
            transcriptAvailable = true
        )
        assertTrue(snapshot.hasSource)
        assertTrue(snapshot.canTranslate)
        assertTrue(snapshot.canAnalyze)
        assertTrue(snapshot.canExport)
        assertEquals(SubtitleSourceKind.TRANSCRIPT, snapshot.sourceKind)
        assertEquals("۱۲ دیالوگ", snapshot.statusText)
    }

    @Test
    fun `an attachment without a transcript is still a source`() {
        val snapshot = SubtitleWorkspaceSnapshot(
            mediaUri = "content://video/1",
            cueCount = 4,
            attachedFileName = "movie.srt"
        )
        assertTrue(snapshot.hasSource)
        assertEquals(SubtitleSourceKind.ATTACHED_FILE, snapshot.sourceKind)
    }

    @Test
    fun `a timing-shifted attachment cannot record a revision`() {
        val snapshot = SubtitleWorkspaceSnapshot(
            mediaUri = "content://video/1",
            cueCount = 4,
            attachedFileName = "movie.srt",
            attachmentTimingShifted = true
        )
        assertFalse(snapshot.canRecordRevision)
        val notice = SubtitleWorkspaceModel.revisionNotice(snapshot)
        assertNotNull(notice)
        assertTrue(notice!!.contains("جابه‌جایی زمانی"))
    }

    @Test
    fun `undo is only offered when a repair and a revision exist`() {
        val repair = SubtitleRepairState(SubtitleRepairKind.DEDUPLICATE, undone = false, versionId = "v1")
        assertFalse(SubtitleWorkspaceSnapshot(repair = repair, revisionCount = 0).canUndoRepair)
        assertTrue(SubtitleWorkspaceSnapshot(repair = repair, revisionCount = 1).canUndoRepair)
    }

    @Test
    fun `rejected cues are visible in the workspace status`() {
        val snapshot = SubtitleWorkspaceSnapshot(
            mediaUri = "content://video/1",
            cueCount = 10,
            transcriptAvailable = true,
            rejectedCueCount = 2
        )
        assertEquals("۲ دیالوگ ترجمه‌نشده", snapshot.statusText)
    }

    @Test
    fun `a revision-safe attachment has no blocking notice`() {
        val snapshot = SubtitleWorkspaceSnapshot(
            mediaUri = "content://video/1",
            cueCount = 4,
            attachedFileName = "movie.srt"
        )
        assertTrue(snapshot.canRecordRevision)
        assertNull(SubtitleWorkspaceModel.revisionNotice(snapshot))
    }

    @Test
    fun `repair state labels toggle honestly`() {
        val applied = SubtitleRepairState(SubtitleRepairKind.DEDUPLICATE, undone = false, versionId = "v1")
        assertEquals("واگرد آخرین اصلاح", applied.actionLabel)
        assertEquals("اصلاح اعمال شد", applied.statusLabel)
        val undone = applied.copy(undone = true, versionId = "v2")
        assertEquals("بازگرداندن اصلاح", undone.actionLabel)
        assertEquals("اصلاح واگرد شد", undone.statusLabel)
    }

    @Test
    fun `overlap repair is the only repair that changes timing`() {
        assertFalse(SubtitleRepairKind.DEDUPLICATE.changesTiming)
        assertTrue(SubtitleRepairKind.RESOLVE_OVERLAPS.changesTiming)
    }

    @Test
    fun `quality hint only promises undo when an attachment can record a revision`() {
        val transcriptOnly = SubtitleWorkspaceSnapshot(
            mediaUri = "content://video/1",
            cueCount = 5,
            transcriptAvailable = true
        )
        assertFalse(transcriptOnly.canRecordRevision)
        assertTrue(transcriptOnly.tabHint(SubtitleWorkspaceTab.QUALITY).contains("فایل متصل"))

        val attached = transcriptOnly.copy(attachedFileName = "movie.srt")
        assertTrue(attached.canRecordRevision)
        assertTrue(attached.tabHint(SubtitleWorkspaceTab.QUALITY).contains("قابل واگرد"))
    }

    @Test
    fun `tab order matches the Persian workflow`() {
        assertEquals(
            listOf("منبع", "ترجمه", "کیفیت", "خروجی"),
            SubtitleWorkspaceTab.entries.map { it.label }
        )
    }
}
