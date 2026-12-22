package com.path.player.security.vault

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VaultExportStagingTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    @Test
    fun `reclaims unleased vault export staging and keeps everything else`() {
        val cache = temporaryFolder.newFolder("cache")
        val crashed = File(cache, "vault-export-111.bin").apply { writeText("decrypted") }
        val live = File(cache, "vault-export-222.bin").apply { writeText("decrypted") }
        val unrelated = File(cache, "os-export-keep.bin").apply { writeText("other") }

        val removed = VaultExportStaging.purgeStale(cache, setOf(live.canonicalPath))

        assertEquals(1, removed)
        assertFalse(crashed.exists())
        assertTrue(live.exists())
        assertTrue(unrelated.exists())
    }

    @Test
    fun `missing cache directory is a no-op`() {
        val missing = File(temporaryFolder.root, "does-not-exist")
        assertEquals(0, VaultExportStaging.purgeStale(missing, emptySet()))
    }

    @Test
    fun `an active lease is never deleted even if the file is stale`() {
        val cache = temporaryFolder.newFolder("cache")
        val leased = File(cache, "vault-export-333.bin").apply { writeText("decrypted") }

        assertEquals(0, VaultExportStaging.purgeStale(cache, setOf(leased.canonicalPath)))
        assertTrue(leased.exists())
    }
}
