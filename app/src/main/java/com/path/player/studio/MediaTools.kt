package com.path.player.studio

import android.content.Context
import android.media.MediaExtractor
import android.net.Uri
import android.provider.OpenableColumns
import com.path.player.library.LibraryVideo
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

class LocalModelPackageStore(context: Context) {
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
                        importedAtMs = item.getLong("importedAtMs")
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
                importedAtMs = System.currentTimeMillis()
            )
            val updated = installed().filterNot { it.id == definition.id } + installed
            persist(updated)
            return installed
        } catch (failure: Throwable) {
            file.delete()
            throw failure
        }
    }

    @Synchronized
    fun delete(model: InstalledLocalModel): Boolean {
        File(directory, model.fileName).delete()
        val updated = installed().filterNot { it.id == model.id }
        persist(updated)
        return true
    }

    fun totalBytes(): Long = installed().sumOf { it.sizeBytes }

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
            })
        }
        manifestFile.writeText(array.toString(), Charsets.UTF_8)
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
    }
}
