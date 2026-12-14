package com.path.player.studio.asr

import java.io.BufferedInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.CancellationException
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

data class ExtractedVoskModel(
    val relativeRoot: String,
    val totalBytes: Long,
    val sha256: String,
    val entryCount: Int
)

/**
 * Extracts a user-supplied Vosk model archive into app-private storage.
 *
 * The official Vosk distribution ships models as ZIP files whose top-level
 * folder contains am/final.mdl, conf/model.conf and graph/Gr.fst (or HCLG.fst).
 * This extractor enforces that layout, rejects path traversal and bounds the
 * uncompressed size so a malicious archive cannot fill the device.
 */
object VoskModelArchive {
    const val MAX_EXTRACTED_BYTES = 2L * 1024L * 1024L * 1024L
    const val MAX_ENTRIES = 300_000

    /**
     * Pre-flight check on a downloaded archive before extraction. Confirms the ZIP opens,
     * rejects unsafe entry names, bounds entry count and declared size, and requires the
     * Vosk model layout. Throws [IllegalArgumentException] for an invalid archive so the
     * caller can delete a corrupt partial download instead of resuming from it.
     */
    fun validateArchive(archive: File) {
        require(archive.isFile && archive.length() > 0L) { "آرشیو مدل خالی یا ناموجود است." }
        var entries = 0
        var declaredBytes = 0L
        var hasAcousticModel = false
        var hasConfig = false
        var hasGraph = false
        try {
            ZipFile(archive).use { zip ->
                val iterator = zip.entries()
                while (iterator.hasMoreElements()) {
                    val entry = iterator.nextElement()
                    entries++
                    if (entries > MAX_ENTRIES) {
                        throw IllegalArgumentException("آرشیو مدل تعداد فایل بیش از حد مجاز دارد.")
                    }
                    val normalized = normalizeEntryName(entry.name)
                    if (!entry.isDirectory) {
                        declaredBytes += entry.size.coerceAtLeast(0L)
                        if (declaredBytes > MAX_EXTRACTED_BYTES) {
                            throw IllegalArgumentException("حجم مدل استخراج‌شده بیش از سقف ۲ گیگابایت است.")
                        }
                    }
                    when {
                        normalized.endsWith("am/final.mdl") -> hasAcousticModel = true
                        normalized.endsWith("conf/model.conf") -> hasConfig = true
                        normalized.endsWith("graph/Gr.fst") ||
                            normalized.endsWith("graph/HCLG.fst") -> hasGraph = true
                    }
                }
            }
        } catch (failure: IllegalArgumentException) {
            throw failure
        } catch (failure: Exception) {
            throw IllegalArgumentException("آرشیو مدل معتبر نیست یا کامل دانلود نشده است.", failure)
        }
        require(hasAcousticModel && hasConfig && hasGraph) {
            "این آرشیو ساختار مدل Vosk را ندارد (am/final.mdl، conf/model.conf، graph/*.fst)."
        }
    }

    fun extract(
        input: InputStream,
        destination: File,
        archiveSizeBytes: Long? = null,
        onProgress: (copiedBytes: Long, totalBytes: Long?) -> Unit = { _, _ -> },
        shouldCancel: () -> Boolean = { false }
    ): ExtractedVoskModel {
        destination.mkdirs()
        require(destination.isDirectory) { "Model destination could not be created." }
        val canonicalDestination = destination.canonicalFile
        val digest = MessageDigest.getInstance("SHA-256")
        val counting = CountingInputStream(input)
        var totalBytes = 0L
        var entryCount = 0
        try {
            ZipInputStream(BufferedInputStream(counting)).use { zip ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    if (shouldCancel()) throw CancellationException("Model import cancelled.")
                    val entry = zip.nextEntry ?: break
                    entryCount++
                    if (entryCount > MAX_ENTRIES) {
                        throw IllegalArgumentException("آرشیو مدل تعداد فایل بیش از حد مجاز دارد.")
                    }
                    val normalized = normalizeEntryName(entry.name)
                    if (normalized.isEmpty()) {
                        zip.closeEntry()
                        continue
                    }
                    val target = File(canonicalDestination, normalized).canonicalFile
                    if (target != canonicalDestination &&
                        !target.path.startsWith(canonicalDestination.path + File.separator)
                    ) {
                        throw IllegalArgumentException("آرشیو مدل شامل مسیر خارج از پوشهٔ مدل است.")
                    }
                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        digest.update(normalized.toByteArray(Charsets.UTF_8))
                        digest.update(0.toByte())
                        target.outputStream().buffered().use { output ->
                            while (true) {
                                if (shouldCancel()) throw CancellationException("Model import cancelled.")
                                val read = zip.read(buffer)
                                if (read < 0) break
                                totalBytes += read
                                if (totalBytes > MAX_EXTRACTED_BYTES) {
                                    throw IllegalArgumentException("حجم مدل استخراج‌شده بیش از سقف ۲ گیگابایت است.")
                                }
                                digest.update(buffer, 0, read)
                                output.write(buffer, 0, read)
                                onProgress(counting.count, archiveSizeBytes)
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }
        } catch (failure: Throwable) {
            destination.deleteRecursively()
            throw failure
        }
        if (totalBytes <= 0L) {
            destination.deleteRecursively()
            throw IllegalArgumentException("آرشیو مدل خالی است.")
        }
        val root = findModelRoot(canonicalDestination)
            ?: run {
                destination.deleteRecursively()
                throw IllegalArgumentException(
                    "این آرشیو یک مدل Vosk معتبر نیست. فایل ZIP رسمی مدل (شامل am/final.mdl و conf/model.conf) را انتخاب کن."
                )
            }
        val relativeRoot = root.relativeTo(canonicalDestination).invariantSeparatorsPath
        val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
        return ExtractedVoskModel(relativeRoot, totalBytes, sha256, entryCount)
    }

    private fun normalizeEntryName(raw: String): String {
        val normalized = raw.replace('\\', '/').removePrefix("./").trimEnd('/')
        if (normalized.isBlank() || normalized == ".") return ""
        if (normalized.startsWith("/") || normalized.split('/').any { it == ".." }) {
            throw IllegalArgumentException("آرشیو مدل شامل مسیر ناامن است: $raw")
        }
        return normalized
    }

    private fun findModelRoot(destination: File): File? =
        destination.walkTopDown()
            .maxDepth(4)
            .filter { it.isDirectory }
            .filter { directory ->
                File(directory, "am/final.mdl").isFile &&
                    File(directory, "conf/model.conf").isFile &&
                    (File(directory, "graph/Gr.fst").isFile || File(directory, "graph/HCLG.fst").isFile)
            }
            .minByOrNull { it.path.length }

    private class CountingInputStream(delegate: InputStream) : FilterInputStream(delegate) {
        var count: Long = 0L
            private set

        override fun read(): Int {
            val value = super.read()
            if (value >= 0) count++
            return value
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            val read = super.read(buffer, offset, length)
            if (read > 0) count += read
            return read
        }
    }
}
