package com.path.player.studio

import android.content.Context
import android.media.MediaExtractor
import android.net.Uri
import android.provider.OpenableColumns
import com.path.player.core.io.AtomicFileWriter
import com.path.player.library.LibraryVideo
import com.path.player.studio.asr.VoskModelArchive
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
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

class LocalModelPackageStore internal constructor(
    private val directory: File
) : ModelInstallSink {
    constructor(context: Context) : this(File(context.applicationContext.filesDir, "studio/models"))

    private val manifestFile = File(directory, "manifest.json")

    /**
     * Read-only view for UI callers. A corrupt registry is quarantined and shown as empty
     * instead of crashing the screen; mutations use [installedStrict] and fail closed.
     */
    @Synchronized
    fun installed(): List<InstalledLocalModel> =
        try {
            installedStrict()
        } catch (failure: Exception) {
            emptyList()
        }

    @Synchronized
    internal fun installedStrict(): List<InstalledLocalModel> {
        if (!manifestFile.isFile) {
            val recovered = recoverInstalledPackages()
            if (recovered.isNotEmpty()) persist(recovered)
            return recovered
        }
        if (manifestFile.length() > MAX_MANIFEST_BYTES) {
            val preserved = quarantineManifest()
            return rewriteFromRecovery(emptyList(), persist = preserved)
        }
        val raw = runCatching { manifestFile.readText(Charsets.UTF_8) }
            .getOrElse { failure ->
                throw IOException("خواندن فهرست مدل‌های نصب‌شده ناموفق بود.", failure)
            }
        val parsed = ArrayList<InstalledLocalModel>()
        var corrupt = false
        try {
            val array = JSONArray(raw)
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index)
                if (item == null) {
                    corrupt = true
                    continue
                }
                try {
                    parsed += parseModel(item)
                } catch (_: Exception) {
                    // Keep every valid row; the bad row is recovered from disk if its package
                    // is still valid, and its files are never deleted.
                    corrupt = true
                }
            }
        } catch (_: Exception) {
            corrupt = true
        }
        if (!corrupt) return parsed
        val preserved = quarantineManifest()
        return rewriteFromRecovery(parsed, persist = preserved)
    }

    private fun parseModel(item: JSONObject): InstalledLocalModel {
        val id = item.getString("id").trim()
        val displayName = item.getString("displayName").trim()
        val fileName = item.getString("fileName").trim()
        val sha256 = item.getString("sha256").trim()
        val sizeBytes = item.getLong("sizeBytes")
        val importedAtMs = item.getLong("importedAtMs")
        require(id.isNotBlank() && displayName.isNotBlank() && fileName.isNotBlank()) {
            "فهرست مدل‌ها فیلد اجباری خالی دارد."
        }
        require(sizeBytes > 0L && importedAtMs >= 0L && sha256.length == 64) {
            "فهرست مدل‌ها مقدار نامعتبر دارد."
        }
        require(safeModelFile(fileName) != null) {
            "مسیر فایل مدل از پوشهٔ مدل‌ها خارج است."
        }
        return InstalledLocalModel(
            id = id,
            kind = LocalModelKind.valueOf(item.getString("kind")),
            displayName = displayName,
            fileName = fileName,
            sizeBytes = sizeBytes,
            sha256 = sha256,
            importedAtMs = importedAtMs,
            format = if (item.has("format")) {
                LocalModelFormat.valueOf(item.getString("format"))
            } else {
                LocalModelFormat.SINGLE_FILE
            },
            languageTag = item.optString("languageTag").takeIf { it.isNotBlank() }
        )
    }

    private fun rewriteFromRecovery(
        validRows: List<InstalledLocalModel>,
        persist: Boolean = true
    ): List<InstalledLocalModel> {
        val merged = LinkedHashMap<String, InstalledLocalModel>()
        validRows.forEach { merged[it.id] = it }
        recoverInstalledPackages().forEach { recovered ->
            merged.putIfAbsent(recovered.id, recovered)
        }
        val result = merged.values.toList()
        if (persist) this.persist(result)
        return result
    }

    /**
     * Rebuilds registry rows only from packages that still validate on disk. Unknown or partial
     * files are ignored, never deleted, so a future manual repair can still find them.
     */
    private fun recoverInstalledPackages(): List<InstalledLocalModel> {
        val candidates = directory.listFiles() ?: return emptyList()
        return candidates.mapNotNull { candidate ->
            when {
                candidate.name.startsWith(".") -> null
                candidate.name.startsWith("manifest.json") -> null
                candidate.isDirectory -> recoverVoskDirectory(candidate)
                candidate.isFile -> recoverSingleFile(candidate)
                else -> null
            }
        }
    }

    private fun recoverSingleFile(file: File): InstalledLocalModel? {
        if (!file.isFile || file.length() <= 0L) return null
        val match = SINGLE_FILE_NAME.matchEntire(file.name) ?: return null
        val id = match.groupValues[1].ifBlank { return null }
        val stamp = match.groupValues[2].toLongOrNull() ?: return null
        val definition = LocalModelCatalog.definition(id)
        return InstalledLocalModel(
            id = id,
            kind = definition?.kind ?: LocalModelKind.SPEECH_TO_TEXT,
            displayName = definition?.displayName ?: match.groupValues[3],
            fileName = file.name,
            sizeBytes = file.length(),
            sha256 = fileSha256(file) ?: return null,
            importedAtMs = stamp,
            format = LocalModelFormat.SINGLE_FILE,
            languageTag = definition?.languageTag
        )
    }

    private fun recoverVoskDirectory(container: File): InstalledLocalModel? {
        val match = VOSK_DIRECTORY_NAME.matchEntire(container.name) ?: return null
        val id = match.groupValues[1].ifBlank { return null }
        val stamp = match.groupValues[2].toLongOrNull() ?: return null
        val root = findVoskRoot(container) ?: return null
        val definition = LocalModelCatalog.definition(id)
        val (size, hash) = treeFingerprint(root) ?: return null
        return InstalledLocalModel(
            id = id,
            kind = definition?.kind ?: LocalModelKind.SPEECH_TO_TEXT,
            displayName = definition?.displayName ?: id,
            fileName = root.relativeTo(directory).invariantSeparatorsPath,
            sizeBytes = size,
            sha256 = hash,
            importedAtMs = stamp,
            format = LocalModelFormat.VOSK_DIRECTORY,
            languageTag = definition?.languageTag
        )
    }

    private fun findVoskRoot(container: File): File? {
        val queue = ArrayDeque<Pair<File, Int>>()
        queue += container to 0
        while (queue.isNotEmpty()) {
            val (current, depth) = queue.removeFirst()
            if (File(current, "am/final.mdl").isFile) return current
            if (depth >= 4) continue
            current.listFiles()?.filter { it.isDirectory }?.forEach { queue += it to depth + 1 }
        }
        return null
    }

    private fun treeFingerprint(root: File): Pair<Long, String>? {
        val files = root.walkTopDown()
            .filter { it.isFile }
            .sortedBy { it.relativeTo(root).invariantSeparatorsPath }
            .toList()
        if (files.isEmpty()) return null
        var total = 0L
        val digest = MessageDigest.getInstance("SHA-256")
        files.forEach { file ->
            val relative = file.relativeTo(root).invariantSeparatorsPath
            total += file.length()
            if (total > MAX_MODEL_BYTES) return null
            digest.update(relative.toByteArray(Charsets.UTF_8))
            digest.update(0)
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
        }
        return total to digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun fileSha256(file: File): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    /** Keeps a timestamped copy of every corrupt manifest; the original is never overwritten before that copy succeeds. */
    private fun quarantineManifest(): Boolean {
        if (!manifestFile.isFile) return false
        val raw = runCatching { manifestFile.readText(Charsets.UTF_8) }.getOrNull() ?: return false
        directory.mkdirs()
        val stamp = System.currentTimeMillis()
        var target = File(directory, "${manifestFile.name}.corrupt-$stamp")
        var suffix = 1
        while (target.exists()) {
            target = File(directory, "${manifestFile.name}.corrupt-$stamp-$suffix")
            suffix++
        }
        return runCatching { AtomicFileWriter.writeText(target, raw) }.isSuccess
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
            val previous = installedStrict().filter { it.id == definition.id }
            persist(installedStrict().filterNot { it.id == definition.id } + installed)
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
            val previous = installedStrict().filter { it.id == definition.id }
            persist(installedStrict().filterNot { it.id == definition.id } + installed)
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
        val updated = installedStrict().filterNot { it.id == model.id }
        persist(updated)
        deleteModelFiles(model)
        return true
    }

    /** Resolves an installed Vosk model directory, validating its required files. */
    fun modelDirectory(model: InstalledLocalModel): File? {
        if (model.format != LocalModelFormat.VOSK_DIRECTORY) return null
        val modelDir = safeModelFile(model.fileName) ?: return null
        return if (modelDir.isDirectory && File(modelDir, "am/final.mdl").isFile) modelDir else null
    }

    /**
     * A persisted fileName is app-private state, but a corrupted or tampered manifest must never
     * resolve outside the model root (e.g. `../../databases`).
     */
    private fun safeModelFile(fileName: String): File? {
        if (fileName.isBlank()) return null
        val root = runCatching { directory.canonicalFile }.getOrNull() ?: return null
        val candidate = runCatching { File(directory, fileName).canonicalFile }.getOrNull() ?: return null
        val rootPath = root.path.trimEnd(File.separatorChar)
        return candidate.takeIf {
            it.path != rootPath && it.path.startsWith(rootPath + File.separator)
        }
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
        val file = safeModelFile(model.fileName) ?: return
        if (model.format == LocalModelFormat.VOSK_DIRECTORY) {
            // Remove the whole imported container directory, not just the model root.
            val container = file.parentFile
            val root = runCatching { directory.canonicalFile }.getOrNull()
            if (container != null && container != root && container.name.startsWith("${model.id}-")) {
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
        AtomicFileWriter.writeText(manifestFile, array.toString())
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
        const val MAX_MANIFEST_BYTES = 4L * 1024L * 1024L
        val SINGLE_FILE_NAME = Regex("^(.*)-(\\d{13})-(.+)$")
        val VOSK_DIRECTORY_NAME = Regex("^(.*)-(\\d{13})$")
        const val MAX_MODEL_BYTES = 2L * 1024L * 1024L * 1024L
        const val PROGRESS_STEP_BYTES = 512L * 1024L
        const val STORAGE_MARGIN_BYTES = 16L * 1024L * 1024L
    }
}
