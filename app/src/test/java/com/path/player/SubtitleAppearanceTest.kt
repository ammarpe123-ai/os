package com.path.player

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleAppearanceTest {
    @Test
    fun normalizedValuesStayWithinSupportedRanges() {
        val actual = SubtitleAppearance(4f, SubtitleTextColor.CYAN, -2f, 0.9f).normalized()
        assertEquals(1.5f, actual.fontScale)
        assertEquals(SubtitleTextColor.CYAN, actual.textColor)
        assertEquals(0f, actual.backgroundOpacity)
        assertEquals(0.2f, actual.bottomPaddingFraction)
    }

    @Test
    fun nonFiniteValuesFallBackToDefaults() {
        val actual = SubtitleAppearance(
            fontScale = Float.NaN,
            backgroundOpacity = Float.POSITIVE_INFINITY,
            bottomPaddingFraction = Float.NEGATIVE_INFINITY
        ).normalized()
        assertEquals(SubtitleAppearance.DEFAULT.fontScale, actual.fontScale)
        assertEquals(SubtitleAppearance.DEFAULT.backgroundOpacity, actual.backgroundOpacity)
        assertEquals(SubtitleAppearance.DEFAULT.bottomPaddingFraction, actual.bottomPaddingFraction)
    }
}
