package com.path.player.feature.player

/**
 * How an HDR source is presented. This is a real rendering decision, not a capability flag: the
 * chosen strategy maps to a concrete Media3 Transformer HDR mode in
 * `services/VideoTranscoder` (keep-HDR, tone-map through MediaCodec, tone-map through OpenGL, or
 * an explicit SDR fallback). The policy is pure so every branch is JVM-tested.
 */
enum class HdrToneMapStrategy(val label: String) {
    NONE_SDR("منبع SDR؛ نگاشت لازم نیست"),
    PASSTHROUGH_HDR("نمایش مستقیم HDR روی نمایشگر سازگار"),
    TONE_MAP_MEDIACODEC("نگاشت HDR به SDR با MediaCodec"),
    TONE_MAP_OPENGL("نگاشت HDR به SDR با OpenGL"),
    SDR_FALLBACK("نمایش تقریبی به‌صورت SDR (رنگ‌ها ممکن است دقیق نباشند)")
}

data class HdrToneMapDecision(
    val strategy: HdrToneMapStrategy,
    val reason: String
) {
    val toneMapsToSdr: Boolean
        get() = strategy == HdrToneMapStrategy.TONE_MAP_MEDIACODEC ||
            strategy == HdrToneMapStrategy.TONE_MAP_OPENGL ||
            strategy == HdrToneMapStrategy.SDR_FALLBACK

    val isLossyFallback: Boolean get() = strategy == HdrToneMapStrategy.SDR_FALLBACK
}

/**
 * Decides how to present an HDR source on this device.
 *
 * - SDR source → no mapping.
 * - HDR source on an HDR-capable display → keep HDR.
 * - HDR source on an SDR display → tone-map to SDR. Android 12 (API 31) MediaCodec tone mapping is
 *   preferred when the codec advertises it; otherwise the OpenGL tone mapper (Transformer) is used.
 * - When no tone mapper is usable, an explicit SDR fallback is chosen and labelled lossy.
 */
object HdrToneMappingPolicy {
    const val MEDIACODEC_TONE_MAP_MIN_API = 31

    fun decide(
        sourceIsHdr: Boolean,
        displayHdrSupported: Boolean,
        apiLevel: Int,
        codecToneMapSupported: Boolean,
        openGlToneMapAvailable: Boolean = true
    ): HdrToneMapDecision {
        require(apiLevel >= 1) { "API level must be positive." }
        if (!sourceIsHdr) {
            return HdrToneMapDecision(
                HdrToneMapStrategy.NONE_SDR,
                "منبع در محدودهٔ SDR است؛ نیازی به نگاشت تن نیست."
            )
        }
        if (displayHdrSupported) {
            return HdrToneMapDecision(
                HdrToneMapStrategy.PASSTHROUGH_HDR,
                "نمایشگر این دستگاه HDR را پشتیبانی می‌کند؛ ویدیو بدون تبدیل نمایش داده می‌شود."
            )
        }
        if (apiLevel >= MEDIACODEC_TONE_MAP_MIN_API && codecToneMapSupported) {
            return HdrToneMapDecision(
                HdrToneMapStrategy.TONE_MAP_MEDIACODEC,
                "نمایشگر SDR است؛ نگاشت تن با MediaCodec روی این دستگاه انجام می‌شود."
            )
        }
        if (openGlToneMapAvailable) {
            return HdrToneMapDecision(
                HdrToneMapStrategy.TONE_MAP_OPENGL,
                "نمایشگر SDR است؛ نگاشت تن با پردازش OpenGL انجام می‌شود."
            )
        }
        return HdrToneMapDecision(
            HdrToneMapStrategy.SDR_FALLBACK,
            "هیچ مسیر نگاشت تنی در دسترس نیست؛ ویدیو به‌صورت SDR تقریبی نمایش داده می‌شود و رنگ‌ها ممکن است دقیق نباشند."
        )
    }
}
