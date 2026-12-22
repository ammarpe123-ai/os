package com.path.player.security.vault

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import javax.crypto.SecretKey
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VaultRepositoryTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun repository(
        provider: VaultKeyProvider = SoftwareVaultKeyProvider(),
        root: File = temporaryFolder.newFolder()
    ) = VaultRepository(root, provider, clock = { 1_700_000_000_000L })

    @Test
    fun `imports, lists and exports the exact plaintext`() {
        val repository = repository()
        val payload = ByteArray(120_000) { (it * 7 % 256).toByte() }
        val item = repository.import(ByteArrayInputStream(payload), "clip.mp4", "video/mp4")

        assertEquals("clip.mp4", item.displayName)
        assertEquals(payload.size.toLong(), item.plaintextSizeBytes)
        assertEquals(1, repository.list().size)

        val output = ByteArrayOutputStream()
        assertTrue(repository.export(item.id, output))
        assertArrayEquals(payload, output.toByteArray())
        assertTrue(repository.verify(item.id))
    }

    @Test
    fun `metadata survives a new repository instance`() {
        val root = temporaryFolder.newFolder()
        val provider = SoftwareVaultKeyProvider()
        val first = repository(provider, root)
        val item = first.import(ByteArrayInputStream(ByteArray(2048)), "film.mkv", "video/x-matroska")

        val second = repository(provider, root)
        val listed = second.list()
        assertEquals(1, listed.size)
        assertEquals(item.id, listed.first().id)
        assertEquals("film.mkv", listed.first().displayName)
    }

    @Test
    fun `an unindexed ciphertext orphan is reclaimed without touching indexed items`() {
        val root = temporaryFolder.newFolder()
        val repository = repository(root = root)
        val item = repository.import(ByteArrayInputStream(ByteArray(256)), "keep.mp4", null)
        val orphan = File(root, "orphan.osv").apply { writeBytes(ByteArray(32)) }

        assertEquals(1, repository.list().size)
        assertTrue(repository.fileFor(item.id).isFile)
        assertFalse(orphan.exists())
    }

    @Test
    fun `deleting removes the blob and the index entry`() {
        val repository = repository()
        val item = repository.import(ByteArrayInputStream(ByteArray(4096)), "a.mp4", null)
        assertTrue(repository.fileFor(item.id).isFile)
        assertTrue(repository.delete(item.id))
        assertFalse(repository.fileFor(item.id).exists())
        assertTrue(repository.list().isEmpty())
    }

    @Test
    fun `a failed marker rename keeps the item indexed`() {
        val root = temporaryFolder.newFolder()
        val repository = repository(root = root)
        val item = repository.import(ByteArrayInputStream(ByteArray(128)), "keep.mp4", null)
        val blocker = File(root, "${item.id}.osv.deleting").apply { mkdirs() }
        File(blocker, "occupied").writeText("x")

        assertFalse(repository.delete(item.id))
        assertEquals(listOf(item.id), repository.list().map { it.id })
        assertTrue(repository.fileFor(item.id).isFile)
    }

    @Test
    fun `tampering is detected by verify and export fails`() {
        val repository = repository()
        val item = repository.import(ByteArrayInputStream(ByteArray(10_000) { it.toByte() }), "b.mp4", null)
        RandomAccessFile(repository.fileFor(item.id), "rw").use { raf ->
            raf.seek(VaultFormat.HEADER_SIZE + 32L)
            val value = raf.read()
            raf.seek(VaultFormat.HEADER_SIZE + 32L)
            raf.write(value xor 0x02)
        }
        assertFalse(repository.verify(item.id))
        assertThrows(Exception::class.java) {
            repository.export(item.id, ByteArrayOutputStream())
        }
    }

    @Test
    fun `invalid ids are rejected`() {
        val repository = repository()
        assertFalse(repository.delete("../escape"))
        assertEquals(null, repository.openReader("../escape"))
        assertThrows(IllegalArgumentException::class.java) { repository.fileFor("bad/id") }
    }

    @Test
    fun `a failing key provider makes the vault unavailable`() {
        val repository = repository(provider = object : VaultKeyProvider {
            override fun contentKey(): SecretKey = throw VaultUnavailableException("no keystore")
        })
        assertFalse(repository.isAvailable())
        assertThrows(VaultUnavailableException::class.java) {
            repository.import(ByteArrayInputStream(ByteArray(10)), "x.mp4", null)
        }
    }

    @Test
    fun `totals reflect stored items`() {
        val repository = repository()
        repository.import(ByteArrayInputStream(ByteArray(1000)), "one.mp4", null)
        repository.import(ByteArrayInputStream(ByteArray(2000)), "two.mp4", null)
        assertEquals(3000L, repository.totalPlaintextBytes())
        assertTrue(repository.totalCiphertextBytes() > 3000L)
    }

    @Test
    fun `blank names fall back to a safe default`() {
        val repository = repository()
        val item = repository.import(ByteArrayInputStream(ByteArray(10)), "   ", null)
        assertEquals("video", item.displayName)
    }

    @Test
    fun `a corrupt index is reported and never overwritten`() {
        val root = temporaryFolder.newFolder()
        val index = File(root, VaultRepository.INDEX_FILE)
        index.writeText("{not json")
        val repository = repository(root = root)
        assertThrows(VaultUnavailableException::class.java) { repository.list() }
        assertThrows(VaultUnavailableException::class.java) {
            repository.import(ByteArrayInputStream(ByteArray(10)), "x.mp4", null)
        }
        assertEquals("{not json", index.readText())
        assertTrue(root.listFiles().orEmpty().none { it.extension == "osv" })
    }

    @Test
    fun `an interrupted delete is restored when the index still lists the item`() {
        val root = temporaryFolder.newFolder()
        val repository = repository(root = root)
        val item = repository.import(ByteArrayInputStream(ByteArray(512)), "keep.mp4", null)
        val blob = repository.fileFor(item.id)
        val marker = File(root, "${item.id}.osv.deleting")
        assertTrue(blob.renameTo(marker))

        assertEquals(1, repository.list().size)
        assertTrue(blob.isFile)
        assertFalse(marker.exists())
    }

    @Test
    fun `a committed delete marker is cleaned without touching indexed items`() {
        val root = temporaryFolder.newFolder()
        val repository = repository(root = root)
        val item = repository.import(ByteArrayInputStream(ByteArray(512)), "gone.mp4", null)
        val marker = File(root, "${item.id}.osv.deleting")
        assertTrue(repository.fileFor(item.id).renameTo(marker))
        File(root, VaultRepository.INDEX_FILE).writeText("""{"version":1,"items":[]}""")

        assertTrue(repository.list().isEmpty())
        assertFalse(marker.exists())
    }

    @Test
    fun `partial index corruption never deletes ciphertext during reconciliation`() {
        val root = temporaryFolder.newFolder()
        val repository = repository(root = root)
        val item = repository.import(ByteArrayInputStream(ByteArray(512)), "keep.mp4", null)
        val victim = File(root, "victim.osv").apply { writeBytes(ByteArray(64)) }
        File(root, VaultRepository.INDEX_FILE).writeText(
            """{"version":1,"items":[{"id":"${item.id}","name":"keep.mp4","size":512,"created":1},{"name":"broken"}]}"""
        )

        assertThrows(VaultUnavailableException::class.java) { repository.list() }
        assertTrue(repository.fileFor(item.id).isFile)
        assertTrue(victim.isFile)
    }

    @Test
    fun `open reader exposes the plaintext length`() {
        val repository = repository()
        val item = repository.import(ByteArrayInputStream(ByteArray(5000)), "c.mp4", null)
        val reader = repository.openReader(item.id)
        assertNotNull(reader)
        reader!!.use { assertEquals(5000L, it.plaintextLength) }
    }

    @Test
    fun `unsupported index version is rejected before orphan cleanup`() {
        val root = temporaryFolder.newFolder()
        val repository = repository(root = root)
        val item = repository.import(ByteArrayInputStream(ByteArray(128)), "keep.mp4", null)
        File(root, VaultRepository.INDEX_FILE).writeText(
            """{"version":99,"items":[{"id":"${item.id}","name":"keep.mp4","size":128,"created":1}]}"""
        )

        assertThrows(VaultUnavailableException::class.java) { repository.list() }
        assertTrue(repository.fileFor(item.id).isFile)
    }

    @Test
    fun `an item whose ciphertext disappeared is dropped from the list and totals`() {
        val root = temporaryFolder.newFolder()
        val repository = repository(root = root)
        val lost = repository.import(ByteArrayInputStream(ByteArray(512)), "lost.mp4", null)
        val kept = repository.import(ByteArrayInputStream(ByteArray(256)), "kept.mp4", null)
        // Simulate ciphertext loss without the index knowing (e.g. external storage failure).
        assertTrue(repository.fileFor(lost.id).delete())

        assertEquals(listOf(kept.id), repository.list().map { it.id })
        assertEquals(256L, repository.totalPlaintextBytes())
        assertEquals(null, repository.openReader(lost.id))
        // Reconcile must also prune the stale entry so a later import cannot resurrect it.
        repository.import(ByteArrayInputStream(ByteArray(64)), "new.mp4", null)
        assertTrue(repository.list().none { it.id == lost.id })
    }

    @Test
    fun `an item with a delete marker is kept even when the ciphertext path is empty`() {
        val root = temporaryFolder.newFolder()
        val repository = repository(root = root)
        val item = repository.import(ByteArrayInputStream(ByteArray(256)), "keep.mp4", null)
        // Crash after the rename-to-marker step but before the index commit.
        assertTrue(repository.fileFor(item.id).renameTo(File(root, "${item.id}.osv.deleting")))

        assertEquals(listOf(item.id), repository.list().map { it.id })
        assertTrue(repository.fileFor(item.id).isFile)
        assertFalse(File(root, "${item.id}.osv.deleting").exists())
    }

    @Test
    fun `stale atomic index temp files are reclaimed`() {
        val root = temporaryFolder.newFolder()
        val repository = repository(root = root)
        repository.import(ByteArrayInputStream(ByteArray(64)), "keep.mp4", null)
        // AtomicFileWriter stages "<target>.<random>.tmp"; an interrupted write leaves it.
        val stale = File(root, "index.json.987654321.tmp").apply { writeText("{\"version\":1}") }
        val legacy = File(root, "index.json.tmp").apply { writeText("{}") }

        repository.list()

        assertFalse(stale.exists())
        assertFalse(legacy.exists())
    }
}
