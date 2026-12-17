package com.path.player.studio

import com.path.player.core.io.AtomicFileWriter
import java.io.File
import java.io.IOException

/**
 * Replaces a set of JSON transcript files as one recoverable operation. Every previous
 * file is moved aside before its replacement is written; a failure deletes the new
 * files and restores all backups, so a partial replace never becomes visible.
 */
internal object TranscriptFileSet {
    fun replace(directory: File, contents: Map<File, String>) {
        directory.mkdirs()
        val backups = LinkedHashMap<File, File>()
        val written = ArrayList<File>()
        try {
            contents.forEach { (target, text) ->
                require(target.parentFile == directory) {
                    "Transcript files must live directly in the transcript directory."
                }
                if (target.isFile) {
                    val backup = File(directory, target.name + ".bak")
                    backup.delete()
                    if (!target.renameTo(backup)) {
                        throw IOException("ذخیرهٔ نسخهٔ قبلی زیرنویس ناموفق بود.")
                    }
                    backups[target] = backup
                }
                AtomicFileWriter.writeText(target, text)
                written += target
            }
        } catch (failure: Throwable) {
            written.forEach { it.delete() }
            backups.forEach { (target, backup) ->
                if (backup.exists()) {
                    if (!backup.renameTo(target)) {
                        // Keep the backup if the fallback copy fails; deleting it here would
                        // destroy the only remaining copy of the previous transcript.
                        runCatching { backup.copyTo(target, overwrite = true) }
                            .onSuccess { backup.delete() }
                    }
                }
            }
            throw if (failure is IOException) failure else IOException("ذخیرهٔ زیرنویس‌ها ناموفق بود.", failure)
        }
        backups.values.forEach { it.delete() }
        val keep = contents.keys.mapTo(HashSet()) { it.name }
        directory.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".json") && file.name !in keep) file.delete()
        }
    }
}
