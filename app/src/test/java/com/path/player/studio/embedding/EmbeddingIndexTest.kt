package com.path.player.studio.embedding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class EmbeddingIndexTest {

    private fun entry(index: Int, vector: FloatArray) =
        EmbeddingEntry(index, index * 1_000L, index * 1_000L + 900L, "cue $index", vector)

    @Test
    fun `search ranks the closest vector first`() {
        val index = EmbeddingIndex.build(
            modelId = "m",
            dimensions = 2,
            raw = listOf(
                entry(0, floatArrayOf(1f, 0f)),
                entry(1, floatArrayOf(0f, 1f)),
                entry(2, floatArrayOf(0.9f, 0.1f))
            )
        )
        val hits = index.search(floatArrayOf(1f, 0f), limit = 2)
        assertEquals(2, hits.size)
        assertEquals(0, hits.first().cueIndex)
        assertTrue(hits[0].score >= hits[1].score)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `query dimension must match the index`() {
        val index = EmbeddingIndex.build("m", 2, listOf(entry(0, floatArrayOf(1f, 0f))))
        index.search(floatArrayOf(1f, 0f, 0f))
    }

    @Test
    fun `save and load round-trips entries`() {
        val index = EmbeddingIndex.build(
            modelId = "model-x",
            dimensions = 3,
            raw = listOf(entry(0, floatArrayOf(1f, 2f, 3f)), entry(1, floatArrayOf(0f, 1f, 0f)))
        )
        val file = File.createTempFile("embedding", ".idx")
        try {
            index.save(file)
            val loaded = EmbeddingIndex.load(file)
            assertEquals("model-x", loaded.modelId)
            assertEquals(3, loaded.dimensions)
            assertEquals(index.entries, loaded.entries)
        } finally {
            file.delete()
        }
    }

    @Test(expected = IOException::class)
    fun `rejects a corrupt index file`() {
        val file = File.createTempFile("embedding-corrupt", ".idx")
        try {
            file.writeBytes(byteArrayOf(1, 2, 3, 4, 5))
            EmbeddingIndex.load(file)
        } finally {
            file.delete()
        }
    }

    @Test(expected = IOException::class)
    fun `rejects a missing index file`() {
        EmbeddingIndex.load(File("/nonexistent/path/index.bin"))
    }

    @Test
    fun `rejects a readable header with invalid entries as an IO error`() {
        val file = File.createTempFile("embedding-invalid-entry", ".idx")
        try {
            DataOutputStream(FileOutputStream(file)).use { out ->
                out.writeInt(0x4F53454D) // magic
                out.writeInt(1) // version
                out.writeUTF("m")
                out.writeInt(2) // dimensions
                out.writeInt(1) // count
                out.writeInt(-5) // negative cue index
                out.writeLong(0L)
                out.writeLong(100L)
                out.writeUTF("x")
                out.writeFloat(0f)
                out.writeFloat(0f)
            }
            assertThrows(IOException::class.java) { EmbeddingIndex.load(file) }
        } finally {
            file.delete()
        }
    }

    @Test
    fun `rejects a dimension above the supported maximum`() {
        assertThrows(IllegalArgumentException::class.java) {
            EmbeddingIndex.build("m", 5_000, listOf(entry(0, FloatArray(5_000) { 1f })))
        }
    }

    @Test
    fun `index rejects a zero-norm or non-finite vector`() {
        assertThrows(IllegalArgumentException::class.java) {
            EmbeddingIndex.build("m", 2, listOf(entry(0, floatArrayOf(0f, 0f))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            EmbeddingIndex.build("m", 2, listOf(entry(0, floatArrayOf(Float.NaN, 1f))))
        }
    }

    @Test
    fun `search rejects a zero-norm query`() {
        val index = EmbeddingIndex.build("m", 2, listOf(entry(0, floatArrayOf(1f, 0f))))
        assertThrows(IllegalArgumentException::class.java) {
            index.search(floatArrayOf(0f, 0f))
        }
    }
}
