package com.path.player.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private fun quarantines(directory: File): List<File> =
        directory.listFiles().orEmpty().filter { it.name.startsWith("manifest.json.corrupt-") }

    private fun row(id: String, file: String = "$id.bin"): String =
        """{"id":"$id","kind":"SPEECH_TO_TEXT","displayName":"$id","fileName":"$file",""" +
            """"sizeBytes":10,"sha256":"$sha","importedAtMs":1,"format":"SINGLE_FILE"}"""

    @Test
    fun `malformed root is quarantined and the original is preserved`() {
        val (store, directory) = store()
        val manifest = File(directory, "manifest.json").apply { writeText("{not-json") }

        assertTrue(store.installedStrict().isEmpty())
        assertEquals("[]", manifest.readText())
        assertEquals("{not-json", quarantines(directory).single().readText())
    }

    @Test
    fun `a malformed row does not discard valid rows`() {
        val (store, directory) = store()
        val manifest = File(directory, "manifest.json").apply {
            writeText("[${row("valid")},{\"id\":\"broken\"}]")
        }

        val installed = store.installedStrict()

        assertEquals(listOf("valid"), installed.map { it.id })
        assertTrue(quarantines(directory).isNotEmpty())
        assertFalse(manifest.readText().contains("broken"))
    }

    @Test
    fun `path traversal in a persisted fileName is rejected without blocking recovery`() {
        val (store, directory) = store()
        File(directory, "manifest.json").writeText("[${row("escape", "../../databases/secret.db")}]")

        assertTrue(store.installedStrict().isEmpty())
        assertFalse(File(directory.parentFile, "databases/secret.db").exists())
    }

    @Test
    fun `a validated installed file is recovered after manifest corruption`() {
        val (store, directory) = store()
        val model = File(directory, "speech-model-1700000000000-model.bin").apply {
            writeBytes(ByteArray(32) { it.toByte() })
        }
        File(directory, "manifest.json").writeText("{not-json")

        val recovered = store.installedStrict().single()

        assertEquals("speech-model", recovered.id)
        assertEquals(model.name, recovered.fileName)
        assertEquals(32L, recovered.sizeBytes)
        assertEquals(64, recovered.sha256.length)
        assertEquals(LocalModelFormat.SINGLE_FILE, recovered.format)
        assertTrue(quarantines(directory).isNotEmpty())
        assertTrue(store.installedStrict().any { it.id == recovered.id })
    }

    @Test
    fun `a validated Vosk package is recovered with catalog metadata`() {
        val (store, directory) = store()
        val container = File(directory, "vosk-small-en-us-0.15-1700000000000")
        File(container, "am").mkdirs()
        File(container, "conf").mkdirs()
        File(container, "am/final.mdl").writeBytes(ByteArray(16) { 1 })
        File(container, "conf/model.conf").writeText("sample-rate = 16000")
        File(directory, "manifest.json").writeText("{not-json")

        val recovered = store.installedStrict().single()

        assertEquals("vosk-small-en-us-0.15", recovered.id)
        assertEquals(LocalModelFormat.VOSK_DIRECTORY, recovered.format)
        assertEquals("en-US", recovered.languageTag)
        assertTrue(recovered.displayName.contains("Vosk"))
        assertEquals(container.canonicalFile, store.modelDirectory(recovered)?.canonicalFile)
    }

    @Test
    fun `an unknown directory without a Vosk root is left untouched and not registered`() {
        val (store, directory) = store()
        val unknown = File(directory, "partial-download-1700000000000").apply { mkdirs() }
        File(unknown, "half.bin").writeText("x")
        File(directory, "manifest.json").writeText("{not-json")

        assertTrue(store.installedStrict().isEmpty())
        assertTrue(File(unknown, "half.bin").isFile)
    }

    @Test
    fun `delete remains possible after registry corruption and preserves unrelated files`() {
        val (store, directory) = store()
        val modelFile = File(directory, "valid-1700000000000-valid.bin").apply { writeText("model") }
        val unrelated = File(directory, "keep-me.bin").apply { writeText("keep") }
        File(directory, "manifest.json").writeText("[${row("valid", modelFile.name)},{\"id\":\"broken\"}]")
        val model = store.installedStrict().single()

        assertTrue(store.delete(model))

        assertFalse(modelFile.exists())
        assertTrue(unrelated.isFile)
        assertTrue(store.installedStrict().isEmpty())
    }
    @Test
    fun `every corrupt manifest is preserved in a separate quarantine`() {
        val (store, directory) = store()
        val manifest = File(directory, "manifest.json")
        manifest.writeText("{first")
        store.installedStrict()
        manifest.writeText("{second")
        store.installedStrict()

        val payloads = quarantines(directory).map { it.readText() }

        assertEquals(2, payloads.size)
        assertTrue(payloads.contains("{first"))
        assertTrue(payloads.contains("{second"))
    }

}
