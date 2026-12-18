package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleQualityTest {

    @Test
    fun `clean cues score high and report no errors`() {
        val cues = listOf(
            SubtitleCue(0, 2_000, "سلام، به این فیلم خوش آمدید."),
            SubtitleCue(2_200, 4_500, "امروز درباره کهکشان صحبت می‌کنیم."),
            SubtitleCue(4_700, 7_000, "اول یک نگاه کلی داریم.")
        )
        val report = SubtitleQuality.analyze(cues)
        assertEquals(3, report.cueCount)
        assertEquals(0, report.errorCount)
        assertEquals(100, report.readabilityScore)
        assertEquals(0, report.count(SubtitleIssueKind.TOO_FAST))
    }

    @Test
    fun `overlapping cue is an error`() {
        val cues = listOf(
            SubtitleCue(0, 3_000, "خط اول"),
            SubtitleCue(2_500, 5_000, "خط دوم")
        )
        val report = SubtitleQuality.analyze(cues)
        assertEquals(1, report.count(SubtitleIssueKind.OVERLAP))
        assertTrue(report.errorCount >= 1)
    }

    @Test
    fun `a short cue nested inside a long cue still reports overlap`() {
        val cues = listOf(
            SubtitleCue(0, 5_000, "خط طولانی"),
            SubtitleCue(4_000, 4_500, "خط کوتاه"),
            SubtitleCue(5_100, 6_000, "خط بعدی")
        )
        val report = SubtitleQuality.analyze(cues)
        assertEquals(1, report.count(SubtitleIssueKind.OVERLAP))
        assertEquals(1, report.errorCount)
    }

    @Test
    fun `fast cue exceeds characters per second`() {
        val text = "این یک جملهٔ بسیار طولانی برای آزمون سرعت خواندن است"
        val cue = SubtitleCue(0, 800, text)
        val report = SubtitleQuality.analyze(listOf(cue))
        assertEquals(1, report.count(SubtitleIssueKind.TOO_FAST))
        assertTrue(SubtitleQuality.charactersPerSecond(cue) > SubtitleQuality.MAX_CHARACTERS_PER_SECOND)
    }

    @Test
    fun `long line and too many lines are flagged`() {
        val longLine = "ا".repeat(SubtitleQuality.MAX_LINE_CHARACTERS + 5)
        val cues = listOf(
            SubtitleCue(0, 3_000, longLine),
            SubtitleCue(3_100, 6_000, "یک\nدو\nسه")
        )
        val report = SubtitleQuality.analyze(cues)
        assertEquals(1, report.count(SubtitleIssueKind.LINE_TOO_LONG))
        assertEquals(1, report.count(SubtitleIssueKind.TOO_MANY_LINES))
    }

    @Test
    fun `duplicate consecutive text is flagged`() {
        val cues = listOf(
            SubtitleCue(0, 2_000, "همان جمله"),
            SubtitleCue(2_100, 4_000, "همان جمله")
        )
        val report = SubtitleQuality.analyze(cues)
        assertEquals(1, report.count(SubtitleIssueKind.DUPLICATE_TEXT))
    }

    @Test
    fun `speech duration does not double count overlaps`() {
        val cues = listOf(
            SubtitleCue(0, 3_000, "اول"),
            SubtitleCue(2_000, 5_000, "دوم")
        )
        val report = SubtitleQuality.analyze(cues)
        assertEquals(5_000L, report.speechDurationMs)
    }

    @Test
    fun `capped issue list still reports exact counts`() {
        val cues = (0 until SubtitleQuality.MAX_ISSUES + 100).map { index ->
            val start = index * 1_000L
            SubtitleCue(start, start + 800L, "")
        }
        val report = SubtitleQuality.analyze(cues)
        assertEquals(cues.size, report.count(SubtitleIssueKind.EMPTY_TEXT))
        assertEquals(report.issueCounts.values.sum(), report.totalIssueCount)
        assertTrue(report.totalIssueCount > SubtitleQuality.MAX_ISSUES)
        assertTrue(report.truncated)
        assertTrue(report.issues.size <= SubtitleQuality.MAX_ISSUES)
    }

    @Test
    fun `empty input is a perfect empty report`() {
        val report = SubtitleQuality.analyze(emptyList())
        assertEquals(0, report.cueCount)
        assertEquals(100, report.readabilityScore)
        assertTrue(report.issues.isEmpty())
    }

    @Test
    fun `direction marks are not counted as visible characters`() {
        assertEquals(3, SubtitleQuality.visibleCharacterCount("\u200Fاب پ\u200E"))
    }
}
