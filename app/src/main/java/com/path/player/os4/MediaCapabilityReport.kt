package com.path.player.os4

/** Container parsers that Media3 ships. Playback still depends on device codecs. */
enum class MediaContainer(val extension: String, val label: String) {
    MP4("mp4", "MP4"),
    MKV("mkv", "MKV"),
    WEBM("webm", "WebM"),
    MOV("mov", "MOV"),
    AVI("avi", "AVI"),
    TS("ts", "MPEG-TS");

    companion object {
        fun fromExtension(extension: String?): MediaContainer? {
            val normalized = extension?.lowercase()?.removePrefix(".") ?: return null
            return entries.firstOrNull { it.extension == normalized }
        }
    }
}

/** Canonical codec names used across the capability UI. */
object MediaCodecNames {
    const val H264 = "H.264"
    const val HEVC = "HEVC (H.265)"
    const val AV1 = "AV1"
    const val VP9 = "VP9"
    const val MPEG4 = "MPEG-4"
    const val AAC = "AAC"
    const val OPUS = "Opus"
    const val VORBIS = "Vorbis"
    const val FLAC = "FLAC"
    const val AC3 = "AC-3"
    const val EAC3 = "E-AC-3"
    const val MP3 = "MP3"

    val videoMimeByCodec: Map<String, String> = mapOf(
        H264 to "video/avc",
        HEVC to "video/hevc",
        AV1 to "video/av1",
        VP9 to "video/x-vnd.on2.vp9",
        MPEG4 to "video/mp4v-es"
    )

    val audioMimeByCodec: Map<String, String> = mapOf(
        AAC to "audio/mp4a-latm",
        OPUS to "audio/opus",
        VORBIS to "audio/vorbis",
        FLAC to "audio/flac",
        AC3 to "audio/ac3",
        EAC3 to "audio/eac3",
        MP3 to "audio/mpeg"
    )

    fun videoCodecForMime(mime: String?): String? =
        videoMimeByCodec.entries.firstOrNull { it.value == mime }?.key

    fun audioCodecForMime(mime: String?): String? =
        audioMimeByCodec.entries.firstOrNull { it.value == mime }?.key
}

data class VideoCodecCapability(
    val codec: String,
    val hardwareDecode: Boolean,
    val softwareDecode: Boolean,
    val hdr: Boolean = false
) {
    init { require(codec.isNotBlank()) { "Codec name must not be blank." } }

    val canDecode: Boolean get() = hardwareDecode || softwareDecode
}

data class AudioCodecCapability(
    val codec: String,
    val decode: Boolean
) {
    init { require(codec.isNotBlank()) { "Codec name must not be blank." } }
}

/**
 * Platform-neutral snapshot of what this device can actually play. The UI renders this
 * instead of asserting capability from a hard-coded list.
 */
data class MediaCapabilityReport(
    val videoCodecs: List<VideoCodecCapability>,
    val audioCodecs: List<AudioCodecCapability>,
    val containerParsers: Set<MediaContainer>,
    val hdrSupported: Boolean,
    val pictureInPictureSupported: Boolean,
    val backgroundAudioSupported: Boolean,
    val supportedAbis: List<String>,
    val probedOnApi: Int,
    val maxPlaybackSpeed: Float = PlaybackEnginePolicy.MAX_SPEED
) {
    init {
        require(probedOnApi >= 1) { "API level must be positive." }
        require(maxPlaybackSpeed in PlaybackEnginePolicy.MIN_SPEED..PlaybackEnginePolicy.MAX_SPEED) {
            "Max playback speed is outside the supported range."
        }
    }

    fun videoCodec(codec: String): VideoCodecCapability? =
        videoCodecs.firstOrNull { it.codec == codec }

    fun supportsVideoCodec(codec: String): Boolean = videoCodec(codec)?.canDecode == true

    fun hasHardwareDecoder(codec: String): Boolean = videoCodec(codec)?.hardwareDecode == true

    fun supportsAudioCodec(codec: String): Boolean =
        audioCodecs.firstOrNull { it.codec == codec }?.decode == true

    fun supportsContainer(container: MediaContainer): Boolean = container in containerParsers

    fun supportsContainerExtension(extension: String?): Boolean =
        MediaContainer.fromExtension(extension)?.let(::supportsContainer) == true

    val playableVideoCodecs: List<String>
        get() = videoCodecs.filter { it.canDecode }.map { it.codec }

    val hardwareVideoCodecs: List<String>
        get() = videoCodecs.filter { it.hardwareDecode }.map { it.codec }

    val unavailableVideoCodecs: List<String>
        get() = videoCodecs.filterNot { it.canDecode }.map { it.codec }

    fun summaryLines(): List<String> = buildList {
        add("کدک‌های قابل پخش: " + playableVideoCodecs.ifEmpty { listOf("نامشخص") }.joinToString("، "))
        add("رمزگشای سخت‌افزاری: " + hardwareVideoCodecs.ifEmpty { listOf("نامشخص") }.joinToString("، "))
        if (unavailableVideoCodecs.isNotEmpty()) {
            add("بدون رمزگشا: " + unavailableVideoCodecs.joinToString("، "))
        }
        add("ظرف‌ها: " + containerParsers.map { it.label }.sorted().joinToString("، "))
        add("HDR: " + if (hdrSupported) "پشتیبانی می‌شود" else "پشتیبانی نمی‌شود")
        add("تصویر در تصویر: " + if (pictureInPictureSupported) "بله" else "خیر")
        add("پخش صدا در پس‌زمینه: " + if (backgroundAudioSupported) "بله" else "خیر")
        add("معماری: " + supportedAbis.ifEmpty { listOf("نامشخص") }.joinToString("، "))
    }

    companion object {
        /** Conservative report used before the device probe finishes. */
        fun unknown(apiLevel: Int, abis: List<String> = emptyList()): MediaCapabilityReport =
            MediaCapabilityReport(
                videoCodecs = emptyList(),
                audioCodecs = emptyList(),
                containerParsers = emptySet(),
                hdrSupported = false,
                pictureInPictureSupported = false,
                backgroundAudioSupported = false,
                supportedAbis = abis,
                probedOnApi = apiLevel.coerceAtLeast(1)
            )
    }
}
