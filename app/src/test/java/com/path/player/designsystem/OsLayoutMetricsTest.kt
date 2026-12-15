package com.path.player.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OsLayoutMetricsTest {
    @Test
    fun `compact density packs more columns than spacious`() {
        val compact = OsLayoutMetrics.gridColumns(360, OsDensity.COMPACT)
        val comfortable = OsLayoutMetrics.gridColumns(360, OsDensity.COMFORTABLE)
        val spacious = OsLayoutMetrics.gridColumns(360, OsDensity.SPACIOUS)

        assertTrue(compact >= comfortable)
        assertTrue(comfortable >= spacious)
    }

    @Test
    fun `narrow phones still render at least one column`() {
        assertEquals(1, OsLayoutMetrics.gridColumns(0, OsDensity.SPACIOUS))
        assertEquals(1, OsLayoutMetrics.gridColumns(120, OsDensity.SPACIOUS))
    }

    @Test
    fun `tablet width increases column count`() {
        val phone = OsLayoutMetrics.gridColumns(360, OsDensity.COMFORTABLE)
        val tablet = OsLayoutMetrics.gridColumns(900, OsDensity.COMFORTABLE)

        assertTrue(tablet > phone)
        assertTrue(tablet <= 6)
    }

    @Test
    fun `expanded layout threshold matches the navigation rail breakpoint`() {
        assertFalse(OsLayoutMetrics.isExpandedWidth(599))
        assertTrue(OsLayoutMetrics.isExpandedWidth(600))
        assertTrue(OsLayoutMetrics.isExpandedWidth(1024))
    }

    @Test
    fun `content width is capped for wide screens`() {
        assertEquals(360, OsLayoutMetrics.contentWidthDp(360))
        assertEquals(
            OsLayoutMetrics.CONTENT_MAX_WIDTH_DP,
            OsLayoutMetrics.contentWidthDp(OsLayoutMetrics.CONTENT_MAX_WIDTH_DP + 400)
        )
        assertEquals(0, OsLayoutMetrics.contentWidthDp(-10))
    }

    @Test
    fun `density scales content padding and touch target stays accessible`() {
        assertTrue(
            OsLayoutMetrics.contentPaddingDp(OsDensity.SPACIOUS) >
                OsLayoutMetrics.contentPaddingDp(OsDensity.COMPACT)
        )
        assertEquals(48, OsLayoutMetrics.MIN_TOUCH_TARGET_DP)
    }

    @Test
    fun `subtitle scale suggestion grows with width and stays inside the editor range`() {
        val phone = OsLayoutMetrics.subtitleScaleForWidth(360)
        val tablet = OsLayoutMetrics.subtitleScaleForWidth(900)
        val wide = OsLayoutMetrics.subtitleScaleForWidth(2000)

        assertTrue(tablet > phone)
        assertTrue(wide >= tablet)
        assertTrue(phone >= 0.75f)
        assertTrue(wide <= 1.50f)
        assertEquals(OsLayoutMetrics.subtitleScaleForWidth(320), OsLayoutMetrics.subtitleScaleForWidth(0), 0f)
    }
}
