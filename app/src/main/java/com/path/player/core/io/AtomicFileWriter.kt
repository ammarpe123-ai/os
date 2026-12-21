package com.path.player.core.io

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

/**
 * Replaces a file through a synced temporary file and a rename.
 *
 * The destination is never truncated in place: a failed write leaves the previous
 * contents intact. Each writer uses a unique temporary name so two writers for the
 * same target cannot corrupt each other's staging file. On filesystems where rename
 * cannot replace an existing file, the old file is moved aside first and restored if
 * the swap fails; [recoverInterruptedSwap] repairs a swap interrupted by process death.
 */
object AtomicFileWriter {

    /** Test seam for staging failures; production always creates a unique temporary file. */
    internal var temporaryFileFactory: (target: File, parent: File) -> File = { target, parent ->
        File.createTempFile(target.name.padEnd(3, '_') + ".", ".tmp", parent)
    }

    @Synchronized
    fun write(target: File, bytes: ByteArray) {
        val parent = target.parentFile ?: throw IOException("File has no parent directory.")
        if (!parent.exists() && !parent.mkdirs()) {
            throw IOException("Could not create the parent directory.")
        }
        recoverInterruptedSwap(target)
        val temporary = temporaryFileFactory(target, parent)
        try {
            FileOutputStream(temporary).use { output ->
                output.write(bytes)
                output.flush()
                output.fd.sync()
            }
            replace(temporary, target)
            syncDirectory(parent)
        } catch (failure: Throwable) {
            temporary.delete()
            throw if (failure is IOException) failure else IOException("Atomic write failed.", failure)
        }
    }

    fun writeText(target: File, text: String) = write(target, text.toByteArray(Charsets.UTF_8))

    /**
     * The fallback swap below is only used on filesystems where rename cannot replace an
     * existing file. A process death between its two renames leaves the previous contents
     * in `.swap-bak`; restore that copy before the next write so it is never lost.
     */
    private fun recoverInterruptedSwap(target: File) {
        val swap = File(target.parentFile, target.name + ".swap-bak")
        if (target.exists()) {
            swap.delete()
            return
        }
        if (swap.isFile && !swap.renameTo(target)) {
            throw IOException("Could not recover the previous file after an interrupted swap.")
        }
    }

    private fun replace(temporary: File, target: File) {
        if (temporary.renameTo(target)) return
        val backup = File(target.parentFile, target.name + ".swap-bak")
        backup.delete()
        val hadTarget = target.exists()
        if (hadTarget && !target.renameTo(backup)) {
            throw IOException("Could not preserve the previous file before replacement.")
        }
        if (!temporary.renameTo(target)) {
            val restored = !hadTarget || backup.renameTo(target)
            throw IOException(
                if (restored) "Could not move the new file into place."
                else "Could not move the new file into place or restore ${backup.path}."
            )
        }
        if (hadTarget) backup.delete()
    }

    private fun syncDirectory(directory: File) {
        // Directory fsync is not supported on every filesystem/Android API level.
        runCatching {
            FileChannel.open(directory.toPath(), StandardOpenOption.READ).use { it.force(true) }
        }
    }
}
