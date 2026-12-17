package com.path.player.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LocalModelPackageStoreTest {
    private val sha = "a".repeat(64)

    private fun store(): Pair<LocalModelPackageStore, File> {
        val directory = Files.createTempDirectory("model-store").toFile()
        return LocalModelPackageStore(directory) to directory
    }

    private fun row(id: String, file: String = "$id.bin"): String =
        """{"id":"$id","kind":"SPEECH_TO_TEXT","displayName":"$id","fileName":"$file",""" +
            """"sizeBytes":10,"sha256":"$sha","importedAtMs":1,"format":"SINGLE_FILE"}"""

    @Test
    fun `malformed root is rejected and preserved for recovery`() {
        val (store, directory) = store()
        val manifest = File(directory, "manifest.json").apply { writeText("{not-json") }

        assertThrows(java.io.IOException::class.java) { store.installedStrict() }
        assertEquals("{not-json", manifest.readText())
        assertTrue(File(directory, "manifest.json.corrupt").isFile)
    }

    @Test
    fun `one malformed row rejects the whole registry without dropping valid rows`() {
        val (store, directory) = store()
        val manifest = File(directory, "manifest.json").apply {
            writeText("[${row("valid")},{\"id\":\"broken\"}]")
        }
        val before = manifest.readText()

        assertThrows(java.io.IOException::class.java) { store.installedStrict() }
        assertEquals(before, manifest.readText())
    }

    @Test
    fun `path traversal in a persisted fileName is rejected`() {
        val (store, directory) = store()
        val manifest = File(directory, "manifest.json").apply {
            writeText("[${row("escape", "../../databases/secret.db")}]")
        }
        val before = manifest.readText()

        assertThrows(java.io.IOException::class.java) { store.installedStrict() }
        assertEquals(before, manifest.readText())
    }

    @Test
    fun `delete fails closed on a corrupt registry instead of overwriting it`() {
        val (store, directory) = store()
        val manifest = File(directory, "manifest.json").apply {
            writeText("[${row("valid")},{\"id\":\"broken\"}]")
        }
        val before = manifest.readText()
        val model = InstalledLocalModel(
            id = "valid",
            kind = LocalModelKind.SPEECH_TO_TEXT,
            displayName = "valid",
            fileName = "valid.bin",
            sizeBytes = 10L,
            sha256 = sha,
            importedAtMs = 1L
        )

        assertThrows(java.io.IOException::class.java) { store.delete(model) }
        assertEquals(before, manifest.readText())
    }
}
