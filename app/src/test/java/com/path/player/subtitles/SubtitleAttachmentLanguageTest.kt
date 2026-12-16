package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SubtitleAttachmentLanguageTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private class MemoryIndex : SubtitleAttachmentIndex {
        var records: Map<String, SubtitleAttachmentRecord> = emptyMap()
        override fun load(): Map<String, SubtitleAttachmentRecord> = records
        override fun save(records: Map<String, SubtitleAttachmentRecord>): Boolean {
            this.records = records.toMap()
            return true
        }
    }

    @Test
    fun `language tag round trips and is kept in versions`() {
        val index = MemoryIndex()
        val store = SubtitleAttachmentStore(temporaryFolder.root, index)
        val mediaUri = "content://media/external/video/9"

        val first = store.saveCues(
            mediaUri = mediaUri,
            cues = listOf(SubtitleCue(0L, 1_000L, "سلام")),
            languageTag = "fa-IR"
        )
        assertEquals("fa-IR", first.languageTag)
        assertEquals("fa-IR", store.load(mediaUri)?.languageTag)

        store.saveCues(
            mediaUri = mediaUri,
            cues = listOf(SubtitleCue(0L, 1_000L, "سلام دوباره")),
            languageTag = "fa-IR"
        )
        val versions = store.versions(mediaUri)
        assertEquals(1, versions.size)
        assertEquals("fa-IR", versions.first().languageTag)

        val restored = store.restoreVersion(mediaUri, versions.first().id)
        assertNotNull(restored)
        assertEquals("fa-IR", restored!!.languageTag)
    }

    @Test
    fun `attachment survives a new store instance`() {
        val index = MemoryIndex()
        val mediaUri = "content://media/external/video/11"
        SubtitleAttachmentStore(temporaryFolder.root, index).saveCues(
            mediaUri = mediaUri,
            cues = listOf(SubtitleCue(0L, 1_000L, "سلام")),
            languageTag = "fa-IR"
        )

        val reopened = SubtitleAttachmentStore(temporaryFolder.root, index)
        val loaded = reopened.load(mediaUri)
        assertNotNull(loaded)
        assertEquals("fa-IR", loaded!!.languageTag)
        assertTrue(loaded.file.isFile)
        val document = loaded.file.readText(Charsets.UTF_8)
        assertTrue(document.contains("سلام"))
        assertTrue(document.contains("00:00:00,000 --> 00:00:01,000"))
    }
}
