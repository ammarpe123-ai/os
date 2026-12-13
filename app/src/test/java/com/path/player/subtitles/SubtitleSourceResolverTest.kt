package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleSourceResolverTest {
    @Test fun resolvesKnownFileExtensions() {
        assertEquals("srt", SubtitleSourceResolver.resolve("movie.srt", null)?.extension)
        assertEquals("vtt", SubtitleSourceResolver.resolve("movie.vtt", null)?.extension)
        assertEquals("ass", SubtitleSourceResolver.resolve("movie.ass", null)?.extension)
        assertEquals("ssa", SubtitleSourceResolver.resolve("movie.ssa", null)?.extension)
        assertEquals("ttml", SubtitleSourceResolver.resolve("movie.ttml", null)?.extension)
    }

    @Test fun resolvesExtensionlessSafDocumentsFromMimeType() {
        assertEquals("srt", SubtitleSourceResolver.resolve("document", "application/x-subrip")?.extension)
        assertEquals("vtt", SubtitleSourceResolver.resolve("document", "text/vtt")?.extension)
        assertEquals("ssa", SubtitleSourceResolver.resolve("document", "text/x-ssa")?.extension)
        assertEquals("ttml", SubtitleSourceResolver.resolve("document", "application/ttml+xml")?.extension)
    }

    @Test fun ignoresMimeParametersAndCase() {
        assertEquals(
            "vtt",
            SubtitleSourceResolver.resolve("captions", "TEXT/VTT; charset=utf-8")?.extension
        )
    }

    @Test fun rejectsRecognizedExtensionMimeMismatch() {
        assertNull(SubtitleSourceResolver.resolve("movie.srt", "text/vtt"))
    }

    @Test fun acceptsAssAndSsaAliasesThatShareTheSameMedia3MimeType() {
        assertEquals("ass", SubtitleSourceResolver.resolve("captions.ass", "text/x-ssa")?.extension)
        assertEquals("ssa", SubtitleSourceResolver.resolve("captions.ssa", "application/x-ass")?.extension)
    }

    @Test fun rejectsUnknownAndGenericMetadata() {
        assertNull(SubtitleSourceResolver.resolve("notes.txt", "text/plain"))
        assertNull(SubtitleSourceResolver.resolve("document", "application/octet-stream"))
        assertNull(SubtitleSourceResolver.resolve("movie.txt", "text/vtt"))
    }

    @Test fun timingOffsetIsOnlyEnabledForParsedTextFormats() {
        assertTrue(SubtitleSourceResolver.resolve("movie.srt", null)!!.supportsTimingOffset)
        assertTrue(SubtitleSourceResolver.resolve("movie.vtt", null)!!.supportsTimingOffset)
        assertFalse(SubtitleSourceResolver.resolve("movie.ass", null)!!.supportsTimingOffset)
        assertFalse(SubtitleSourceResolver.resolve("movie.ttml", null)!!.supportsTimingOffset)
    }
}
