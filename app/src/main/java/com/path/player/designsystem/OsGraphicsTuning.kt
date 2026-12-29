package com.path.player.designsystem

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Interface presentation tuning applied by the AGS graphics control center.
 *
 * These are real, cheap surface adjustments drawn with plain Compose: the ambient backdrop glow
 * intensity, glass-panel translucency, surface depth (shadow / highlight / sheen) and an edge
 * vignette — plus the reduced-motion switch that already gates every animation token. They
 * affect how the OS *interface* is drawn. They never touch video decoding, the Media3 player
 * surface, resize mode or colour, and they do not imply a shader stage the app does not have.
 *
 * Values are pure numbers so the AGS → tuning mapping stays unit-testable on the JVM.
 */
data class OsGraphicsTuning(
    /** Multiplier for the ambient backdrop glow. 0 hides the glow, 1 is the shipped look. */
    val ambientScale: Float = 1f,
    /** Multiplier for glass-panel opacity. Lower values are more translucent. */
    val glassScale: Float = 1f,
    /** Multiplier for surface shadow, edge highlight and sheen. 0 is a flat surface. */
    val depthScale: Float = 1f,
    /** Strength of the edge vignette drawn behind the interface. 0 is no framing. */
    val vignetteScale: Float = 0f,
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
        require(depthScale.isFinite() && depthScale >= 0f) {
            "depthScale must be finite and non-negative."
        }
        require(vignetteScale.isFinite() && vignetteScale >= 0f) {
            "vignetteScale must be finite and non-negative."
        }
    }

    /** Clamped so a hand-edited preference can never blank or fully hide a surface. */
    val normalizedAmbient: Float get() = ambientScale.coerceIn(0f, 1.6f)

    val normalizedGlass: Float get() = glassScale.coerceIn(0.35f, 1.4f)

    /** Clamped so depth can flatten a surface but never invert or explode a shadow. */
    val normalizedDepth: Float get() = depthScale.coerceIn(0f, 1.4f)

    /** Clamped so the vignette can frame the edges but never black out the content. */
    val normalizedVignette: Float get() = vignetteScale.coerceIn(0f, 0.45f)

    companion object {
        val DEFAULT = OsGraphicsTuning()
    }
}

val LocalOsGraphics = staticCompositionLocalOf { OsGraphicsTuning.DEFAULT }
