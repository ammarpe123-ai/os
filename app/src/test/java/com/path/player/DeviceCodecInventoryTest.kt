package com.path.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceCodecInventoryTest {
    @Test
    fun implementationLabelsAreLocalized() {
        assertEquals("سخت‌افزاری", DeviceCodecInventory.implementationLabel(CodecImplementation.HARDWARE))
        assertEquals("نرم‌افزاری", DeviceCodecInventory.implementationLabel(CodecImplementation.SOFTWARE))
        assertEquals("نامشخص", DeviceCodecInventory.implementationLabel(CodecImplementation.UNKNOWN))
    }

    @Test
    fun mimeTypeLabelRemovesAudioAndVideoPrefixes() {
        assertEquals("AVC", DeviceCodecInventory.mimeTypeLabel("video/avc"))
        assertEquals("AAC", DeviceCodecInventory.mimeTypeLabel("audio/mp4a-latm"))
    }

    @Test
    fun snapshotSeparatesAudioAndVideoDecoderTypes() {
        val snapshot = DeviceCodecSnapshot(
            codecs = listOf(
                DeviceCodecEntry("video.decoder", listOf("video/avc", "video/hevc"), CodecImplementation.HARDWARE),
                DeviceCodecEntry("audio.decoder", listOf("audio/mp4a-latm"), CodecImplementation.SOFTWARE)
            ),
            hardwareCount = 1,
            softwareCount = 1,
            unknownCount = 0
        )
        assertEquals(1, snapshot.videoCodecCount)
        assertEquals(1, snapshot.audioCodecCount)
    }
}
