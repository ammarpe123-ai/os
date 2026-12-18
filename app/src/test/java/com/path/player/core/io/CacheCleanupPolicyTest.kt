package com.path.player.core.io

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class CacheCleanupPolicyTest {
    private val now = 1_700_000_000_000L

    @Test
    fun `an active owned file is kept even when stale`() {
        assertEquals(
            CacheEntryDisposition.KEEP_ACTIVE,
            CacheCleanupPolicy.classify("transcode-1.mp4", now - 48 * 3_600_000L, now, active = true)
        )
    }

    @Test
    fun `a stale owned file is eligible`() {
        assertEquals(
            CacheEntryDisposition.DELETE_STALE,
            CacheCleanupPolicy.classify("os-export-1.mp4", now - 48 * 3_600_000L, now, active = false)
        )
    }

    @Test
    fun `a fresh owned file is kept`() {
        assertEquals(
            CacheEntryDisposition.KEEP_FRESH,
            CacheCleanupPolicy.classify("vault-export-1.bin", now - 1_000L, now, active = false)
        )
    }

    @Test
    fun `an unknown file is never cleared`() {
        assertEquals(
            CacheEntryDisposition.KEEP_UNKNOWN,
            CacheCleanupPolicy.classify("someone-elses.cache", now - 100 * 3_600_000L, now, active = false)
        )
    }

    @Test
    fun `only stale unleased owned files are returned for deletion`() {
        val root = Files.createTempDirectory("cache-policy").toFile()
        val stale = File(root, "transcode-stale.mp4").apply {
            writeText("x")
            setLastModified(now - 48 * 3_600_000L)
        }
        val active = File(root, "os-export-active.mp4").apply {
            writeText("x")
            setLastModified(now - 48 * 3_600_000L)
        }
        val fresh = File(root, "vault-export-fresh.bin").apply {
            writeText("x")
            setLastModified(now - 1_000L)
        }
        val unknown = File(root, "other.cache").apply {
            writeText("x")
            setLastModified(now - 48 * 3_600_000L)
        }
        CacheLeaseRegistry.acquire(active)
        try {
            val eligible = CacheCleanupPolicy.eligibleFiles(
                root = root,
                activePaths = CacheLeaseRegistry.activePaths(),
                nowMs = now
            )
            assertEquals(listOf(stale.canonicalFile), eligible.map { it.canonicalFile })
            assertTrue(active.isFile)
            assertTrue(fresh.isFile)
            assertTrue(unknown.isFile)
            assertFalse(CacheLeaseRegistry.isActive(stale))
        } finally {
            CacheLeaseRegistry.release(active)
        }
    }
}
