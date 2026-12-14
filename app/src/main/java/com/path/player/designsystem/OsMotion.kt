package com.path.player.designsystem

/**
 * Motion tokens. Reduced motion collapses every duration to zero instead of shipping a
 * separate "static" variant of each screen.
 */
data class OsMotion(
    val stateMs: Int,
    val enterMs: Int,
    val exitMs: Int,
    val staggerMs: Int
) {
    val animated: Boolean get() = enterMs > 0 || stateMs > 0

    companion object {
        val FULL = OsMotion(stateMs = 120, enterMs = 220, exitMs = 160, staggerMs = 28)
        val REDUCED = OsMotion(stateMs = 0, enterMs = 0, exitMs = 0, staggerMs = 0)

        /** Honors the explicit preference and the system animator duration scale. */
        fun resolve(reducedMotion: Boolean, systemAnimatorScale: Float = 1f): OsMotion =
            if (reducedMotion || systemAnimatorScale <= 0f) REDUCED else FULL
    }
}
