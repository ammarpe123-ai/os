package com.path.player.os4

import kotlin.math.roundToLong

/**
 * Single source of truth for transport and decoder policy.
 *
 * The values are intentionally conservative: every one is applied to the real Media3
 * player, never shown as a decorative option.
 */
object PlaybackEnginePolicy {
    const val MIN_SPEED = 0.25f
    const val MAX_SPEED = 4.0f
    const val DEFAULT_SPEED = 1.0f

    /** Fallback frame duration when the container does not report a frame rate. */
    const val DEFAULT_FRAME_DURATION_MS = 33L
    const val MIN_FRAME_STEP_MS = 8L
    const val MAX_FRAME_STEP_MS = 1_000L

    /** Presets shown in the player. All lie inside [MIN_SPEED]..[MAX_SPEED]. */
    val speedPresets: List<Float> = listOf(
        0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f, 4.0f
    )

    fun clampSpeed(requested: Float): Float = when {
        !requested.isFinite() -> DEFAULT_SPEED
        else -> requested.coerceIn(MIN_SPEED, MAX_SPEED)
    }

    fun isSpeedSupported(speed: Float): Boolean =
        speed.isFinite() && speed in MIN_SPEED..MAX_SPEED

    /**
     * One-frame step in milliseconds. Falls back to 30 fps when the frame rate is unknown
     * and clamps extreme values so the seek control never becomes unusable.
     */
    fun frameStepMs(frameRate: Float?): Long {
        if (frameRate == null || !frameRate.isFinite() || frameRate <= 0f) {
            return DEFAULT_FRAME_DURATION_MS
        }
        val step = (1_000.0 / frameRate).roundToLong()
        return step.coerceIn(MIN_FRAME_STEP_MS, MAX_FRAME_STEP_MS)
    }

    /** Tolerance used by precise seeking; half a frame keeps the target frame on screen. */
    fun preciseSeekToleranceMs(frameRate: Float?): Long =
        (frameStepMs(frameRate) / 2).coerceAtLeast(1L)

    enum class DecoderPreference { HARDWARE_FIRST, SOFTWARE_FIRST }

    /**
     * Hardware decoders are preferred unless the user explicitly asks for software or the
     * device reports no hardware decoder for the codec.
     */
    fun decoderPreference(hardwareAvailable: Boolean, preferSoftware: Boolean): DecoderPreference =
        if (!hardwareAvailable || preferSoftware) {
            DecoderPreference.SOFTWARE_FIRST
        } else {
            DecoderPreference.HARDWARE_FIRST
        }

    /** Validates a Media3 resize mode against the modes this build actually exposes. */
    fun isValidResizeMode(mode: Int, supportedModes: Set<Int>): Boolean = mode in supportedModes

    /** A speed step that stays inside the supported range when nudged by the user. */
    fun nextSpeed(current: Float, step: Float): Float =
        clampSpeed(clampSpeed(current) + step)
}
