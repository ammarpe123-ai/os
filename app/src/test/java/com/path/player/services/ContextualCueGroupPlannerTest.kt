package com.path.player.services

import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextualCueGroupPlannerTest {

    private fun cue(start: Long, text: String) = SubtitleCue(start, start + 1_000, text)

    @Test
    fun `short sentence fragments are grouped with bounded context`() {
        val groups = ContextualCueGroupPlanner.plan(
            listOf(
                cue(0, "I wanted to tell you"),
                cue(1_000, "that the meeting moved"),
                cue(2_000, "to Monday."),
                cue(3_000, "Next sentence.")
            )
        )
        assertEquals(listOf(listOf(0, 1, 2), listOf(3)), groups)
    }

    @Test
    fun `a completed sentence is never joined to the next cue`() {
        val groups = ContextualCueGroupPlanner.plan(
            listOf(cue(0, "This is complete."), cue(1_000, "and this is new"))
        )
        assertEquals(listOf(listOf(0), listOf(1)), groups)
    }

    @Test
    fun `a long line without punctuation is not treated as a fragment`() {
        val long = "this line is already a complete subtitle line without punctuation"
        val groups = ContextualCueGroupPlanner.plan(listOf(cue(0, long), cue(1_000, "next")))
        assertEquals(listOf(listOf(0), listOf(1)), groups)
    }

    @Test
    fun `dialogue dash and speaker label start a new group`() {
        val groups = ContextualCueGroupPlanner.plan(
            listOf(
                cue(0, "I was saying"),
                cue(1_000, "- stop right there"),
                cue(2_000, "ALI: we leave now")
            )
        )
        assertEquals(listOf(listOf(0), listOf(1), listOf(2)), groups)
    }

    @Test
    fun `grouping obeys the cue cap`() {
        val groups = ContextualCueGroupPlanner.plan(
            listOf(
                cue(0, "one"),
                cue(1_000, "two"),
                cue(2_000, "three"),
                cue(3_000, "four")
            ),
            maxCues = 2
        )
        assertEquals(listOf(listOf(0, 1), listOf(2, 3)), groups)
    }

    @Test
    fun `assembler refuses a split that duplicates a part`() {
        val sources = listOf(cue(0, "Hello"), cue(1_000, "Hello"))
        assertNull(ContextualCueAssembler.split("سلام سلام", sources, "fa"))
    }

    @Test
    fun `assembler keeps every part when the split is faithful`() {
        val sources = listOf(cue(0, "I wanted to tell you"), cue(1_000, "the meeting moved."))
        val parts = ContextualCueAssembler.split(
            "می‌خواستم بگویم که جلسه منتقل شد.",
            sources,
            "fa"
        )
        assertTrue(parts != null)
        assertEquals(2, parts!!.size)
        assertTrue(parts.all { it.isNotBlank() })
    }

    @Test
    fun `single cue context is returned unchanged`() {
        val parts = ContextualCueAssembler.split("سلام", listOf(cue(0, "hello")), "fa")
        assertEquals(listOf("سلام"), parts)
    }

    @Test
    fun `latin uppercase after a full fragment is treated as a new sentence`() {
        assertFalse(ContextualCueGroupPlanner.isContinuation("I was about to say", "Then we left."))
        assertTrue(ContextualCueGroupPlanner.isContinuation("I was", "about to leave"))
    }
}
