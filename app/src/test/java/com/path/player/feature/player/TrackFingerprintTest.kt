package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class TrackFingerprintTest {

    @Test
    fun `fingerprint lowercasing is locale independent`() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"))
            assertEquals(
                "it|main|text/vtt",
                trackFingerprint(
                    language = "IT",
                    label = "Main",
                    sampleMimeType = "text/vtt",
                    codecs = null,
                    channelCount = 0
                )
            )
        } finally {
            Locale.setDefault(previous)
        }
    }
}
