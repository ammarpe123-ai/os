package ir.masir.os.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MediaItemTest {
    @Test
    fun mediaIdentityIsIndependentFromDisplayName() {
        val item = MediaItem(VideoId("video-1"), "renamed.mp4", 1_000, 500, "video/mp4")
        assertEquals("video-1", item.id.value)
    }

    @Test
    fun negativeDurationIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            MediaItem(VideoId("video-1"), "clip.mp4", -1, 500, "video/mp4")
        }
    }
}
