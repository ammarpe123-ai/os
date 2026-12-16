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

    @Test
    fun `fingerprint distinguishes role and selection flags`() {
        val base = trackFingerprint(
            language = "fa",
            label = "Main",
            sampleMimeType = "audio/aac",
            codecs = "mp4a.40.2",
            channelCount = 2
        )
        val role = trackFingerprint(
            language = "fa",
            label = "Main",
            sampleMimeType = "audio/aac",
            codecs = "mp4a.40.2",
            channelCount = 2,
            roleFlags = 1
        )
        val selection = trackFingerprint(
            language = "fa",
            label = "Main",
            sampleMimeType = "audio/aac",
            codecs = "mp4a.40.2",
            channelCount = 2,
            selectionFlags = 4
        )
        org.junit.Assert.assertNotEquals(base, role)
        org.junit.Assert.assertNotEquals(base, selection)
        org.junit.Assert.assertNotEquals(role, selection)
    }

    @Test
    fun `attached subtitle matcher never falls back to an unrelated first track`() {
        val tracks = listOf(
            SubtitleTrackIdentity("text/vtt", null, "English", "en"),
            SubtitleTrackIdentity("application/x-subrip", "content://subs/7", "فارسی", "fa")
        )
        assertEquals(1, AttachedSubtitleMatcher.best(tracks, "application/x-subrip", null, null, null))
        assertEquals(null, AttachedSubtitleMatcher.best(tracks, "text/ttml", null, null, null))
        assertEquals(1, AttachedSubtitleMatcher.best(tracks, "text/vtt", "content://subs/7", null, null))
    }

    @Test
    fun `ambiguous mime without identity is not guessed`() {
        val tracks = listOf(
            SubtitleTrackIdentity("text/vtt", null, "One", "en"),
            SubtitleTrackIdentity("text/vtt", null, "Two", "de")
        )
        assertEquals(null, AttachedSubtitleMatcher.best(tracks, "text/vtt", null, null, null))
        assertEquals(1, AttachedSubtitleMatcher.best(tracks, "text/vtt", null, null, "de"))
    }
}
