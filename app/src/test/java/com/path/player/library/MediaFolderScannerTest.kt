package com.path.player.library

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaFolderScannerTest {
    @Test
    fun recognizesCommonVideoExtensionsCaseInsensitively() {
        listOf("movie.mp4", "episode.MKV", "clip.webm", "film.m2ts", "old.avi").forEach {
            assertTrue(it, MediaFolderScanner.isSupportedVideo(it, null))
        }
    }

    @Test
    fun recognizesVideoMimeWhenExtensionIsMissingOrUnknown() {
        assertTrue(MediaFolderScanner.isSupportedVideo("recording", "video/mp4"))
        assertTrue(MediaFolderScanner.isSupportedVideo("recording.bin", "VIDEO/MP2T"))
    }

    @Test
    fun rejectsNonVideoFiles() {
        listOf("subtitle.srt", "poster.jpg", "notes.txt", "audio.mp3").forEach {
            assertFalse(it, MediaFolderScanner.isSupportedVideo(it, null))
        }
        assertFalse(MediaFolderScanner.isSupportedVideo("document.bin", "application/octet-stream"))
    }
}
