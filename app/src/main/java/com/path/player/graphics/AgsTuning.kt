package com.path.player.graphics

import com.path.player.designsystem.OsGraphicsTuning

/**
 * The single mapping from an [AgsConfiguration] to the real effects the OS applies. Kept pure
 * so the "control actually maps to a setting" claim is provable by unit test.
 */
object AgsTuning {

    /** Ambient, glass and reduced-motion tuning handed to `OsTheme`. */
    fun toGraphicsTuning(config: AgsConfiguration): OsGraphicsTuning = OsGraphicsTuning(
        ambientScale = config.ambient.scale,
        glassScale = config.glass.scale,
        reduceMotion = config.motion.reduceMotion
    )

    /** Media3 resize mode applied to the live `PlayerView`. */
    fun resizeMode(config: AgsConfiguration): Int = config.videoFit.resizeMode

    /** True when the config leaves the interface exactly as shipped (no visible change). */
    fun isIdentity(config: AgsConfiguration): Boolean =
        config.ambient == AgsAmbient.BALANCED &&
            config.glass == AgsGlass.BALANCED &&
            config.motion == AgsMotion.FULL
}
