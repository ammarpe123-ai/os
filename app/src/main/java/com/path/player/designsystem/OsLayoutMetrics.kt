package com.path.player.designsystem

/** Pure layout math so density and adaptive behaviour can be tested without Compose. */
object OsLayoutMetrics {
    const val MIN_TOUCH_TARGET_DP = 48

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

    private fun scaled(base: Int, density: OsDensity): Int = (base * density.scale).toInt().coerceAtLeast(1)
}
