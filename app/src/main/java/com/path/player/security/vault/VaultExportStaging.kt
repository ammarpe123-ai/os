package com.path.player.security.vault

import java.io.File

/**
 * Reclaims decrypted export staging left in the app cache.
 *
 * A vault export decrypts into an app-private cache file so a mid-stream failure cannot
 * truncate the document the user picked. The normal path deletes that file, but a process
 * death between staging and deletion would otherwise leave decrypted vault plaintext in the
 * cache until the generic cache cleaner runs. Any staged file that is not leased by a live
 * export is therefore reclaimed the next time the vault is opened.
 */
object VaultExportStaging {
    const val PREFIX = "vault-export-"

    fun purgeStale(cacheDir: File, activePaths: Set<String>): Int {
        if (!cacheDir.isDirectory) return 0
        var removed = 0
        cacheDir.listFiles()?.forEach { file ->
            if (!file.isFile || !file.name.startsWith(PREFIX)) return@forEach
            val canonical = runCatching { file.canonicalPath }.getOrNull()
            if (canonical != null && canonical in activePaths) return@forEach
            if (file.delete()) removed++
        }
        return removed
    }
}
