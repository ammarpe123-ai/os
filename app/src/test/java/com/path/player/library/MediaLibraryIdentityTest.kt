package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaLibraryIdentityTest {
    private fun video(
        relativePath: String?,
        volumeName: String? = null
    ) = LibraryVideo(
        uri = "content://media/external/video/media/1",
        displayName = "clip.mp4",
        sizeBytes = 10L,
        lastModified = 1L,
        relativePath = relativePath,
        volumeName = volumeName
    )

    @Test
    fun partialScanWithoutPathKeepsKnownFolderIdentity() {
        val previous = video("Movies/Trips", "external_primary")

        val merged = preserveKnownIdentity(video(null), previous)

        assertEquals("Movies/Trips", merged.relativePath)
        assertEquals("external_primary", merged.volumeName)
    }

    @Test
    fun partialScanWithNewPathWins() {
        val previous = video("Movies", "external_primary")

        val merged = preserveKnownIdentity(video("Download", "1234-5678"), previous)

        assertEquals("Download", merged.relativePath)
        assertEquals("1234-5678", merged.volumeName)
    }

    @Test
    fun blankPathIsTreatedAsMissing() {
        val previous = video("Movies", "external_primary")

        val merged = preserveKnownIdentity(video("  "), previous)

        assertEquals("Movies", merged.relativePath)
        assertEquals("external_primary", merged.volumeName)
    }
}
