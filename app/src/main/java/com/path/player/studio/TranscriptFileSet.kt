package com.path.player.studio

import com.path.player.core.io.AtomicFileWriter
import java.io.File
import java.io.IOException
import org.json.JSONArray
import org.json.JSONObject

/**
 * Replaces a set of JSON transcript files as one recoverable operation. Every previous
 * file is moved aside before its replacement is written; a failure deletes the new
 * files and restores all backups, so a partial replace never becomes visible.
 *
 * A durable journal is written before the first mutation. If the process dies mid-batch,
 * [recover] rolls the whole batch back to the previous files instead of leaving a mix of
 * old and new transcripts. A `null` value means "keep this file exactly as it is".
 */
internal object TranscriptFileSet {
    private const val JOURNAL_NAME = ".replace-journal"

    /**
     * Restores a replace interrupted by process death. The journal is authoritative: every
     * entry with a previous file is restored from `.json.bak` when that backup exists, and
     * newly created files are removed. Entries that were never reached keep their old file.
     */
    fun recover(directory: File) {
        if (!directory.isDirectory) return
        recoverJournal(directory)
        directory.listFiles()?.forEach { backup ->
            if (!backup.isFile || !backup.name.endsWith(".json.bak")) return@forEach
            val target = File(directory, backup.name.removeSuffix(".bak"))
            if (target.exists()) {
                backup.delete()
                return@forEach
            }
            restore(backup, target)
        }
    }

    private fun recoverJournal(directory: File) {
        val journal = File(directory, JOURNAL_NAME)
        if (!journal.isFile) return
        val entries = runCatching {
            val array = JSONArray(journal.readText(Charsets.UTF_8))
            val list = ArrayList<Pair<String, Boolean>>(array.length())
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index)
                    ?: error("Journal entry is not an object.")
                val name = item.optString("name")
                require(
                    name.isNotBlank() && name != "." && name != ".." &&
                        !name.contains('/') && !name.contains('\\')
                ) {
                    "Journal entry has an unsafe name."
                }
                list += name to item.optBoolean("hadPrevious", false)
            }
            list
        }.getOrNull()
        if (entries == null) {
            // Never guess against a corrupt journal; preserve every file and backup. Move the
            // journal aside so the next replace cannot silently overwrite the evidence.
            val quarantine = File(
                directory,
                "$JOURNAL_NAME.corrupt-${System.currentTimeMillis()}"
            )
            journal.renameTo(quarantine)
            return
        }
        var allRestored = true
        entries.forEach { (name, hadPrevious) ->
            val target = File(directory, name)
            val backup = File(directory, name + ".bak")
            if (hadPrevious) {
                if (backup.isFile) {
                    target.delete()
                    if (!restore(backup, target)) allRestored = false
                }
            } else {
                target.delete()
            }
        }
        if (allRestored) journal.delete()
    }

    private fun restore(backup: File, target: File): Boolean {
        if (backup.renameTo(target)) return true
        return runCatching { backup.copyTo(target, overwrite = true) }
            .onSuccess { backup.delete() }
            .isSuccess
    }

    fun replace(directory: File, contents: Map<File, String?>) {
        directory.mkdirs()
        recover(directory)
        val entries = contents.filterValues { it != null }
        val journalEntries = entries.map { (target, _) ->
            JSONObject()
                .put("name", target.name)
                .put("hadPrevious", target.isFile)
        }
        AtomicFileWriter.writeText(
            File(directory, JOURNAL_NAME),
            JSONArray(journalEntries).toString()
        )
        val backups = LinkedHashMap<File, File>()
        val written = ArrayList<File>()
        try {
            entries.forEach { (target, text) ->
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
                AtomicFileWriter.writeText(target, text!!)
                written += target
            }
        } catch (failure: Throwable) {
            written.forEach { it.delete() }
            var allRestored = true
            backups.forEach { (target, backup) ->
                if (backup.exists() && !restore(backup, target)) allRestored = false
            }
            if (allRestored) File(directory, JOURNAL_NAME).delete()
            throw if (failure is IOException) failure else IOException("ذخیرهٔ زیرنویس‌ها ناموفق بود.", failure)
        }
        // The journal is the commit marker. Do not remove the old backups until it is gone:
        // if deletion fails, the next start must still be able to choose the old set.
        if (!File(directory, JOURNAL_NAME).delete()) {
            throw IOException("ثبت نهایی جایگزینی زیرنویس‌ها ناموفق بود.")
        }
        backups.values.forEach { it.delete() }
        val keep = contents.keys.mapTo(HashSet()) { it.name }
        directory.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".json") && file.name !in keep) file.delete()
        }
    }
}
