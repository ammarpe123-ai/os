package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaPreviewFormatterTest {
    @Test
    fun formatsShortAndLongDurations() {
        assertEquals("00:09", MediaPreviewFormatter.duration(9_000L))
        assertEquals("12:34", MediaPreviewFormatter.duration(754_000L))
        assertEquals("1:02:03", MediaPreviewFormatter.duration(3_723_000L))
    }

    @Test
    fun omitsUnknownOrInvalidDuration() {
        assertNull(MediaPreviewFormatter.duration(null))
        assertNull(MediaPreviewFormatter.duration(0L))
        assertNull(MediaPreviewFormatter.duration(-1L))
    }

    @Test
    fun formatsResolutionOnlyWhenBothDimensionsAreValid() {
        assertEquals("1920×1080", MediaPreviewFormatter.resolution(1920, 1080))
        assertNull(MediaPreviewFormatter.resolution(null, 1080))
        assertNull(MediaPreviewFormatter.resolution(0, 1080))
    }
}
