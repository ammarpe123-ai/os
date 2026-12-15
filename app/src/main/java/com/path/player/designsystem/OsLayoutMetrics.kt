package com.path.player.designsystem

/** Pure layout math so density and adaptive behaviour can be tested without Compose. */
object OsLayoutMetrics {
    const val MIN_TOUCH_TARGET_DP = 48

    /** Wide screens centre content inside this width instead of stretching like a web page. */
    const val CONTENT_MAX_WIDTH_DP = 1200

    fun contentPaddingDp(density: OsDensity): Int = scaled(20, density)

    fun sectionGapDp(density: OsDensity): Int = scaled(22, density)

    fun cardGapDp(density: OsDensity): Int = scaled(12, density)

    fun mediaCardMinWidthDp(density: OsDensity): Int = scaled(150, density)

    fun horizontalPosterMinWidthDp(density: OsDensity): Int = scaled(196, density)

    /** Column count for a grid of media cards. Always at least one column. */
    fun gridColumns(availableWidthDp: Int, density: OsDensity): Int {
        val usable = (availableWidthDp - 2 * contentPaddingDp(density)).coerceAtLeast(0)
        val minWidth = mediaCardMinWidthDp(density)
        if (usable <= 0) return 1
        return ((usable + cardGapDp(density)) / (minWidth + cardGapDp(density))).coerceIn(1, 6)
    }

    fun isExpandedWidth(availableWidthDp: Int): Boolean = availableWidthDp >= 600

    /** Content width for a centred frame; never exceeds [CONTENT_MAX_WIDTH_DP]. */
    fun contentWidthDp(availableWidthDp: Int): Int =
        availableWidthDp.coerceIn(0, CONTENT_MAX_WIDTH_DP)

    /**
     * A conservative starting point for subtitle size: a wider screen needs a slightly
     * larger relative caption because it is usually watched from farther away. This is a
     * suggestion only; the user keeps the final choice.
     */
    fun subtitleScaleForWidth(availableWidthDp: Int): Float {
        val width = availableWidthDp.coerceIn(320, 1280)
        return (0.95f + (width - 320) / 960f * 0.35f).coerceIn(0.95f, 1.30f)
    }

    private fun scaled(base: Int, density: OsDensity): Int = (base * density.scale).toInt().coerceAtLeast(1)
}
