package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** API 26-28 have no RELATIVE_PATH/VOLUME_NAME, so DATA must still produce folder identity. */
class MediaStoreLegacyPathTest {

    @Test
    fun `emulated storage maps to the primary volume and a relative folder`() {
        val path = "/storage/emulated/0/Movies/Action/clip.mp4"

        assertEquals("external_primary", MediaStoreVideoScanner.deriveVolumeFromData(path))
        assertEquals("Movies/Action", MediaStoreVideoScanner.deriveRelativePathFromData(path))
    }

    @Test
    fun `removable storage keeps its UUID volume and relative folder`() {
        val path = "/storage/1234-5678/Download/clip.mp4"

        assertEquals("1234-5678", MediaStoreVideoScanner.deriveVolumeFromData(path))
        assertEquals("Download", MediaStoreVideoScanner.deriveRelativePathFromData(path))
    }

    @Test
    fun `sdcard alias is treated as primary storage`() {
        val path = "/sdcard/Camera/clip.mp4"

        assertEquals("external_primary", MediaStoreVideoScanner.deriveVolumeFromData(path))
        assertEquals("Camera", MediaStoreVideoScanner.deriveRelativePathFromData(path))
    }

    @Test
    fun `self primary alias is treated as primary storage`() {
        val path = "/storage/self/primary/Movies/clip.mp4"

        assertEquals("external_primary", MediaStoreVideoScanner.deriveVolumeFromData(path))
        assertEquals("Movies", MediaStoreVideoScanner.deriveRelativePathFromData(path))
    }

    @Test
    fun `missing data does not invent a folder`() {
        assertNull(MediaStoreVideoScanner.deriveVolumeFromData(null))
        assertNull(MediaStoreVideoScanner.deriveRelativePathFromData(null))
        assertNull(MediaStoreVideoScanner.deriveRelativePathFromData("/storage/emulated/0/clip.mp4"))
        assertNull(MediaStoreVideoScanner.deriveRelativePathFromData("/sdcard/clip.mp4"))
        assertNull(MediaStoreVideoScanner.deriveRelativePathFromData("/storage/1234-5678/clip.mp4"))
    }
}
