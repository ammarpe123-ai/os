package com.path.player.feature.player

import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Chapter edits may only rename and split at real cue boundaries, must keep cue timing untouched
 * and must stay deterministic. Authored in Phase 4; execution is deferred with the rest of the
 * OS 6.0 suite by the user's decision.
 */
class ChapterEditingTest {

    private fun cue(startMs: Long, endMs: Long, text: String) = SubtitleCue(startMs, endMs, text)

    private fun cues() = listOf(
        cue(0L, 2_000L, "شروع"),
        cue(2_500L, 4_000L, "ادامه"),
        cue(40_000L, 42_000L, "فصل دوم"),
        cue(42_500L, 44_000L, "پایان")
    )

    private fun plan() = ChapterEditor.fromCues(cues())

    private fun edited(result: ChapterEditResult): ChapterPlan =
        (result as ChapterEditResult.Edited).plan

    @Test
    fun `long pauses split chapters at the first cue of each pause`() {
        val plan = plan()
        assertEquals(2, plan.chapters.size)
        assertEquals(0, plan.chapters[0].firstCueIndex)
        assertEquals(1, plan.chapters[0].lastCueIndex)
        assertEquals(0L, plan.chapters[0].startMs)
        assertEquals(4_000L, plan.chapters[0].endMs)
        assertEquals(2, plan.chapters[1].firstCueIndex)
        assertEquals(40_000L, plan.chapters[1].startMs)
        assertEquals(44_000L, plan.chapters[1].endMs)
    }

    @Test
    fun `chapters cover every cue contiguously in transcript order`() {
        val plan = plan()
        assertEquals(0, plan.chapters.first().firstCueIndex)
        assertEquals(plan.cueCount - 1, plan.chapters.last().lastCueIndex)
        assertTrue(plan.chapters.zipWithNext().all { (left, right) -> left.lastCueIndex + 1 == right.firstCueIndex })
        assertTrue(plan.chapters.all { it.startMs == plan.cueStarts[it.firstCueIndex] })
    }

    @Test
    fun `empty transcript produces an empty plan`() {
        val plan = ChapterEditor.fromCues(emptyList())
        assertTrue(plan.isEmpty)
        assertEquals(0, plan.cueCount)
        assertTrue(plan.toTimeline(0L).markers.isEmpty())
    }

    @Test
    fun `rename keeps cue timing untouched`() {
        val before = plan()
        val renamed = edited(ChapterEditor.rename(before, 0, "  مقدمه  "))

        assertEquals("مقدمه", renamed.chapters[0].title)
        assertEquals(before.chapters[0].startMs, renamed.chapters[0].startMs)
        assertEquals(before.chapters[0].endMs, renamed.chapters[0].endMs)
        assertEquals(before.cueStarts, renamed.cueStarts)
        assertEquals(before.cueEnds, renamed.cueEnds)
    }

    @Test
    fun `blank and over-long titles are rejected`() {
        val plan = plan()
        assertEquals(
            ChapterEditIssue.BLANK_TITLE,
            (ChapterEditor.rename(plan, 0, "   ") as ChapterEditResult.Rejected).issue
        )
        assertEquals(
            ChapterEditIssue.TITLE_TOO_LONG,
            (ChapterEditor.rename(plan, 0, "ن".repeat(ChapterEditor.MAX_TITLE_LENGTH + 1)) as ChapterEditResult.Rejected).issue
        )
        assertEquals(
            ChapterEditIssue.UNKNOWN_CHAPTER,
            (ChapterEditor.rename(plan, 9, "x") as ChapterEditResult.Rejected).issue
        )
    }

    @Test
    fun `split at a cue boundary inside the chapter keeps timing and ranges`() {
        val source = cues()
        val plan = plan()
        val split = edited(ChapterEditor.split(plan, source, 1, 3))

        assertEquals(3, split.chapters.size)
        assertEquals(2, split.chapters[1].firstCueIndex)
        assertEquals(2, split.chapters[1].lastCueIndex)
        assertEquals(40_000L, split.chapters[1].startMs)
        assertEquals(42_000L, split.chapters[1].endMs)
        assertEquals(3, split.chapters[2].firstCueIndex)
        assertEquals(42_500L, split.chapters[2].startMs)
        assertEquals(44_000L, split.chapters[2].endMs)
        assertEquals("پایان", split.chapters[2].title)
        assertEquals(plan.cueStarts, split.cueStarts)
        assertEquals(plan.cueEnds, split.cueEnds)
    }

    @Test
    fun `split at the chapter start or outside the chapter is rejected`() {
        val source = cues()
        val plan = plan()
        assertEquals(
            ChapterEditIssue.EMPTY_CHAPTER,
            (ChapterEditor.split(plan, source, 0, 0) as ChapterEditResult.Rejected).issue
        )
        assertEquals(
            ChapterEditIssue.OUT_OF_RANGE,
            (ChapterEditor.split(plan, source, 0, 2) as ChapterEditResult.Rejected).issue
        )
        assertEquals(
            ChapterEditIssue.OUT_OF_RANGE,
            (ChapterEditor.split(plan, source, 0, 99) as ChapterEditResult.Rejected).issue
        )
        assertEquals(
            ChapterEditIssue.UNKNOWN_CHAPTER,
            (ChapterEditor.split(plan, source, 7, 1) as ChapterEditResult.Rejected).issue
        )
    }

    @Test
    fun `split refuses a stale or mismatched transcript`() {
        val plan = plan()
        val changed = cues().toMutableList().also { it[1] = cue(2_500L, 5_000L, "ادامه") }
        assertEquals(
            ChapterEditIssue.STALE_SOURCE,
            (ChapterEditor.split(plan, changed, 0, 1) as ChapterEditResult.Rejected).issue
        )
    }

    @Test
    fun `split refuses duplicate cue starts that would not advance the timeline`() {
        val source = listOf(cue(0L, 1_000L, "یک"), cue(0L, 2_000L, "دو"), cue(30_000L, 31_000L, "سه"))
        val plan = ChapterEditor.fromCues(source)
        assertEquals(
            ChapterEditIssue.NOT_A_CUE_BOUNDARY,
            (ChapterEditor.split(plan, source, 0, 1) as ChapterEditResult.Rejected).issue
        )
    }

    @Test
    fun `split boundaries only lists real cue boundaries inside the chapter`() {
        val plan = plan()
        assertEquals(listOf(1), ChapterEditor.splitBoundaries(plan, 0))
        assertEquals(listOf(3), ChapterEditor.splitBoundaries(plan, 1))
        assertTrue(ChapterEditor.splitBoundaries(plan, 5).isEmpty())
    }

    @Test
    fun `rename is deterministic and repeated rename of the same plan is stable`() {
        val plan = plan()
        val first = edited(ChapterEditor.rename(plan, 1, "میانی"))
        val second = edited(ChapterEditor.rename(plan, 1, "میانی"))
        assertEquals(first, second)
        assertEquals("میانی", first.chapters[1].title)
    }

    @Test
    fun `timeline markers follow the edited plan and never exceed duration`() {
        val split = edited(ChapterEditor.split(plan(), cues(), 1, 3))
        val timeline = split.toTimeline(durationMs = 45_000L, resumeMs = 10_000L)

        assertEquals(3, timeline.markers.size)
        assertEquals(listOf(0L, 40_000L, 42_500L), timeline.markers.map { it.positionMs })
        assertEquals(10_000L, timeline.resumeMs)
        assertFalse(timeline.markers.any { it.positionMs > timeline.durationMs })
    }
}
