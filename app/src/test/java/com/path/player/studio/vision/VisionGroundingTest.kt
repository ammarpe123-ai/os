package com.path.player.studio.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisionGroundingTest {

    private fun frame(timestampMs: Long, vararg labels: String, text: String = "") =
        FrameAnnotation(timestampMs, labels.map { VisionLabel(it, 0.9f) }, text)

    @Test
    fun `answers cite the frame that contains the requested label`() {
        val frames = listOf(
            frame(1_000L, "Tree", "Grass"),
            frame(5_000L, "Car", "Road")
        )
        val answer = VisionGrounding.answer("is there a car in the scene", frames)
        assertTrue(answer.matched)
        assertEquals(listOf(5_000L), answer.usedFrameTimestampsMs)
        assertTrue(answer.answerText.contains("Car"))
    }

    @Test
    fun `matches persian labels with a persian question`() {
        val frames = listOf(frame(4_000L, "ماشین", "جاده"))
        val answer = VisionGrounding.answer("ماشین", frames)
        assertTrue(answer.matched)
        assertEquals(listOf(4_000L), answer.usedFrameTimestampsMs)
    }

    @Test
    fun `reports honestly when no inspected frame matches`() {
        val frames = listOf(frame(1_000L, "Tree"), frame(5_000L, "Grass"))
        val answer = VisionGrounding.answer("ساختمان بلند", frames)
        assertFalse(answer.matched)
        assertTrue(answer.usedFrameTimestampsMs.isEmpty())
        assertTrue(answer.answerText.contains("پیدا نشد"))
    }

    @Test
    fun `only inspected frames can be cited`() {
        val frames = listOf(frame(2_000L, "Dog"))
        val answer = VisionGrounding.answer("سگ", frames)
        assertTrue(answer.usedFrameTimestampsMs.all { it == 2_000L })
        assertEquals(1, answer.inspectedFrameCount)
    }

    @Test
    fun `empty frame set never claims to have looked`() {
        val answer = VisionGrounding.answer("هرچیزی", emptyList())
        assertFalse(answer.matched)
        assertEquals(0, answer.inspectedFrameCount)
    }

    @Test
    fun `short label prefixes do not produce false matches`() {
        val frames = listOf(frame(1_000L, "Telephone"))
        val answer = VisionGrounding.answer("tele", frames)
        assertFalse(answer.matched)
        assertTrue(answer.usedFrameTimestampsMs.isEmpty())
    }

    @Test
    fun `persian plural labels still match their stem`() {
        val frames = listOf(frame(2_000L, "ماشینها"))
        val answer = VisionGrounding.answer("ماشین", frames)
        assertTrue(answer.matched)
        assertEquals(listOf(2_000L), answer.usedFrameTimestampsMs)
    }

    @Test
    fun `an unrelated label that merely ends with the keyword is not cited`() {
        val frames = listOf(
            frame(1_000L, "scar"),
            frame(5_000L, "cat")
        )
        val answer = VisionGrounding.answer("car", frames)
        assertFalse(answer.matched)
        assertTrue(answer.usedFrameTimestampsMs.isEmpty())
    }

    @Test
    fun `answer shows the model confidence of cited labels`() {
        val frames = listOf(frame(1_000L, "Car"))
        val answer = VisionGrounding.answer("car", frames)
        assertTrue(answer.answerText.contains("٪"))
    }

    @Test
    fun `recognized text is searched as well as labels`() {
        val frames = listOf(frame(3_000L, text = "SALE 50% OFF"))
        val answer = VisionGrounding.answer("sale", frames)
        assertTrue(answer.matched)
        assertEquals(listOf(3_000L), answer.usedFrameTimestampsMs)
    }

    @Test
    fun `ocr substrings inside unrelated words do not match`() {
        val frames = listOf(frame(1_000L, text = "SEPARATE SECTION"))
        val answer = VisionGrounding.answer("rate", frames)
        assertFalse(answer.matched)
        assertTrue(answer.usedFrameTimestampsMs.isEmpty())
    }

    @Test
    fun `stop words are removed from the query`() {
        val keywords = VisionGrounding.keywords("what is the car in this scene")
        assertFalse("what" in keywords)
        assertFalse("the" in keywords)
        assertTrue("car" in keywords)
    }

    @Test
    fun `timestamp formatting is stable`() {
        assertEquals("0:00", VisionGrounding.formatTimestamp(0))
        assertEquals("1:05", VisionGrounding.formatTimestamp(65_000))
    }
}
