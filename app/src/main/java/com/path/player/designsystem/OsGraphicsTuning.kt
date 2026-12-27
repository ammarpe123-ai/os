package com.path.player.designsystem

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Interface presentation tuning applied by the AGS graphics control center.
 *
 * These are real, cheap surface adjustments — the ambient backdrop glow intensity and the
 * glass-panel translucency — plus the reduced-motion switch that already gates every
 * animation token. They affect how the OS *interface* is drawn; they never touch video
 * decoding or imply a shader stage the app does not have.
 *
 * Values are pure numbers so the AGS → tuning mapping stays unit-testable on the JVM.
 */
data class OsGraphicsTuning(
    /** Multiplier for the ambient backdrop glow. 0 hides the glow, 1 is the shipped look. */
    val ambientScale: Float = 1f,
    /** Multiplier for glass-panel opacity. Lower values are more translucent. */
    val glassScale: Float = 1f,
    /** Forces every motion token to zero, combined with the explicit appearance preference. */
    val reduceMotion: Boolean = false
) {
    init {
        require(ambientScale.isFinite() && ambientScale >= 0f) {
            "ambientScale must be finite and non-negative."
        }
        require(glassScale.isFinite() && glassScale > 0f) {
            "glassScale must be finite and positive."
        }
    }

    /** Clamped so a hand-edited preference can never blank or fully hide a surface. */
    val normalizedAmbient: Float get() = ambientScale.coerceIn(0f, 1.6f)

    val normalizedGlass: Float get() = glassScale.coerceIn(0.35f, 1.4f)

    companion object {
        val DEFAULT = OsGraphicsTuning()
    }
}

val LocalOsGraphics = staticCompositionLocalOf { OsGraphicsTuning.DEFAULT }
