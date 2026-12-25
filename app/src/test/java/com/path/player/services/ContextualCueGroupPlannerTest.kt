package com.path.player.services

import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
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

    @Test
    fun `a comma is not a terminal mark`() {
        assertTrue(ContextualCueGroupPlanner.isContinuation("سلام،", "به تو"))
    }

    @Test
    fun `a cue exactly at the fragment limit still continues`() {
        val limit = "ا".repeat(ContextualCueGroupPlanner.MAX_FRAGMENT_CHARACTERS)
        assertEquals(
            listOf(listOf(0, 1)),
            ContextualCueGroupPlanner.plan(listOf(cue(0, limit), cue(1_000, "ادامه")))
        )
    }

    @Test
    fun `a speaker-like prefix with lowercase letters does not split`() {
        assertEquals(
            listOf(listOf(0, 1)),
            ContextualCueGroupPlanner.plan(listOf(cue(0, "سلام به"), cue(1_000, "Ali: خوبی")))
        )
    }

    @Test
    fun `a colon past the label window is not a speaker label`() {
        assertTrue(ContextualCueGroupPlanner.isContinuation("کوتاه", "A".repeat(30) + ": متن"))
    }

    @Test
    fun `a bracketed sound cue starts a new group`() {
        assertEquals(
            listOf(listOf(0), listOf(1)),
            ContextualCueGroupPlanner.plan(listOf(cue(0, "سلام به تو"), cue(1_000, "[door slams]")))
        )
    }

    @Test
    fun `the character budget bounds a group`() {
        val text = "ا".repeat(20)
        assertEquals(
            listOf(listOf(0, 1), listOf(2)),
            ContextualCueGroupPlanner.plan(
                listOf(cue(0, text), cue(1_000, text), cue(2_000, text)),
                maxCharacters = 45
            )
        )
    }

    @Test
    fun `a cue cap below one is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            ContextualCueGroupPlanner.plan(listOf(cue(0, "یک")), maxCues = 0)
        }
    }

    @Test
    fun `a non-positive character budget is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            ContextualCueGroupPlanner.plan(listOf(cue(0, "یک")), maxCharacters = 0)
        }
    }

    @Test
    fun `no cues means no groups`() {
        assertTrue(ContextualCueGroupPlanner.plan(emptyList()).isEmpty())
    }

    @Test
    fun `every cue appears exactly once and in order`() {
        val corpus = listOf(
            cue(0, "سلام به"),
            cue(1_000, "تو خوبی."),
            cue(2_000, "چطوری"),
            cue(3_000, "خوبم"),
            cue(4_000, "ALI: برو"),
            cue(5_000, "[صدای در]"),
            cue(6_000, "تمام")
        )
        assertEquals(corpus.indices.toList(), ContextualCueGroupPlanner.plan(corpus, maxCues = 2).flatten())
    }

    @Test
    fun `an empty neighbour is never a continuation`() {
        assertFalse(ContextualCueGroupPlanner.isContinuation("", "بعدی"))
        assertFalse(ContextualCueGroupPlanner.isContinuation("قبلی", "   "))
    }

    @Test
    fun `no source cues means no split`() {
        assertNull(ContextualCueAssembler.split("متن", emptyList(), "fa"))
    }

    @Test
    fun `a blank translation is refused`() {
        assertNull(ContextualCueAssembler.split("   ", listOf(cue(0, "سلام"), cue(1_000, "خوبی")), "fa"))
    }

    @Test
    fun `three clauses split across three cues`() {
        val parts = ContextualCueAssembler.split(
            "یک. دو. سه.",
            listOf(cue(0, "one"), cue(1_000, "two"), cue(2_000, "three")),
            "fa"
        )
        assertEquals(3, parts?.size)
    }

    @Test
    fun `untranslated latin phrases are refused for a persian target`() {
        assertNull(
            ContextualCueAssembler.split(
                "hello dear friend. how are you.",
                listOf(cue(0, "سلام دوست من"), cue(1_000, "چطوری")),
                "fa"
            )
        )
    }

    @Test
    fun `parts keep the source order`() {
        val parts = ContextualCueAssembler.split(
            "اول. دوم.",
            listOf(cue(0, "first"), cue(1_000, "second")),
            "fa"
        )
        assertEquals("اول.", parts?.first())
        assertEquals("دوم.", parts?.last())
    }
}
