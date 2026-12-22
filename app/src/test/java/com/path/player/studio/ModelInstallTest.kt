package com.path.player.studio

import com.path.player.studio.asr.VoskModelArchive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ModelInstallTest {

    private val definition = LocalModelCatalog.definitions.first { it.id == "vosk-small-fa-0.42" }

    // ---- state machine ----

    @Test
    fun `valid install transitions are accepted`() {
        val sequence = listOf(
            ModelInstallPhase.IDLE,
            ModelInstallPhase.PREPARING,
            ModelInstallPhase.DOWNLOADING,
            ModelInstallPhase.VERIFYING,
            ModelInstallPhase.EXTRACTING,
            ModelInstallPhase.INSTALLED
        )
        sequence.zipWithNext().forEach { (from, to) ->
            assertTrue("$from -> $to", ModelInstallStateMachine.canTransition(from, to))
        }
    }

    @Test
    fun `invalid transitions are rejected`() {
        assertFalse(ModelInstallStateMachine.canTransition(ModelInstallPhase.IDLE, ModelInstallPhase.INSTALLED))
        assertFalse(ModelInstallStateMachine.canTransition(ModelInstallPhase.INSTALLED, ModelInstallPhase.DOWNLOADING))
        assertThrows(IllegalArgumentException::class.java) {
            ModelInstallState("m", ModelInstallPhase.IDLE).withPhase(ModelInstallPhase.EXTRACTING)
        }
    }

    @Test
    fun `failed and cancelled can retry`() {
        assertTrue(ModelInstallStateMachine.canTransition(ModelInstallPhase.FAILED, ModelInstallPhase.PREPARING))
        assertTrue(ModelInstallStateMachine.canTransition(ModelInstallPhase.CANCELLED, ModelInstallPhase.PREPARING))
    }

    @Test
    fun `fraction is clamped and null without a total`() {
        val state = ModelInstallState("m", ModelInstallPhase.DOWNLOADING, downloadedBytes = 50, totalBytes = 100)
        assertEquals(0.5f, state.fraction)
        assertEquals(null, ModelInstallState("m", ModelInstallPhase.DOWNLOADING, totalBytes = null).fraction)
    }

    // ---- resume policy ----

    @Test
    fun `resume policy restarts when no range support`() {
        assertEquals(
            DownloadResumePlan.FreshStart,
            ModelDownloadResumePolicy.plan(partialBytes = 100, expectedBytes = 1_000, serverSupportsRange = false)
        )
    }

    @Test
    fun `resume policy resumes a safe partial`() {
        assertEquals(
            DownloadResumePlan.Resume(100),
            ModelDownloadResumePolicy.plan(partialBytes = 100, expectedBytes = 1_000, serverSupportsRange = true)
        )
    }

    @Test
    fun `resume policy restarts an oversized partial and detects completion`() {
        assertEquals(
            DownloadResumePlan.FreshStart,
            ModelDownloadResumePolicy.plan(partialBytes = 1_001, expectedBytes = 1_000, serverSupportsRange = true)
        )
        assertEquals(
            DownloadResumePlan.AlreadyComplete,
            ModelDownloadResumePolicy.plan(partialBytes = 1_000, expectedBytes = 1_000, serverSupportsRange = true)
        )
    }

    // ---- catalog ----

    @Test
    fun `catalog offers official https persian and english models`() {
        val ids = LocalModelCatalog.downloadable.map { it.id }.toSet()
        assertTrue("vosk-small-fa-0.42" in ids)
        assertTrue("vosk-small-en-us-0.15" in ids)
        LocalModelCatalog.downloadable.forEach { model ->
            assertTrue(model.downloadUrl!!.startsWith("https://"))
            assertTrue(model.downloadUrl!!.startsWith("https://alphacephei.com/vosk/models/"))
            assertTrue(model.license == "Apache-2.0")
            assertTrue(model.approximateInstalledBytes >= model.approximateSizeBytes)
            assertFalse(model.capabilities.contains("ترجمهٔ"))
        }
    }

    @Test
    fun `storage estimate multiplies installed size`() {
        val estimate = LocalModelCatalog.storageEstimateBytes(definition, copies = 2)
        assertEquals(definition.approximateInstalledBytes * 2, estimate)
    }

    // ---- archive validation ----

    @Test
    fun `validateArchive accepts a vosk layout and rejects junk`() {
        val root = tempDir("os-validate")
        try {
            val good = File(root, "good.zip")
            writeZip(
                good,
                mapOf(
                    "m/am/final.mdl" to ByteArray(4),
                    "m/conf/model.conf" to ByteArray(4),
                    "m/graph/Gr.fst" to ByteArray(4)
                )
            )
            VoskModelArchive.validateArchive(good)

            val bad = File(root, "bad.zip")
            writeZip(bad, mapOf("notes.txt" to "hi".toByteArray()))
            assertThrows(IllegalArgumentException::class.java) { VoskModelArchive.validateArchive(bad) }
        } finally {
            root.deleteRecursively()
        }
    }

    // ---- installer orchestration with fakes ----

    @Test
    fun `install runs through every phase and removes the archive`() = runBlocking {
        val root = tempDir("os-install-ok")
        try {
            val sink = FakeSink(root)
            val source = FakeSource { destination ->
                writeValidModelZip(destination)
            }
            val installer = ModelInstaller(sink, source, File(root, "downloads"))
            val phases = mutableListOf<ModelInstallPhase>()

            val installed = installer.install(definition, onState = { state ->
                if (phases.lastOrNull() != state.phase) phases += state.phase
            })

            assertEquals(definition.id, installed.id)
            assertEquals(
                listOf(
                    ModelInstallPhase.PREPARING,
                    ModelInstallPhase.DOWNLOADING,
                    ModelInstallPhase.VERIFYING,
                    ModelInstallPhase.EXTRACTING,
                    ModelInstallPhase.INSTALLED
                ),
                phases
            )
            assertEquals(1, sink.imports)
            assertFalse(installer.hasPartialDownload(definition.id))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `cancelled download keeps the partial for resume`() = runBlocking {
        val root = tempDir("os-install-cancel")
        try {
            val sink = FakeSink(root)
            val source = FakeSource { destination ->
                destination.writeBytes(ByteArray(128))
                throw CancellationException("cancelled")
            }
            val installer = ModelInstaller(sink, source, File(root, "downloads"))
            var last: ModelInstallState? = null

            assertThrows(CancellationException::class.java) {
                runBlocking { installer.install(definition, onState = { last = it }) }
            }
            assertEquals(ModelInstallPhase.CANCELLED, last?.phase)
            assertTrue(installer.hasPartialDownload(definition.id))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `network failure keeps the partial for a safe retry`() = runBlocking {
        val root = tempDir("os-install-net")
        try {
            val sink = FakeSink(root)
            val source = FakeSource { destination ->
                destination.writeBytes(ByteArray(64))
                throw IOException("network down")
            }
            val installer = ModelInstaller(sink, source, File(root, "downloads"))
            var last: ModelInstallState? = null

            assertThrows(IOException::class.java) {
                runBlocking { installer.install(definition, onState = { last = it }) }
            }
            assertEquals(ModelInstallPhase.FAILED, last?.phase)
            assertTrue(installer.hasPartialDownload(definition.id))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `corrupt archive is deleted and not activated`() = runBlocking {
        val root = tempDir("os-install-corrupt")
        try {
            val sink = FakeSink(root)
            val source = FakeSource { destination ->
                writeZip(destination, mapOf("junk.txt" to "x".toByteArray()))
            }
            val installer = ModelInstaller(sink, source, File(root, "downloads"))
            var last: ModelInstallState? = null

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { installer.install(definition, onState = { last = it }) }
            }
            assertEquals(ModelInstallPhase.FAILED, last?.phase)
            assertEquals(0, sink.imports)
            assertFalse(installer.hasPartialDownload(definition.id))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `insufficient storage fails before downloading`() = runBlocking {
        val root = tempDir("os-install-space")
        try {
            val sink = FakeSink(root, available = 0L)
            var downloads = 0
            val source = FakeSource { destination ->
                downloads++
                writeValidModelZip(destination)
            }
            val installer = ModelInstaller(sink, source, File(root, "downloads"))

            assertThrows(IllegalStateException::class.java) {
                runBlocking { installer.install(definition, onState = {}) }
            }
            assertEquals(0, downloads)
            assertEquals(0, sink.imports)
        } finally {
            root.deleteRecursively()
        }
    }

    // ---- bounded download copy ----

    @Test
    fun `bounded copy stops at the byte ceiling instead of filling storage`() {
        val body = ByteArray(100_000) { 1 }
        val output = java.io.ByteArrayOutputStream()
        assertThrows(IOException::class.java) {
            copyBoundedDownload(
                input = java.io.ByteArrayInputStream(body),
                output = output,
                initialBytes = 0L,
                maxBytes = 10_000L,
                shouldCancel = { false },
                onProgress = {}
            )
        }
        assertTrue(output.size() <= 10_000)
    }

    @Test
    fun `bounded copy completes within the ceiling and reports the final size`() {
        val body = ByteArray(4_096) { 2 }
        val output = java.io.ByteArrayOutputStream()
        var last = -1L
        val written = copyBoundedDownload(
            input = java.io.ByteArrayInputStream(body),
            output = output,
            initialBytes = 0L,
            maxBytes = 10_000L,
            shouldCancel = { false },
            onProgress = { last = it }
        )
        assertEquals(4_096L, written)
        assertEquals(4_096L, last)
        assertEquals(4_096, output.size())
    }

    @Test
    fun `bounded copy honours cancellation`() {
        val output = java.io.ByteArrayOutputStream()
        assertThrows(CancellationException::class.java) {
            copyBoundedDownload(
                input = java.io.ByteArrayInputStream(ByteArray(1_024) { 1 }),
                output = output,
                initialBytes = 0L,
                maxBytes = 10_000L,
                shouldCancel = { true },
                onProgress = {}
            )
        }
        assertEquals(0, output.size())
    }

    private class FakeSource(private val writer: (File) -> Unit) : ModelArchiveSource {
        override suspend fun download(
            definition: ModelDefinition,
            destination: File,
            onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
            shouldCancel: () -> Boolean
        ): File {
            destination.parentFile?.mkdirs()
            writer(destination)
            onProgress(destination.length(), destination.length())
            return destination
        }
    }

    private class FakeSink(
        private val root: File,
        private val available: Long = Long.MAX_VALUE
    ) : ModelInstallSink {
        var imports = 0
        override fun availableSpaceBytes(): Long = available
        override fun modelDirectoryRoot(): File = File(root, "models")
        override fun importArchive(
            archiveFile: File,
            definition: ModelDefinition,
            onProgress: (copiedBytes: Long, totalBytes: Long?) -> Unit,
            shouldCancel: () -> Boolean
        ): InstalledLocalModel {
            imports++
            onProgress(archiveFile.length(), archiveFile.length())
            return InstalledLocalModel(
                id = definition.id,
                kind = definition.kind,
                displayName = definition.displayName,
                fileName = "${definition.id}/model",
                sizeBytes = archiveFile.length(),
                sha256 = "a".repeat(64),
                importedAtMs = 1L,
                format = LocalModelFormat.VOSK_DIRECTORY,
                languageTag = definition.languageTag
            )
        }
    }

    private fun writeValidModelZip(target: File) {
        writeZip(
            target,
            mapOf(
                "vosk-model/am/final.mdl" to ByteArray(32),
                "vosk-model/conf/model.conf" to ByteArray(8),
                "vosk-model/graph/Gr.fst" to ByteArray(16)
            )
        )
    }

    private fun writeZip(target: File, entries: Map<String, ByteArray>) {
        target.parentFile?.mkdirs()
        ZipOutputStream(FileOutputStream(target)).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    private fun tempDir(prefix: String): File {
        val directory = File.createTempFile(prefix, "")
        directory.delete()
        directory.mkdirs()
        return directory
    }
}
