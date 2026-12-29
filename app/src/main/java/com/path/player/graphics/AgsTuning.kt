package com.path.player.graphics

import com.path.player.designsystem.OsGraphicsTuning

/**
 * The single mapping from an [AgsConfiguration] to the real effects the OS applies. Kept pure
 * so the "control actually maps to a setting" claim is provable by unit test.
 *
 * The output is [OsGraphicsTuning], which only describes interface drawing. There is
 * deliberately no video mapping here: AGS cannot change resize mode, crop, aspect ratio,
 * decoder, Surface, HDR or colour, so switching profiles can never disturb playback.
 */
object AgsTuning {

    /** Ambient, glass, depth, vignette and reduced-motion tuning handed to `OsTheme`. */
    fun toGraphicsTuning(config: AgsConfiguration): OsGraphicsTuning = OsGraphicsTuning(
        ambientScale = config.ambient.scale,
        glassScale = config.glass.scale,
        depthScale = config.depth.scale,
        vignetteScale = config.vignette.scale,
        reduceMotion = config.motion.reduceMotion
    )

    /** True when the config leaves the interface exactly as shipped (no visible change). */
    fun isIdentity(config: AgsConfiguration): Boolean =
        config.ambient == AgsAmbient.BALANCED &&
            config.glass == AgsGlass.BALANCED &&
            config.depth == AgsDepth.RAISED &&
            config.vignette == AgsVignette.NONE &&
            config.motion == AgsMotion.FULL
}
