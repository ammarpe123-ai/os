package com.path.player.os4

import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build

/**
 * Reads real decoder capability from the platform. Every value comes from
 * [MediaCodecList], [PackageManager] or [Build]; nothing is hard-coded per device model.
 *
 * `containerParsers` reports the parsers Media3 ships. A container is only *playable* when
 * the report also lists a decoder for its streams, which is why the UI shows both.
 */
object AndroidMediaCapabilityProbe {

    fun probe(context: Context): MediaCapabilityReport {
        val hardwareVideo = mutableMapOf<String, Boolean>()
        val softwareVideo = mutableMapOf<String, Boolean>()
        val hdrVideo = mutableMapOf<String, Boolean>()
        val audio = mutableMapOf<String, Boolean>()

        runCatching {
            val codecs = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
            codecs.filterNot { it.isEncoder }.forEach { info ->
                val isHardware = runCatching { isHardwareAccelerated(info) }.getOrDefault(false)
                info.supportedTypes.forEach { mime ->
                    MediaCodecNames.videoCodecForMime(mime)?.let { codec ->
                        if (isHardware) {
                            hardwareVideo[codec] = true
                        } else {
                            softwareVideo[codec] = true
                        }
                        if (runCatching { supportsHdr(info, mime) }.getOrDefault(false)) {
                            hdrVideo[codec] = true
                        }
                    }
                    MediaCodecNames.audioCodecForMime(mime)?.let { codec ->
                        audio[codec] = true
                    }
                }
            }
        }

        val videoCodecs = MediaCodecNames.videoMimeByCodec.keys.map { codec ->
            VideoCodecCapability(
                codec = codec,
                hardwareDecode = hardwareVideo[codec] == true,
                softwareDecode = softwareVideo[codec] == true,
                hdr = hdrVideo[codec] == true
            )
        }
        val audioCodecs = MediaCodecNames.audioMimeByCodec.keys.map { codec ->
            AudioCodecCapability(codec = codec, decode = audio[codec] == true)
        }

        return MediaCapabilityReport(
            videoCodecs = videoCodecs,
            audioCodecs = audioCodecs,
            // Media3 ships no AVI extractor, so AVI is not advertised as playable.
            containerParsers = MediaContainer.entries.toSet() - MediaContainer.AVI,
            hdrSupported = hdrVideo.values.any { it },
            pictureInPictureSupported = context.packageManager
                .hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE),
            // The app ships a MediaSessionService with a mediaPlayback foreground type.
            backgroundAudioSupported = true,
            supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty(),
            probedOnApi = Build.VERSION.SDK_INT,
            maxPlaybackSpeed = PlaybackEnginePolicy.MAX_SPEED
        )
    }

    private fun isHardwareAccelerated(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return info.isHardwareAccelerated
        }
        val name = info.name.lowercase()
        return !name.startsWith("omx.google.") && !name.startsWith("c2.android.")
    }

    private fun supportsHdr(info: MediaCodecInfo, mime: String): Boolean {
        val capabilities = info.getCapabilitiesForType(mime)
        return capabilities.profileLevels.any { level ->
            level.profile in HDR_PROFILES
        }
    }

    private val HDR_PROFILES: Set<Int> = setOf(
        MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10,
        MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10,
        MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10Plus,
        MediaCodecInfo.CodecProfileLevel.VP9Profile2,
        MediaCodecInfo.CodecProfileLevel.VP9Profile2HDR,
        MediaCodecInfo.CodecProfileLevel.VP9Profile2HDR10Plus,
        MediaCodecInfo.CodecProfileLevel.AV1ProfileMain10,
        MediaCodecInfo.CodecProfileLevel.AV1ProfileMain10HDR10,
        MediaCodecInfo.CodecProfileLevel.AV1ProfileMain10HDR10Plus
    )
}
