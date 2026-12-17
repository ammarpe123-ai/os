package com.path.player.studio.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.path.player.core.io.AtomicFileWriter
import java.io.IOException
import java.nio.file.Files

class TranscriptionCheckpointStoreTest {

    @Test
    fun oversizedCheckpointIsRejectedInsteadOfWrittenUnreadably() {
        val directory = Files.createTempDirectory("checkpoint-size").toFile()
        val store = TranscriptionCheckpointStore(directory)
        val checkpoint = TranscriptionCheckpoint(
            mediaUri = "content://video/1",
            modelId = "vosk-fa",
            languageTag = "fa",
            words = listOf(AsrWord("x".repeat(33 * 1024 * 1024), 0L, 1_000L, null)),
            updatedAtMs = 1L
        )

        assertFalse(store.save(checkpoint))
        assertFalse(store.exists("content://video/1", "vosk-fa"))
        assertTrue(directory.listFiles().isNullOrEmpty())
    }

    @Test
    fun malformedCheckpointIsQuarantinedInsteadOfResumingFromPartialRows() {
        val directory = Files.createTempDirectory("checkpoint-corrupt").toFile()
        val store = TranscriptionCheckpointStore(directory)
        val file = store.fileFor("content://video/2", "vosk-fa")
        file.parentFile!!.mkdirs()
        file.writeText(
            """{"version":1,"mediaUri":"content://video/2","modelId":"vosk-fa","words":[""" +
                """{"text":"سلام","startMs":0,"endMs":100},{"text":"bad","startMs":200,"endMs":100}]}"""
        )

        assertNull(store.load("content://video/2", "vosk-fa"))
        assertFalse(file.exists())
        assertTrue(directory.listFiles().orEmpty().any { it.name.contains(".corrupt-") })
    }

    @Test
    fun failedCheckpointSaveKeepsThePreviousDurableCheckpoint() {
        val directory = Files.createTempDirectory("checkpoint-keep").toFile()
        val store = TranscriptionCheckpointStore(directory)
        val valid = TranscriptionCheckpoint(
            mediaUri = "content://video/3",
            modelId = "vosk-fa",
            languageTag = "fa",
            words = listOf(AsrWord("یک", 0L, 100L, 0.9f)),
            updatedAtMs = 1L
        )
        assertTrue(store.save(valid))
        val tooLarge = valid.copy(
            words = listOf(AsrWord("x".repeat(33 * 1024 * 1024), 0L, 100L, null))
        )

        assertFalse(store.save(tooLarge))
        assertEquals(valid.words, store.load("content://video/3", "vosk-fa")?.words)
    }

    @Test
    fun `a failed durable write reports false and leaves the previous checkpoint intact`() {
        val directory = Files.createTempDirectory("checkpoint-disk").toFile()
        val store = TranscriptionCheckpointStore(directory)
        val valid = TranscriptionCheckpoint(
            mediaUri = "content://video/4",
            modelId = "vosk-fa",
            languageTag = "fa",
            words = listOf(AsrWord("یک", 0L, 100L, 0.9f)),
            updatedAtMs = 1L
        )
        assertTrue(store.save(valid))
        val originalFactory = AtomicFileWriter.temporaryFileFactory
        AtomicFileWriter.temporaryFileFactory = { _, _ -> throw IOException("disk full") }
        try {
            assertFalse(store.save(valid.copy(updatedAtMs = 2L)))
        } finally {
            AtomicFileWriter.temporaryFileFactory = originalFactory
        }
        assertEquals(valid.words, store.load("content://video/4", "vosk-fa")?.words)
        assertEquals(1L, store.load("content://video/4", "vosk-fa")?.updatedAtMs)
    }
}
