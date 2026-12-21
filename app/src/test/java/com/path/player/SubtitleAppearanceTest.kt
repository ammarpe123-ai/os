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

class SubtitleStyleSpecTest {
    @Test
    fun defaultStyleIsReadableAndBoldWithOutline() {
        val spec = SubtitleAppearance.DEFAULT.styleSpec()
        assertEquals(SubtitleTextColor.WHITE.argb, spec.textColorArgb)
        assertEquals(158, spec.backgroundColorArgb ushr 24)
        assertEquals(androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_OUTLINE, spec.edgeType)
        assertEquals(android.graphics.Typeface.BOLD, spec.typefaceStyle)
        assertEquals(SubtitleAppearance.BASE_FRACTIONAL_TEXT_SIZE, spec.fractionalTextSize, 0.0001f)
        assertEquals(0.10f, spec.bottomPaddingFraction, 0.0001f)
    }

    @Test
    fun styleSpecClampsScaleAndBackground() {
        val huge = SubtitleAppearance(
            fontScale = 9f,
            backgroundOpacity = 2f,
            edgeStyle = SubtitleEdgeStyle.NONE,
            bold = false
        ).styleSpec()
        assertEquals(0.085f, huge.fractionalTextSize, 0.0001f)
        assertEquals(230, huge.backgroundColorArgb ushr 24)
        assertEquals(androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_NONE, huge.edgeType)
        assertEquals(android.graphics.Typeface.NORMAL, huge.typefaceStyle)

        val tiny = SubtitleAppearance(fontScale = 0.1f, backgroundOpacity = -1f).styleSpec()
        assertEquals(0.045f, tiny.fractionalTextSize, 0.0001f)
        assertEquals(0, tiny.backgroundColorArgb ushr 24)
    }

    @Test
    fun edgeStyleMapsToMedia3Constants() {
        assertEquals(
            androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
            SubtitleAppearance(edgeStyle = SubtitleEdgeStyle.SHADOW).styleSpec().edgeType
        )
        assertEquals(
            androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_OUTLINE,
            SubtitleAppearance(edgeStyle = SubtitleEdgeStyle.OUTLINE).styleSpec().edgeType
        )
    }
}
