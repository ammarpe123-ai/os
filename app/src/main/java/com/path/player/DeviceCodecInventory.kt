package com.path.player

import android.media.MediaCodecList
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class CodecImplementation {
    HARDWARE,
    SOFTWARE,
    UNKNOWN
}

data class DeviceCodecEntry(
    val name: String,
    val mimeTypes: List<String>,
    val implementation: CodecImplementation
)

data class DeviceCodecSnapshot(
    val codecs: List<DeviceCodecEntry>,
    val hardwareCount: Int,
    val softwareCount: Int,
    val unknownCount: Int
) {
    val videoCodecCount: Int
        get() = codecs.count { entry -> entry.mimeTypes.any { it.startsWith("video/") } }

    val audioCodecCount: Int
        get() = codecs.count { entry -> entry.mimeTypes.any { it.startsWith("audio/") } }
}

object DeviceCodecInventory {
    suspend fun load(): DeviceCodecSnapshot = withContext(Dispatchers.IO) {
        val entries = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
            .asSequence()
            .filterNot { it.isEncoder }
            .mapNotNull { codec ->
                runCatching {
                    val types = codec.supportedTypes
                        .map { it.lowercase() }
                        .filter { it.startsWith("video/") || it.startsWith("audio/") }
                        .distinct()
                        .sorted()
                    if (types.isEmpty()) return@runCatching null
                    val implementation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        when {
                            codec.isHardwareAccelerated -> CodecImplementation.HARDWARE
                            codec.isSoftwareOnly -> CodecImplementation.SOFTWARE
                            else -> CodecImplementation.UNKNOWN
                        }
                    } else {
                        CodecImplementation.UNKNOWN
                    }
                    DeviceCodecEntry(codec.name, types, implementation)
                }.getOrNull()
            }
            .distinctBy { it.name }
            .sortedWith(compareBy<DeviceCodecEntry> { it.implementation.ordinal }.thenBy { it.name })
            .toList()

        DeviceCodecSnapshot(
            codecs = entries,
            hardwareCount = entries.count { it.implementation == CodecImplementation.HARDWARE },
            softwareCount = entries.count { it.implementation == CodecImplementation.SOFTWARE },
            unknownCount = entries.count { it.implementation == CodecImplementation.UNKNOWN }
        )
    }

    fun implementationLabel(implementation: CodecImplementation): String = when (implementation) {
        CodecImplementation.HARDWARE -> "سخت‌افزاری"
        CodecImplementation.SOFTWARE -> "نرم‌افزاری"
        CodecImplementation.UNKNOWN -> "نامشخص"
    }

    fun mimeTypeLabel(mimeType: String): String = when (mimeType.lowercase()) {
        "video/avc" -> "AVC"
        "video/hevc" -> "HEVC"
        "video/x-vnd.on2.vp9" -> "VP9"
        "video/av01" -> "AV1"
        "audio/mp4a-latm" -> "AAC"
        "audio/opus" -> "OPUS"
        "audio/vorbis" -> "VORBIS"
        "audio/flac" -> "FLAC"
        "audio/ac3" -> "AC3"
        "audio/eac3" -> "E-AC3"
        else -> mimeType.substringAfter('/').uppercase()
    }
}
