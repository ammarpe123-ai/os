package com.path.player.subtitles

import com.path.player.studio.SubtitleStudioEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SubtitleAttachmentStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private class MemoryIndex : SubtitleAttachmentIndex {
        var records: Map<String, SubtitleAttachmentRecord> = emptyMap()
        var failSaves = false
        override fun load(): Map<String, SubtitleAttachmentRecord> = records
        override fun save(records: Map<String, SubtitleAttachmentRecord>): Boolean {
            if (failSaves) return false
            this.records = records.toMap()
            return true
        }
    }

    private fun store(index: MemoryIndex) =
        SubtitleAttachmentStore(temporaryFolder.root, index)

    @Test
    fun `generated cues survive a fresh store instance`() {
        val index = MemoryIndex()
        val mediaUri = "content://media/external/video/7"
        val saved = store(index).saveCues(
            mediaUri = mediaUri,
            cues = listOf(SubtitleCue(0L, 1_500L, "سلام")),
            format = SubtitleFormat.SRT
        )
        assertTrue(saved.file.isFile)
        assertEquals("srt", saved.extension)

        val reloaded = store(index).load(mediaUri)
        assertNotNull(reloaded)
        assertEquals(saved.file, reloaded!!.file)
        assertEquals(SubtitleFormat.SRT, reloaded.format)
        assertTrue(reloaded.file.readText().contains("سلام"))
    }

    @Test
    fun `fragment does not create a second attachment`() {
        val index = MemoryIndex()
        val store = store(index)
        val saved = store.saveCues(
            mediaUri = "content://media/external/video/7",
            cues = listOf(SubtitleCue(0L, 1_000L, "یک"))
        )
        assertEquals(saved.file, store.load("content://media/external/video/7#t=5")?.file)
        assertEquals(1, index.records.size)
    }

    @Test
    fun `saving a different format keeps the previous revision as a version`() {
        val index = MemoryIndex()
        val store = store(index)
        val srt = store.saveCues(
            mediaUri = "file:///tmp/a.mp4",
            cues = listOf(SubtitleCue(0L, 1_000L, "یک")),
            format = SubtitleFormat.SRT
        )
        val vtt = store.saveCues(
            mediaUri = "file:///tmp/a.mp4",
            cues = listOf(SubtitleCue(0L, 1_000L, "یک")),
            format = SubtitleFormat.WEBVTT
        )
        assertEquals("vtt", vtt.extension)
        assertEquals(vtt.file, store.load("file:///tmp/a.mp4")?.file)
        val versions = store.versions("file:///tmp/a.mp4")
        assertEquals(1, versions.size)
        assertEquals("srt", versions.first().format?.name?.lowercase())
        assertTrue(java.io.File(srt.file.parentFile, versions.first().fileName).isFile)
    }

    @Test
    fun `restore makes the previous revision current and reversible`() {
        val index = MemoryIndex()
        val store = store(index)
        store.saveCues(
            mediaUri = "file:///tmp/r.mp4",
            cues = listOf(SubtitleCue(0L, 1_000L, "نسخهٔ اول"))
        )
        store.saveCues(
            mediaUri = "file:///tmp/r.mp4",
            cues = listOf(SubtitleCue(0L, 1_000L, "نسخهٔ دوم"))
        )
        val version = store.versions("file:///tmp/r.mp4").single()
        val restored = store.restoreVersion("file:///tmp/r.mp4", version.id)
        assertNotNull(restored)
        assertTrue(restored!!.file.readText().contains("نسخهٔ اول"))
        assertEquals(1, store.versions("file:///tmp/r.mp4").size)
        assertTrue(store.load("file:///tmp/r.mp4")!!.displayName.startsWith("بازیابی‌شده"))
    }

    @Test
    fun `version can be deleted without touching the current attachment`() {
        val index = MemoryIndex()
        val store = store(index)
        store.saveCues("file:///tmp/d.mp4", listOf(SubtitleCue(0L, 1_000L, "یک")))
        store.saveCues("file:///tmp/d.mp4", listOf(SubtitleCue(0L, 1_000L, "دو")))
        val version = store.versions("file:///tmp/d.mp4").single()
        assertTrue(store.deleteVersion("file:///tmp/d.mp4", version.id))
        assertTrue(store.versions("file:///tmp/d.mp4").isEmpty())
        assertNotNull(store.load("file:///tmp/d.mp4"))
    }

    @Test
    fun `prune keeps live version files`() {
        val index = MemoryIndex()
        val store = store(index)
        store.saveCues("file:///tmp/p.mp4", listOf(SubtitleCue(0L, 1_000L, "یک")))
        store.saveCues("file:///tmp/p.mp4", listOf(SubtitleCue(0L, 1_000L, "دو")))
        val version = store.versions("file:///tmp/p.mp4").single()
        store.prune()
        assertEquals(1, store.versions("file:///tmp/p.mp4").size)
        assertTrue(java.io.File(temporaryFolder.root, "subtitles/attachments/${version.fileName}").isFile)
    }

    @Test
    fun `clear removes the index entry and the file`() {
        val index = MemoryIndex()
        val store = store(index)
        val saved = store.saveCues(
            mediaUri = "file:///tmp/b.mp4",
            cues = listOf(SubtitleCue(0L, 1_000L, "یک"))
        )
        assertTrue(store.clear("file:///tmp/b.mp4"))
        assertFalse(saved.file.exists())
        assertNull(store.load("file:///tmp/b.mp4"))
        assertFalse(store.clear("file:///tmp/b.mp4"))
    }

    @Test
    fun `missing file is pruned from the index`() {
        val index = MemoryIndex()
        val store = store(index)
        val saved = store.saveCues(
            mediaUri = "file:///tmp/c.mp4",
            cues = listOf(SubtitleCue(0L, 1_000L, "یک"))
        )
        saved.file.delete()
        assertNull(store.load("file:///tmp/c.mp4"))
        assertTrue(index.records.isEmpty())
    }

    @Test
    fun `a missing current file falls back to the last good revision`() {
        val index = MemoryIndex()
        val store = store(index)
        store.saveCues("file:///tmp/recover.mp4", listOf(SubtitleCue(0L, 1_000L, "نسخهٔ اول")))
        val current = store.saveCues(
            "file:///tmp/recover.mp4",
            listOf(SubtitleCue(0L, 1_000L, "نسخهٔ دوم"))
        )
        current.file.delete()

        val recovered = store.load("file:///tmp/recover.mp4")
        assertNotNull(recovered)
        assertTrue(recovered!!.file.isFile)
        assertTrue(recovered.file.readText().contains("نسخهٔ اول"))
        assertTrue(store.versions("file:///tmp/recover.mp4").isEmpty())
    }

    @Test
    fun `a failed first index write removes the uncommitted attachment`() {
        val index = MemoryIndex().apply { failSaves = true }
        val store = store(index)
        val failed = runCatching {
            store.saveCues("file:///tmp/f.mp4", listOf(SubtitleCue(0L, 1_000L, "یک")))
        }
        assertTrue(failed.isFailure)
        assertTrue(index.records.isEmpty())
        assertNull(store.load("file:///tmp/f.mp4"))
        val files = java.io.File(temporaryFolder.root, "subtitles/attachments")
            .listFiles()?.filter { it.extension == "srt" }.orEmpty()
        assertTrue(files.isEmpty())
    }

    @Test
    fun `a partially malformed subtitle index is rejected instead of partially decoded`() {
        val raw = """
            {
              "file:///tmp/ok.mp4": {"fileName":"ok.srt"},
              "file:///tmp/bad.mp4": {"name":"missing fileName"}
            }
        """.trimIndent()
        assertThrows(IllegalArgumentException::class.java) {
            SubtitleAttachmentIndexCodec.decode(raw)
        }
    }

    @Test
    fun `subtitle index rejects path traversal in a version record`() {
        val raw = """
            {
              "file:///tmp/ok.mp4": {
                "fileName":"ok.srt",
                "versions":[{"fileName":"../../databases/secret"}]
              }
            }
        """.trimIndent()
        assertThrows(IllegalArgumentException::class.java) {
            SubtitleAttachmentIndexCodec.decode(raw)
        }
    }

    @Test
    fun `index entries cannot escape the attachment directory`() {
        val index = MemoryIndex()
        val outside = java.io.File(temporaryFolder.root, "outside.srt").apply { writeText("secret") }
        val mediaUri = "file:///tmp/escape.mp4"
        index.records = mapOf(
            mediaUri to SubtitleAttachmentRecord(
                mediaUri = mediaUri,
                fileName = "../../outside.srt",
                mimeType = "application/x-subrip",
                format = SubtitleFormat.SRT,
                displayName = "unsafe",
                updatedAtMs = 1L
            )
        )
        val store = store(index)

        assertTrue(store.clear(mediaUri))
        assertNull(store.load(mediaUri))
        assertTrue(outside.isFile)
    }

    @Test
    fun `a failed index update preserves the previous current revision`() {
        val index = MemoryIndex()
        val store = store(index)
        val previous = store.saveCues(
            "file:///tmp/g.mp4",
            listOf(SubtitleCue(0L, 1_000L, "نسخهٔ قبلی"))
        )
        index.failSaves = true
        val failed = runCatching {
            store.saveCues("file:///tmp/g.mp4", listOf(SubtitleCue(0L, 1_000L, "نسخهٔ جدید")))
        }
        assertTrue(failed.isFailure)
        val current = store.load("file:///tmp/g.mp4")
        assertNotNull(current)
        assertEquals(previous.file, current!!.file)
        assertTrue(current.file.readText().contains("نسخهٔ قبلی"))
    }

    @Test
    fun `a failed save after the current file vanished does not expose the new bytes`() {
        val index = MemoryIndex()
        val store = store(index)
        val previous = store.saveCues(
            "file:///tmp/missing.mp4",
            listOf(SubtitleCue(0L, 1_000L, "نسخهٔ قبلی"))
        )
        previous.file.delete()
        index.failSaves = true
        val failed = runCatching {
            store.saveCues("file:///tmp/missing.mp4", listOf(SubtitleCue(0L, 1_000L, "نسخهٔ جدید")))
        }
        assertTrue(failed.isFailure)
        assertNull(store.load("file:///tmp/missing.mp4"))
        assertFalse(previous.file.exists())
    }

    @Test
    fun `a failed index write during clear keeps the attachment`() {
        val index = MemoryIndex()
        val store = store(index)
        val saved = store.saveCues("file:///tmp/h.mp4", listOf(SubtitleCue(0L, 1_000L, "یک")))
        index.failSaves = true
        assertFalse(store.clear("file:///tmp/h.mp4"))
        assertTrue(saved.file.isFile)
        assertNotNull(store.load("file:///tmp/h.mp4"))
    }

    @Test
    fun `prune does not delete files when the index is empty`() {
        val attachments = java.io.File(temporaryFolder.root, "subtitles/attachments")
        assertTrue(attachments.mkdirs())
        val orphan = java.io.File(attachments, "recoverable.srt")
        orphan.writeText("keep me")
        store(MemoryIndex()).prune()
        assertTrue(orphan.isFile)
    }

    @Test
    fun `raw bytes keep the declared extension and mime type`() {
        val index = MemoryIndex()
        val saved = store(index).saveBytes(
            mediaUri = "content://media/external/video/9",
            bytes = "WEBVTT\n\n00:00.000 --> 00:01.000\nسلام".toByteArray(),
            extension = "vtt",
            mimeType = "text/vtt",
            format = SubtitleFormat.WEBVTT,
            displayName = "زیرنویس دستی"
        )
        assertEquals("vtt", saved.extension)
        assertEquals("text/vtt", saved.mimeType)
        assertEquals("زیرنویس دستی", saved.displayName)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `unsupported attachment extension is rejected`() {
        store(MemoryIndex()).saveBytes(
            mediaUri = "file:///tmp/d.mp4",
            bytes = byteArrayOf(1, 2, 3),
            extension = "exe",
            mimeType = "application/octet-stream",
            format = null
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `blank media identity is rejected`() {
        store(MemoryIndex()).saveCues(
            mediaUri = "   ",
            cues = listOf(SubtitleCue(0L, 1_000L, "یک"))
        )
    }

    @Test
    fun `vault media never stores or reads unencrypted subtitle attachments`() {
        val index = MemoryIndex()
        val store = store(index)
        val saved = runCatching {
            store.saveCues(
                mediaUri = "osvault://0123456789abcdef",
                cues = listOf(SubtitleCue(0L, 1_000L, "محرمانه"))
            )
        }
        assertTrue(saved.isFailure)
        assertTrue(index.records.isEmpty())
        assertNull(store.load("osvault://0123456789abcdef"))
        assertTrue(store.all().isEmpty())
    }

    @Test
    fun `translated Persian cues attach as a valid SRT with the target language`() {
        val index = MemoryIndex()
        val mediaUri = "content://media/external/video/42"
        val saved = store(index).saveCues(
            mediaUri = mediaUri,
            cues = listOf(
                SubtitleCue(0L, 1_500L, "سلام، این یک زیرنویس فارسی است."),
                SubtitleCue(2_000L, 3_500L, "زمان‌بندی حفظ شده است.")
            ),
            format = SubtitleFormat.SRT,
            displayName = "زیرنویس ترجمه‌شده (en-US→fa)",
            languageTag = "fa"
        )
        assertTrue(saved.file.isFile)
        val text = saved.file.readText()
        assertTrue(text.contains("00:00:00,000 --> 00:00:01,500"))
        assertTrue(text.contains("سلام، این یک زیرنویس فارسی است."))
        assertEquals("fa", saved.languageTag)

        val reloaded = store(index).load(mediaUri)
        assertNotNull(reloaded)
        assertEquals("fa", reloaded!!.languageTag)
        assertEquals(2, SubtitleStudioEditor.parseSrt(reloaded.file.readText()).size)
    }

    @Test
    fun `a generated subtitle never leaks to another media and a failed save leaves it intact`() {
        val index = MemoryIndex()
        val store = store(index)
        val mediaA = "content://media/external/video/1"
        val mediaB = "content://media/external/video/2"
        val savedA = store.saveCues(mediaA, listOf(SubtitleCue(0L, 1_000L, "ویدیوی یک")))

        assertNull(store.load(mediaB))
        assertEquals(savedA.file, store.load(mediaA)?.file)

        index.failSaves = true
        assertTrue(
            runCatching { store.saveCues(mediaB, listOf(SubtitleCue(0L, 1_000L, "ویدیوی دو"))) }.isFailure
        )
        index.failSaves = false

        // Media B's failed write must not create or corrupt anything for A.
        assertNull(store.load(mediaB))
        assertEquals(savedA.file, store.load(mediaA)?.file)
        assertTrue(savedA.file.readText().contains("ویدیوی یک"))
    }

    @Test
    fun `concurrent saves from separate instances keep every index record`() {
        val index = MemoryIndex()
        val start = java.util.concurrent.CountDownLatch(1)
        val pool = java.util.concurrent.Executors.newFixedThreadPool(2)
        val futures = (0 until 2).map { worker ->
            pool.submit {
                start.await()
                val workerStore = store(index)
                repeat(25) { item ->
                    workerStore.saveCues(
                        mediaUri = "content://media/external/video/$worker-$item",
                        cues = listOf(SubtitleCue(0L, 1_000L, "زیرنویس $worker-$item"))
                    )
                }
            }
        }
        start.countDown()
        futures.forEach { it.get(30, java.util.concurrent.TimeUnit.SECONDS) }
        pool.shutdown()

        assertEquals(50, index.records.size)
    }

    @Test
    fun `purgeLegacyVaultAttachments drops records and files`() {
        val index = MemoryIndex()
        val file = java.io.File(temporaryFolder.root, "subtitles/attachments/legacy.srt")
        file.parentFile?.mkdirs()
        file.writeText("secret")
        index.records = mapOf(
            "osvault://secret" to SubtitleAttachmentRecord(
                mediaUri = "osvault://secret",
                fileName = "legacy.srt",
                mimeType = "application/x-subrip",
                format = SubtitleFormat.SRT,
                displayName = "secret",
                updatedAtMs = 1L
            )
        )

        assertEquals(1, store(index).purgeLegacyVaultAttachments())

        assertTrue(index.records.isEmpty())
        assertFalse(file.exists())
    }

    @Test
    fun `failed index save still removes legacy vault plaintext`() {
        val index = MemoryIndex()
        val file = java.io.File(temporaryFolder.root, "subtitles/attachments/legacy.srt")
        file.parentFile?.mkdirs()
        file.writeText("secret")
        index.records = mapOf(
            "osvault://secret" to SubtitleAttachmentRecord(
                mediaUri = "osvault://secret",
                fileName = "legacy.srt",
                mimeType = "application/x-subrip",
                format = SubtitleFormat.SRT,
                displayName = "secret",
                updatedAtMs = 1L
            )
        )
        index.failSaves = true

        assertEquals(1, store(index).purgeLegacyVaultAttachments())

        // The record may remain until a later index write, but the plaintext is gone.
        assertTrue(index.records.containsKey("osvault://secret"))
        assertFalse(file.exists())
    }
}
