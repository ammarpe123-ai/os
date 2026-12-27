package com.path.player.studio

import kotlin.math.roundToInt

/** Real encoders Media3 Transformer can drive through the platform MediaCodec stack. */
enum class TranscodeVideoCodec(val mime: String, val label: String, val extension: String) {
    H264("video/avc", "H.264/AVC", "h264"),
    HEVC("video/hevc", "H.265/HEVC", "hevc"),
    AV1("video/av01", "AV1", "av1"),
    VP9("video/x-vnd.on2.vp9", "VP9", "vp9")
}

enum class TranscodeAudioCodec(val mime: String, val label: String) {
    AAC("audio/mp4a-latm", "AAC-LC"),
    OPUS("audio/opus", "Opus")
}

/**
 * Output container. Only MP4 is offered because every supported audio codec here is MP4-legal
 * and Media3 Transformer muxes MP4 natively. WebM output is intentionally rejected instead of
 * producing a mislabeled file.
 */
enum class TranscodeContainer(val label: String, val mimeType: String) {
    MP4("MP4", "video/mp4")
}

/**
 * A validated, user-facing conversion request. Pure data: it never touches the media stack, so
 * every rule below is unit tested on the JVM.
 */
data class TranscodeRequest(
    val sourceDurationMs: Long,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val videoCodec: TranscodeVideoCodec = TranscodeVideoCodec.H264,
    val audioCodec: TranscodeAudioCodec = TranscodeAudioCodec.AAC,
    /** Long-edge target in pixels; null keeps the source resolution. */
    val targetLongEdge: Int? = null,
    val videoBitrateKbps: Int = 4_000,
    val audioBitrateKbps: Int = 128,
    val removeAudio: Boolean = false,
    /** Tone-map HDR to SDR during the encode; only applied when the source is HDR. */
    val toneMapHdrToSdr: Boolean = false,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long? = null
) {
    init {
        require(sourceDurationMs > 0L) { "مدت منبع باید مثبت باشد." }
        require(sourceWidth > 0 && sourceHeight > 0) { "ابعاد منبع نامعتبر است." }
        require(targetLongEdge == null || targetLongEdge in MIN_LONG_EDGE..MAX_LONG_EDGE) {
            "بزرگ‌ترین ضلع خروجی باید بین $MIN_LONG_EDGE و $MAX_LONG_EDGE پیکسل باشد."
        }
        require(videoBitrateKbps in MIN_VIDEO_KBPS..MAX_VIDEO_KBPS) {
            "نرخ بیت ویدیو باید بین $MIN_VIDEO_KBPS و $MAX_VIDEO_KBPS کیلوبیت باشد."
        }
        require(audioBitrateKbps in MIN_AUDIO_KBPS..MAX_AUDIO_KBPS) {
            "نرخ بیت صدا باید بین $MIN_AUDIO_KBPS و $MAX_AUDIO_KBPS کیلوبیت باشد."
        }
        require(trimStartMs >= 0L && trimStartMs < sourceDurationMs) {
            "شروع برش باید داخل بازهٔ رسانه باشد."
        }
        require(trimEndMs == null || (trimEndMs in (trimStartMs + MIN_TRIM_MS)..sourceDurationMs)) {
            "پایان برش باید دست‌کم ${MIN_TRIM_MS / 1_000} ثانیه پس از شروع و داخل رسانه باشد."
        }
    }

    val outputDurationMs: Long get() = (trimEndMs ?: sourceDurationMs) - trimStartMs
    val keepsAudio: Boolean get() = !removeAudio
    val container: TranscodeContainer get() = TranscodeContainer.MP4

    /** Output resolution after preserving the aspect ratio and rounding to even pixels. */
    fun outputDimensions(): Pair<Int, Int> {
        val longEdge = targetLongEdge ?: return even(sourceWidth) to even(sourceHeight)
        val longest = maxOf(sourceWidth, sourceHeight)
        if (longEdge >= longest) return even(sourceWidth) to even(sourceHeight)
        val scale = longEdge.toDouble() / longest
        return even((sourceWidth * scale).roundToInt()) to even((sourceHeight * scale).roundToInt())
    }

    companion object {
        const val MIN_LONG_EDGE = 144
        const val MAX_LONG_EDGE = 3_840
        const val MIN_VIDEO_KBPS = 128
        const val MAX_VIDEO_KBPS = 40_000
        const val MIN_AUDIO_KBPS = 32
        const val MAX_AUDIO_KBPS = 512
        const val MIN_TRIM_MS = 500L

        private fun even(value: Int): Int = if (value % 2 == 0) value else value + 1
    }
}

/** What the device can actually encode, probed from MediaCodecList and passed in by the caller. */
data class TranscodeCapability(
    val encoderMimes: Set<String>,
    val supportedContainers: Set<TranscodeContainer> = setOf(TranscodeContainer.MP4)
) {
    fun supports(codec: TranscodeVideoCodec): Boolean = codec.mime in encoderMimes
    fun supports(codec: TranscodeAudioCodec): Boolean = codec.mime in encoderMimes

    val videoCodecs: List<TranscodeVideoCodec>
        get() = TranscodeVideoCodec.entries.filter { supports(it) }

    val audioCodecs: List<TranscodeAudioCodec>
        get() = TranscodeAudioCodec.entries.filter { supports(it) }

    fun isSupported(request: TranscodeRequest): Boolean =
        request.container in supportedContainers &&
            supports(request.videoCodec) &&
            (request.removeAudio || supports(request.audioCodec))
}

/**
 * Rough, honest output-size estimate in bytes. It uses the requested bitrate for the output
 * duration and never claims exactness.
 */
object TranscodeEstimator {
    fun estimateBytes(request: TranscodeRequest): Long {
        val seconds = request.outputDurationMs / 1_000.0
        val video = request.videoBitrateKbps * 1_000.0 / 8.0 * seconds
        val audio = if (request.keepsAudio) request.audioBitrateKbps * 1_000.0 / 8.0 * seconds else 0.0
        return (video + audio).toLong().coerceAtLeast(0L)
    }
}

/**
 * Real, verifiable checks applied to an actual transcoded output file. Kept pure so the rules that
 * decide whether an export honoured the request are unit-tested independently of Media3.
 */
object TranscodeOutputPolicy {
    /**
     * Trim drift the encoder may legitimately introduce through keyframe-aligned clipping. A hard
     * reject on a tighter bound would fail valid exports, so a length outside this band is surfaced
     * as a warning, never silently accepted as the requested length.
     */
    const val MIN_DURATION_TOLERANCE_MS = 1_500L
    const val DURATION_TOLERANCE_FRACTION = 0.20

    fun durationToleranceMs(requestedMs: Long): Long =
        maxOf(MIN_DURATION_TOLERANCE_MS, (requestedMs * DURATION_TOLERANCE_FRACTION).toLong())

    fun durationWithinTolerance(actualMs: Long, requestedMs: Long): Boolean =
        requestedMs > 0L && actualMs > 0L &&
            kotlin.math.abs(actualMs - requestedMs) <= durationToleranceMs(requestedMs)

    /** A run that asked to remove audio must not produce an output that still carries a track. */
    fun hasUnexpectedAudio(removeAudio: Boolean, outputHasAudio: Boolean): Boolean =
        removeAudio && outputHasAudio

    /**
     * Tone mapping counts as applied only when it ran on an HDR source **and** the output is no
     * longer HDR. Reporting `true` from the request alone would overstate what the file contains.
     */
    fun effectiveToneMapped(toneMapAppliedToSource: Boolean, outputStillHdr: Boolean): Boolean =
        toneMapAppliedToSource && !outputStillHdr
}
