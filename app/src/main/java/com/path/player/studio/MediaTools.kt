package com.path.player.studio

import android.content.Context
import android.media.MediaExtractor
import android.net.Uri
import android.provider.OpenableColumns
import com.path.player.library.LibraryVideo
import com.path.player.studio.asr.VoskModelArchive
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.concurrent.CancellationException

/**
 * Content fingerprint used only to confirm duplicate candidates. It hashes the
 * file size plus bounded head and tail chunks, so it never reads an entire
 * multi-gigabyte video into memory. No file is modified or deleted.
 */
object MediaFingerprintReader {
    private const val CHUNK_BYTES = 512 * 1024

    fun fingerprint(context: Context, video: LibraryVideo): String? {
        return runCatching {
            val uri = Uri.parse(video.uri)
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(video.sizeBytes.toString().toByteArray(Charsets.UTF_8))
            var hashedBytes = 0L
            context.contentResolver.openFileDescriptor(uri, "r")?.use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { input ->
                    val head = ByteArray(CHUNK_BYTES)
                    val headRead = input.read(head)
                    if (headRead <= 0) return@use
                    digest.update(head, 0, headRead)
                    hashedBytes += headRead
                    if (video.sizeBytes > CHUNK_BYTES * 2L) {
                        input.channel.position((video.sizeBytes - CHUNK_BYTES).coerceAtLeast(0L))
                        val tail = ByteArray(CHUNK_BYTES)
                        val tailRead = input.read(tail)
                        if (tailRead > 0) {
                            digest.update(tail, 0, tailRead)
                            hashedBytes += tailRead
                        }
                    }
                }
            } ?: return@runCatching null
            if (hashedBytes <= 0L) return@runCatching null
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }
}

object MediaIntegrityChecker {
    fun inspect(context: Context, video: LibraryVideo): MediaIntegrityResult {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, Uri.parse(video.uri), null)
            val tracks = extractor.trackCount
            val mimeTypes = (0 until tracks).mapNotNull { index ->
                extractor.getTrackFormat(index).getString(android.media.MediaFormat.KEY_MIME)
            }
            if (tracks <= 0) {
                MediaIntegrityResult(video.uri, MediaIntegrityStatus.NO_TRACKS, 0, null, "هیچ ترک رسانه‌ای پیدا نشد.")
            } else {
                MediaIntegrityResult(
                    mediaUri = video.uri,
                    status = MediaIntegrityStatus.READABLE,
                    trackCount = tracks,
                    detail = mimeTypes.distinct().joinToString(" • ").take(300)
                )
            }
        } catch (error: Exception) {
            MediaIntegrityResult(
                mediaUri = video.uri,
                status = MediaIntegrityStatus.UNREADABLE,
                detail = error.javaClass.simpleName
            )
        } finally {
            extractor.release()
        }
    }
}

class LocalModelPackageStore(context: Context) : ModelInstallSink {
    private val directory = File(context.applicationContext.filesDir, "studio/models")
    private val manifestFile = File(directory, "manifest.json")

    @Synchronized
    fun installed(): List<InstalledLocalModel> {
        if (!manifestFile.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(manifestFile.readText(Charsets.UTF_8))
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                runCatching {
                    InstalledLocalModel(
                        id = item.getString("id"),
                        kind = LocalModelKind.valueOf(item.getString("kind")),
                        displayName = item.getString("displayName"),
                        fileName = item.getString("fileName"),
                        sizeBytes = item.getLong("sizeBytes"),
                        sha256 = item.getString("sha256"),
                        importedAtMs = item.getLong("importedAtMs"),
                        format = runCatching {
                            LocalModelFormat.valueOf(item.optString("format", LocalModelFormat.SINGLE_FILE.name))
                        }.getOrDefault(LocalModelFormat.SINGLE_FILE),
                        languageTag = item.optString("languageTag").takeIf { it.isNotBlank() }
                    )
                }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun importModel(
        context: Context,
        uri: Uri,
        definition: ModelDefinition,
        onProgress: (copiedBytes: Long, totalBytes: Long?) -> Unit = { _, _ -> },
        shouldCancel: () -> Boolean = { false }
    ): InstalledLocalModel {
        val name = displayName(context, uri) ?: definition.expectedFileName
        val file = File(directory, "${definition.id}-${System.currentTimeMillis()}-${sanitize(name)}")
        directory.mkdirs()
        val digest = MessageDigest.getInstance("SHA-256")
        val expectedTotal = sizeBytes(context, uri)
        var total = 0L
        var lastReport = 0L
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        if (shouldCancel()) throw CancellationException("Model import cancelled.")
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= MAX_MODEL_BYTES) { "حجم مدل از سقف ۲ گیگابایت بیشتر است." }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        if (total - lastReport >= PROGRESS_STEP_BYTES) {
                            lastReport = total
                            onProgress(total, expectedTotal)
                        }
                    }
                }
            } ?: throw IllegalStateException("فایل مدل قابل خواندن نیست.")
            require(total > 0L) { "فایل مدل خالی است." }
            onProgress(total, expectedTotal ?: total)
            val installed = InstalledLocalModel(
                id = definition.id,
                kind = definition.kind,
                displayName = definition.displayName,
                fileName = file.name,
                sizeBytes = total,
                sha256 = digest.digest().joinToString("") { "%02x".format(it) },
                importedAtMs = System.currentTimeMillis(),
                format = LocalModelFormat.SINGLE_FILE,
                languageTag = definition.languageTag
            )
            val previous = installed().filter { it.id == definition.id }
            persist(installed().filterNot { it.id == definition.id } + installed)
            previous.forEach { deleteModelFiles(it) }
            return installed
        } catch (failure: Throwable) {
            file.delete()
            throw failure
        }
    }

    /**
     * Imports a Vosk model ZIP into private storage. The archive is extracted
     * only after the layout is validated; the stored SHA-256 covers the
     * extracted model tree, and the uncompressed size is shown to the user.
     */
    @Synchronized
    fun importVoskModel(
        context: Context,
        uri: Uri,
        definition: ModelDefinition,
        onProgress: (copiedBytes: Long, totalBytes: Long?) -> Unit = { _, _ -> },
        shouldCancel: () -> Boolean = { false }
    ): InstalledLocalModel {
        require(definition.format == LocalModelFormat.VOSK_DIRECTORY) {
            "This catalog entry is not a Vosk model archive."
        }
        val expectedTotal = sizeBytes(context, uri)
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("فایل مدل قابل خواندن نیست.")
        return input.use { stream ->
            installVoskStream(stream, expectedTotal, definition, onProgress, shouldCancel)
        }
    }

    /**
     * Installs a Vosk model from an already-downloaded archive file (used by the in-app
     * download manager). The file is never modified; it is extracted into private storage
     * and validated by [VoskModelArchive].
     */
    @Synchronized
    fun importVoskModelArchive(
        archiveFile: File,
        definition: ModelDefinition,
        onProgress: (copiedBytes: Long, totalBytes: Long?) -> Unit = { _, _ -> },
        shouldCancel: () -> Boolean = { false }
    ): InstalledLocalModel {
        require(definition.format == LocalModelFormat.VOSK_DIRECTORY) {
            "This catalog entry is not a Vosk model archive."
        }
        require(archiveFile.isFile && archiveFile.length() > 0L) { "آرشیو دانلودشده وجود ندارد." }
        return archiveFile.inputStream().use { stream ->
            installVoskStream(stream, archiveFile.length(), definition, onProgress, shouldCancel)
        }
    }

    private fun installVoskStream(
        input: java.io.InputStream,
        expectedTotal: Long?,
        definition: ModelDefinition,
        onProgress: (copiedBytes: Long, totalBytes: Long?) -> Unit,
        shouldCancel: () -> Boolean
    ): InstalledLocalModel {
        directory.mkdirs()
        if (expectedTotal != null && expectedTotal > MAX_MODEL_BYTES) {
            throw IllegalStateException("حجم آرشیو مدل از سقف ۲ گیگابایت بیشتر است.")
        }
        if (directory.usableSpace < definition.approximateInstalledBytes + STORAGE_MARGIN_BYTES) {
            throw IllegalStateException("فضای آزاد کافی برای استخراج مدل وجود ندارد.")
        }
        val stamp = System.currentTimeMillis()
        val temporary = File(directory, ".import-${definition.id}-$stamp")
        val finalDirectory = File(directory, "${definition.id}-$stamp")
        try {
            val extracted = VoskModelArchive.extract(
                input = input,
                destination = temporary,
                archiveSizeBytes = expectedTotal,
                onProgress = onProgress,
                shouldCancel = shouldCancel
            )
            if (!temporary.renameTo(finalDirectory)) {
                throw IllegalStateException("انتقال مدل استخراج‌شده به حافظهٔ خصوصی ناموفق بود.")
            }
            val modelRoot = if (extracted.relativeRoot.isEmpty()) {
                finalDirectory
            } else {
                File(finalDirectory, extracted.relativeRoot)
            }
            val installed = InstalledLocalModel(
                id = definition.id,
                kind = definition.kind,
                displayName = definition.displayName,
                fileName = modelRoot.relativeTo(directory).invariantSeparatorsPath,
                sizeBytes = extracted.totalBytes,
                sha256 = extracted.sha256,
                importedAtMs = System.currentTimeMillis(),
                format = LocalModelFormat.VOSK_DIRECTORY,
                languageTag = definition.languageTag
            )
            val previous = installed().filter { it.id == definition.id }
            persist(installed().filterNot { it.id == definition.id } + installed)
            previous.forEach { deleteModelFiles(it) }
            return installed
        } catch (failure: Throwable) {
            temporary.deleteRecursively()
            finalDirectory.deleteRecursively()
            throw failure
        }
    }

    @Synchronized
    fun delete(model: InstalledLocalModel): Boolean {
        val updated = installed().filterNot { it.id == model.id }
        persist(updated)
        deleteModelFiles(model)
        return true
    }

    /** Resolves an installed Vosk model directory, validating its required files. */
    fun modelDirectory(model: InstalledLocalModel): File? {
        if (model.format != LocalModelFormat.VOSK_DIRECTORY) return null
        val directory = File(this.directory, model.fileName)
        return if (directory.isDirectory && File(directory, "am/final.mdl").isFile) directory else null
    }

    fun totalBytes(): Long = installed().sumOf { it.sizeBytes }

    fun isInstalled(id: String): Boolean = installed().any { it.id == id }

    /** Free bytes on the private volume that holds models. */
    override fun availableSpaceBytes(): Long {
        directory.mkdirs()
        return directory.usableSpace
    }

    /** Absolute path of the private model directory (for downloads/installation). */
    override fun modelDirectoryRoot(): File = directory

    override fun importArchive(
        archiveFile: File,
        definition: ModelDefinition,
        onProgress: (copiedBytes: Long, totalBytes: Long?) -> Unit,
        shouldCancel: () -> Boolean
    ): InstalledLocalModel = importVoskModelArchive(archiveFile, definition, onProgress, shouldCancel)

    private fun deleteModelFiles(model: InstalledLocalModel) {
        val file = File(directory, model.fileName)
        if (model.format == LocalModelFormat.VOSK_DIRECTORY) {
            // Remove the whole imported container directory, not just the model root.
            val container = file.parentFile
            if (container != null && container != directory && container.name.startsWith("${model.id}-")) {
                container.deleteRecursively()
            } else {
                file.deleteRecursively()
            }
        } else {
            file.delete()
        }
    }

    private fun persist(models: List<InstalledLocalModel>) {
        directory.mkdirs()
        val array = JSONArray()
        models.forEach { model ->
            array.put(JSONObject().apply {
                put("id", model.id)
                put("kind", model.kind.name)
                put("displayName", model.displayName)
                put("fileName", model.fileName)
                put("sizeBytes", model.sizeBytes)
                put("sha256", model.sha256)
                put("importedAtMs", model.importedAtMs)
                put("format", model.format.name)
                put("languageTag", model.languageTag.orEmpty())
            })
        }
        val temporary = File(directory, "manifest.json.tmp")
        temporary.writeText(array.toString(), Charsets.UTF_8)
        if (!temporary.renameTo(manifestFile)) {
            temporary.delete()
            throw IllegalStateException("ذخیرهٔ فهرست مدل‌ها ناموفق بود.")
        }
    }

    private fun displayName(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()

    private fun sizeBytes(context: Context, uri: Uri): Long? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
                }
        }.getOrNull()

    private fun sanitize(name: String): String =
        name.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(80)
            .ifBlank { "model.bin" }

    private companion object {
        const val MAX_MODEL_BYTES = 2L * 1024L * 1024L * 1024L
        const val PROGRESS_STEP_BYTES = 512L * 1024L
        const val STORAGE_MARGIN_BYTES = 16L * 1024L * 1024L
    }
}
