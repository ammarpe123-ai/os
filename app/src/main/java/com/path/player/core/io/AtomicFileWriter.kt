package com.path.player.core.io

import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Replaces a file through a synced temporary file and a rename.
 *
 * The destination is never truncated in place: a failed write leaves the previous
 * contents intact. On filesystems where rename cannot replace an existing file, the
 * old file is moved aside first and restored if the swap fails.
 */
object AtomicFileWriter {

    fun write(target: File, bytes: ByteArray) {
        val parent = target.parentFile ?: throw IOException("File has no parent directory.")
        parent.mkdirs()
        val temporary = File(parent, target.name + ".tmp")
        try {
            FileOutputStream(temporary).use { output ->
                output.write(bytes)
                output.flush()
                output.fd.sync()
            }
            replace(temporary, target)
        } catch (failure: Throwable) {
            temporary.delete()
            throw if (failure is IOException) failure else IOException("Atomic write failed.", failure)
        }
    }

    fun writeText(target: File, text: String) = write(target, text.toByteArray(Charsets.UTF_8))

    private fun replace(temporary: File, target: File) {
        if (temporary.renameTo(target)) return
        val backup = File(target.parentFile, target.name + ".bak")
        backup.delete()
        val hadTarget = target.exists()
        if (hadTarget && !target.renameTo(backup)) {
            throw IOException("Could not preserve the previous file before replacement.")
        }
        if (!temporary.renameTo(target)) {
            if (hadTarget) backup.renameTo(target)
            throw IOException("Could not move the new file into place.")
        }
        if (hadTarget) backup.delete()
    }
}
