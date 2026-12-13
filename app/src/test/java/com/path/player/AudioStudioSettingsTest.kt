package com.path.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioStudioSettingsTest {
    private val bands = listOf(
        AudioStudioBand(0, 60, -1000, 1000),
        AudioStudioBand(1, 250, -1200, 1200),
        AudioStudioBand(2, 1000, -1500, 1500),
        AudioStudioBand(3, 4000, -1200, 1200),
        AudioStudioBand(4, 12000, -1000, 1000)
    )

    @Test
    fun normalizationClampsBandsAndEnhancementValues() {
        val normalized = AudioStudioSettings(
            enabled = true,
            bandLevelsMb = listOf(-9000, -300, 0, 1400, 9000),
            bassStrength = 900,
            loudnessGainMb = 5000
        ).normalized(bands)

        assertEquals(listOf(-1000, -300, 0, 1200, 1000), normalized.bandLevelsMb)
        assertEquals(700, normalized.bassStrength)
        assertEquals(AudioStudioSettings.MAX_LOUDNESS_GAIN_MB, normalized.loudnessGainMb)
    }

    @Test
    fun presetsProduceExpectedToneShapes() {
        val voice = AudioStudioSettings().withPreset(AudioStudioPreset.VOICE, bands)
        val bass = AudioStudioSettings().withPreset(AudioStudioPreset.BASS, bands)
        assertTrue(voice.bandLevelsMb[2] > voice.bandLevelsMb[0])
        assertTrue(bass.bandLevelsMb[0] > bass.bandLevelsMb[3])
        assertEquals(350, bass.bassStrength)
    }

    @Test
    fun flatPresetResetsEqualizerAndEnhancement() {
        val flat = AudioStudioSettings(
            enabled = true,
            bandLevelsMb = List(5) { 800 },
            bassStrength = 500,
            loudnessGainMb = 400
        ).withPreset(AudioStudioPreset.FLAT, bands)

        assertEquals(List(5) { 0 }, flat.bandLevelsMb)
        assertEquals(0, flat.bassStrength)
        assertEquals(0, flat.loudnessGainMb)
    }

    @Test
    fun disabledStateIsPreservedByNormalization() {
        val disabled = AudioStudioSettings(enabled = false).normalized(bands)
        assertFalse(disabled.enabled)
        assertEquals(List(5) { 0 }, disabled.bandLevelsMb)
    }
}
