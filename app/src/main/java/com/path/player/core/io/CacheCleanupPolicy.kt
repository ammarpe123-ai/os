package com.path.player.core.io

import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Process-wide leases for cache files that are still being written or displayed.
 *
 * A lease is intentionally in-memory: process death ends every operation, and the cleanup
 * policy's age threshold then treats the orphaned file as recoverable stale data.
 */
object CacheLeaseRegistry {
    private val active = ConcurrentHashMap.newKeySet<String>()

    fun acquire(file: File): String? = canonical(file)?.also { active.add(it) }

    fun release(file: File) {
        canonical(file)?.let { active.remove(it) }
    }

    fun isActive(file: File): Boolean = canonical(file)?.let { it in active } == true

    fun activePaths(): Set<String> = active.toSet()

    private fun canonical(file: File): String? =
        runCatching { file.canonicalPath }.getOrNull()
}

enum class CacheEntryDisposition {
    DELETE_STALE,
    KEEP_ACTIVE,
    KEEP_FRESH,
    KEEP_UNKNOWN
}

/**
 * Only app-owned temporary files may be cleared. Unknown cache entries are preserved because
 * another subsystem may own them, and active leases are always preserved regardless of age.
 */
object CacheCleanupPolicy {
    val OWNED_PREFIXES = listOf("transcode-", "os-export-", "vault-export-", "os-audio-")
    const val STALE_AFTER_MS = 24L * 60L * 60L * 1000L

    fun classify(
        fileName: String,
        lastModifiedMs: Long,
        nowMs: Long,
        active: Boolean,
        staleAfterMs: Long = STALE_AFTER_MS
    ): CacheEntryDisposition {
        if (OWNED_PREFIXES.none { fileName.startsWith(it) }) return CacheEntryDisposition.KEEP_UNKNOWN
        if (active) return CacheEntryDisposition.KEEP_ACTIVE
        val age = (nowMs - lastModifiedMs).coerceAtLeast(0L)
        return if (age >= staleAfterMs) CacheEntryDisposition.DELETE_STALE else CacheEntryDisposition.KEEP_FRESH
    }

    fun eligibleFiles(
        root: File,
        activePaths: Set<String>,
        nowMs: Long,
        staleAfterMs: Long = STALE_AFTER_MS
    ): List<File> {
        if (!root.isDirectory) return emptyList()
        return root.walkTopDown()
            .filter { it.isFile }
            .filter { file ->
                val canonical = runCatching { file.canonicalPath }.getOrNull()
                classify(
                    fileName = file.name,
                    lastModifiedMs = file.lastModified(),
                    nowMs = nowMs,
                    active = canonical != null && canonical in activePaths,
                    staleAfterMs = staleAfterMs
                ) == CacheEntryDisposition.DELETE_STALE
            }
            .toList()
    }
}
