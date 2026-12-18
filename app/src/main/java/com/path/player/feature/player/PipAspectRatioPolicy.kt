package com.path.player.feature.player

/**
 * PiP aspect-ratio selection for the currently playing video.
 *
 * Android rejects aspect ratios outside roughly 0.418..2.39. Missing dimensions (for example
 * audio-only media or a codec that has not reported its size yet) fall back to 16:9 instead of
 * sending an invalid ratio.
 */
object PipAspectRatioPolicy {
    const val MIN_RATIO = 0.4184
    const val MAX_RATIO = 2.39
    private const val DEFAULT_WIDTH = 16
    private const val DEFAULT_HEIGHT = 9

    data class Aspect(val width: Int, val height: Int)
    data class Rect(val left: Int, val top: Int, val right: Int, val bottom: Int)

    fun aspect(width: Int, height: Int, rotationDegrees: Int = 0): Aspect {
        if (width <= 0 || height <= 0) return Aspect(DEFAULT_WIDTH, DEFAULT_HEIGHT)
        val rotated = rotationDegrees % 360 == 90 || rotationDegrees % 360 == 270
        val displayWidth = if (rotated) height else width
        val displayHeight = if (rotated) width else height
        val ratio = displayWidth.toDouble() / displayHeight
        return when {
            ratio < MIN_RATIO -> Aspect(100, 239)
            ratio > MAX_RATIO -> Aspect(239, 100)
            else -> reduce(displayWidth, displayHeight)
        }
    }

    fun sourceRect(viewWidth: Int, viewHeight: Int, aspect: Aspect): Rect? {
        if (viewWidth <= 0 || viewHeight <= 0 || aspect.width <= 0 || aspect.height <= 0) return null
        var width = viewWidth
        var height = (width.toLong() * aspect.height / aspect.width).toInt()
        if (height > viewHeight) {
            height = viewHeight
            width = (height.toLong() * aspect.width / aspect.height).toInt()
        }
        if (width <= 0 || height <= 0) return null
        val left = (viewWidth - width) / 2
        val top = (viewHeight - height) / 2
        return Rect(left, top, left + width, top + height)
    }

    private fun reduce(width: Int, height: Int): Aspect {
        var a = width
        var b = height
        while (b != 0) {
            val remainder = a % b
            a = b
            b = remainder
        }
        val divisor = a.coerceAtLeast(1)
        return Aspect(width / divisor, height / divisor)
    }
}
