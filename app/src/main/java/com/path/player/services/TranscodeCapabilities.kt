package com.path.player.services

import android.media.MediaCodecList
import com.path.player.studio.TranscodeCapability

/**
 * Probes the device's real encoder mimes so the UI only offers codecs the platform can actually
 * encode. No capability is assumed: an unavailable encoder is reported as unavailable.
 */
object TranscodeCapabilities {

    fun probe(): TranscodeCapability {
        val mimes = HashSet<String>()
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        list.codecInfos.forEach { info ->
            if (info.isEncoder) {
                runCatching { info.supportedTypes.forEach { mimes += it.lowercase() } }
            }
        }
        return TranscodeCapability(mimes)
    }
}
