package com.path.player.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OsBidiTextTest {
    private val lrm = "\u200E"

    @Test
    fun `isolateLtr wraps non-empty values and leaves empty values untouched`() {
        assertEquals("$lrm" + "12:34" + "$lrm", OsBidiText.isolateLtr("12:34"))
        assertEquals("", OsBidiText.isolateLtr(""))
    }

    @Test
    fun `technical tokens and filenames use strong LTR isolation`() {
        assertEquals("\u2066video_01.mp4\u2069", OsBidiText.isolateTechnical("video_01.mp4"))
        assertEquals("\u2066فیلم 2026.mkv\u2069", OsBidiText.filename("فیلم 2026.mkv"))
        assertEquals("", OsBidiText.isolateTechnical(""))
    }

    @Test
    fun `clock formats minutes and hours with LTR isolation`() {
        assertEquals("$lrm" + "0:05" + "$lrm", OsBidiText.clock(5_000))
        assertEquals("$lrm" + "2:03" + "$lrm", OsBidiText.clock(123_000))
        assertEquals("$lrm" + "1:02:03" + "$lrm", OsBidiText.clock(3_723_000))
    }

    @Test
    fun `clock clamps negative positions`() {
        assertEquals("$lrm" + "0:00" + "$lrm", OsBidiText.clock(-5_000))
    }

    @Test
    fun `clockPair omits the duration when it is unknown`() {
        val pair = OsBidiText.clockPair(5_000, 0)
        assertFalse(pair.contains("/"))

        val full = OsBidiText.clockPair(5_000, 10_000)
        assertTrue(full.contains("/"))
    }

    @Test
    fun `metadata joins non-blank fragments and skips blanks`() {
        assertEquals("10 MB • Movies", OsBidiText.metadata("10 MB", null, "Movies", "  "))
        assertEquals("", OsBidiText.metadata(null, " "))
    }

    @Test
    fun `folderLabel extracts the last path segment in both slash directions`() {
        assertEquals("Movies", OsBidiText.folderLabel("/storage/emulated/0/Movies/"))
        assertEquals("Season 1", OsBidiText.folderLabel("Movies/Season 1"))
        assertNull(OsBidiText.folderLabel(null))
        assertNull(OsBidiText.folderLabel("   "))
    }

    @Test
    fun `isolated values keep a neutral direction run inside Persian text`() {
        val text = "ادامه از ${OsBidiText.clock(65_000)} از ${OsBidiText.clock(120_000)}"
        assertTrue(text.contains(lrm))
        // Both timestamps keep their own isolation so the RTL paragraph cannot reorder them.
        assertEquals(4, text.count { it.toString() == lrm })
    }
}
