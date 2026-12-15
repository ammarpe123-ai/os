package com.path.player.designsystem

/**
 * Motion tokens. Reduced motion collapses every duration to zero instead of shipping a
 * separate "static" variant of each screen. Motion is purposeful: pressed feedback,
 * state changes and sheet transitions only — never continuous decoration.
 */
data class OsMotion(
    val stateMs: Int,
    val enterMs: Int,
    val exitMs: Int,
    val staggerMs: Int,
    val pressMs: Int = 90,
    val emphasisMs: Int = 320
) {
    val animated: Boolean get() = enterMs > 0 || stateMs > 0

    companion object {
        val FULL = OsMotion(stateMs = 130, enterMs = 230, exitMs = 170, staggerMs = 28, pressMs = 90, emphasisMs = 320)
        val REDUCED = OsMotion(stateMs = 0, enterMs = 0, exitMs = 0, staggerMs = 0, pressMs = 0, emphasisMs = 0)

        /** Honors the explicit preference and the system animator duration scale. */
        fun resolve(reducedMotion: Boolean, systemAnimatorScale: Float = 1f): OsMotion =
            if (reducedMotion || systemAnimatorScale <= 0f) REDUCED else FULL
    }
}
