package com.path.player.studio

import com.path.player.studio.asr.VoskModelArchive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Abstraction over the network so the installer can be tested with a fake source. */
interface ModelArchiveSource {
    suspend fun download(
        definition: ModelDefinition,
        destination: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
        shouldCancel: () -> Boolean
    ): File
}

/**
 * Streams an official HTTPS model archive into app-private storage. It resumes with an
 * HTTP Range request only when the server returns `206 Partial Content`; if the server
 * ignores the range the file is truncated and restarted. The full archive is re-validated
 * after download, so an inconsistent resume can never be activated.
 */
class HttpModelArchiveSource(
    private val connectTimeoutMs: Int = 20_000,
    private val readTimeoutMs: Int = 60_000,
    private val maxDownloadBytes: Long = MAX_DOWNLOAD_BYTES
) : ModelArchiveSource {

    override suspend fun download(
        definition: ModelDefinition,
        destination: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
        shouldCancel: () -> Boolean
    ): File = withContext(Dispatchers.IO) {
        val url = definition.downloadUrl
            ?: throw IllegalArgumentException("این مدل نشانی دانلود رسمی ندارد.")
        require(url.startsWith("https://")) { "دانلود مدل فقط از HTTPS مجاز است." }
        destination.parentFile?.mkdirs()

        var existing = if (destination.isFile) destination.length() else 0L
        var connection = openFollowingRedirects(url, existing)
        try {
            var code = connection.responseCode
            if (existing > 0L && code == HTTP_REQUESTED_RANGE_NOT_SATISFIABLE) {
                // The partial file may already be complete or invalid; restart cleanly.
                connection.disconnect()
                existing = 0L
                connection = openFollowingRedirects(url, 0L)
                code = connection.responseCode
            }
            if (code !in 200..299) {
                throw IOException("سرور مدل پاسخ $code داد.")
            }
            val append = existing > 0L && code == HTTP_PARTIAL_CONTENT
            val effectiveExisting = if (append) existing else 0L
            val contentLength = connection.contentLengthLong
            val total = when {
                contentLength > 0L -> effectiveExisting + contentLength
                else -> definition.approximateSizeBytes
            }
            if (effectiveExisting > maxDownloadBytes ||
                (contentLength > 0L && effectiveExisting + contentLength > maxDownloadBytes)
            ) {
                throw IOException("حجم دانلود مدل از سقف مجاز بیشتر است و متوقف شد.")
            }
            onProgress(effectiveExisting, total)
            val written = FileOutputStream(destination, append).use { output ->
                connection.inputStream.use { input ->
                    copyBoundedDownload(
                        input = input,
                        output = output,
                        initialBytes = effectiveExisting,
                        maxBytes = maxDownloadBytes,
                        shouldCancel = shouldCancel
                    ) { current -> onProgress(current, total) }
                }
            }
            if (contentLength > 0L && written < effectiveExisting + contentLength) {
                throw IOException("دانلود کامل نشد؛ دوباره تلاش کن.")
            }
            if (destination.length() <= 0L) {
                throw IOException("فایل دانلودشده خالی است.")
            }
        } finally {
            runCatching { connection.disconnect() }
        }
        destination
    }

    private fun openFollowingRedirects(url: String, rangeFrom: Long): HttpURLConnection {
        var current = url
        var hops = 0
        while (true) {
            val connection = openConnection(current, rangeFrom)
            val code = connection.responseCode
            if (code in 300..399 && code != 304) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                require(!location.isNullOrBlank() && hops < 3) { "ریدایرکت مدل نامعتبر است." }
                val next = URL(URL(current), location).toString()
                require(next.startsWith("https://")) { "ریدایرکت مدل باید HTTPS باشد." }
                current = next
                hops++
                continue
            }
            return connection
        }
    }

    private fun openConnection(url: String, rangeFrom: Long): HttpURLConnection {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = false
            requestMethod = "GET"
            setRequestProperty("User-Agent", "OS-Android-ModelDownloader")
            setRequestProperty("Accept-Encoding", "identity")
            if (rangeFrom > 0L) setRequestProperty("Range", "bytes=$rangeFrom-")
        }
        return connection
    }

    private companion object {
        const val HTTP_PARTIAL_CONTENT = 206
        const val HTTP_REQUESTED_RANGE_NOT_SATISFIABLE = 416
    }
}

/**
 * Streams a model archive into [output] while enforcing a hard byte ceiling.
 *
 * The server is not trusted to honour its own `Content-Length` (or to send one at all), so a
 * misbehaving or redirected endpoint must not be able to fill the device with an unbounded body.
 * The offending chunk is rejected before it is written, so the file never grows past [maxBytes].
 */
internal fun copyBoundedDownload(
    input: java.io.InputStream,
    output: java.io.OutputStream,
    initialBytes: Long,
    maxBytes: Long,
    shouldCancel: () -> Boolean,
    onProgress: (writtenBytes: Long) -> Unit
): Long {
    require(initialBytes >= 0L) { "Initial byte count cannot be negative." }
    require(maxBytes > 0L) { "Download limit must be positive." }
    var written = initialBytes
    val buffer = ByteArray(64 * 1024)
    while (true) {
        if (shouldCancel()) throw CancellationException("دانلود مدل لغو شد.")
        val read = input.read(buffer)
        if (read < 0) break
        if (read == 0) continue
        if (written + read > maxBytes) {
            throw IOException("حجم دانلود مدل از سقف مجاز بیشتر است و متوقف شد.")
        }
        output.write(buffer, 0, read)
        written += read
        onProgress(written)
    }
    return written
}

/** Hard ceiling for any single model download, matching the 2 GiB import/extract bound. */
internal const val MAX_DOWNLOAD_BYTES = 2L * 1024L * 1024L * 1024L

/** Storage side of an install. Extracted so orchestration can be tested with a fake sink. */
interface ModelInstallSink {
    fun availableSpaceBytes(): Long
    fun modelDirectoryRoot(): File
    fun importArchive(
        archiveFile: File,
        definition: ModelDefinition,
        onProgress: (copiedBytes: Long, totalBytes: Long?) -> Unit,
        shouldCancel: () -> Boolean
    ): InstalledLocalModel
}

/**
 * Orchestrates a resumable, validated, opt-in model install:
 * PREPARING -> DOWNLOADING -> VERIFYING -> EXTRACTING -> INSTALLED.
 *
 * A cancelled or network-failed download keeps its `.part` file for a later resume.
 * An archive that fails structure validation is deleted so a retry starts fresh.
 */
class ModelInstaller(
    private val sink: ModelInstallSink,
    private val source: ModelArchiveSource = HttpModelArchiveSource(),
    downloadsDirectory: File? = null
) {
    private val downloadsDirectory: File =
        downloadsDirectory ?: File(sink.modelDirectoryRoot().parentFile, "downloads")

    fun partialBytes(modelId: String): Long {
        val part = archiveFile(modelId)
        return if (part.isFile) part.length() else 0L
    }

    fun hasPartialDownload(modelId: String): Boolean = partialBytes(modelId) > 0L

    fun deletePartialDownload(modelId: String): Boolean = archiveFile(modelId).delete()

    suspend fun install(
        definition: ModelDefinition,
        onState: (ModelInstallState) -> Unit,
        shouldCancel: () -> Boolean = { false }
    ): InstalledLocalModel = withContext(Dispatchers.IO) {
        require(definition.canDownloadInApp) { "این مدل از داخل برنامه قابل نصب نیست." }
        downloadsDirectory.mkdirs()
        val part = archiveFile(definition.id)
        var state = ModelInstallState(definition.id, ModelInstallPhase.IDLE)
        fun emit(next: ModelInstallState) {
            state = next
            onState(next)
        }

        emit(state.withPhase(ModelInstallPhase.PREPARING).copy(partialBytes = part.lengthOrZero()))

        val requiredBytes = definition.approximateSizeBytes +
            definition.approximateInstalledBytes + STORAGE_MARGIN_BYTES
        if (sink.availableSpaceBytes() < requiredBytes) {
            val failure = ModelInstallState(
                modelId = definition.id,
                phase = ModelInstallPhase.FAILED,
                error = "فضای آزاد کافی نیست؛ دست‌کم ${formatBytes(requiredBytes)} لازم است.",
                partialBytes = part.lengthOrZero()
            )
            emit(failure)
            throw IllegalStateException(failure.error)
        }

        try {
            emit(
                state.withPhase(ModelInstallPhase.DOWNLOADING).copy(
                    downloadedBytes = part.lengthOrZero(),
                    totalBytes = definition.approximateSizeBytes,
                    partialBytes = part.lengthOrZero()
                )
            )
            source.download(
                definition = definition,
                destination = part,
                onProgress = { downloaded, total ->
                    state = state.copy(
                        downloadedBytes = downloaded,
                        totalBytes = total ?: state.totalBytes,
                        partialBytes = downloaded
                    )
                    onState(state)
                },
                shouldCancel = shouldCancel
            )

            emit(
                state.withPhase(ModelInstallPhase.VERIFYING).copy(
                    downloadedBytes = part.length(),
                    totalBytes = part.length()
                )
            )
            VoskModelArchive.validateArchive(part)

            emit(
                state.withPhase(ModelInstallPhase.EXTRACTING).copy(
                    extractedBytes = 0L,
                    extractedTotalBytes = definition.approximateInstalledBytes
                )
            )
            val installed = sink.importArchive(
                archiveFile = part,
                definition = definition,
                onProgress = { copied, total ->
                    state = state.copy(
                        extractedBytes = copied,
                        extractedTotalBytes = total ?: state.extractedTotalBytes
                    )
                    onState(state)
                },
                shouldCancel = shouldCancel
            )
            part.delete()
            emit(
                state.withPhase(ModelInstallPhase.INSTALLED).copy(
                    downloadedBytes = 0L,
                    partialBytes = 0L
                )
            )
            installed
        } catch (cancelled: CancellationException) {
            emit(state.withPhase(ModelInstallPhase.CANCELLED).copy(partialBytes = part.lengthOrZero()))
            throw cancelled
        } catch (invalid: IllegalArgumentException) {
            // Corrupt or wrong archive: remove the partial so a retry starts fresh.
            part.delete()
            emit(
                state.withPhase(ModelInstallPhase.FAILED, error = invalid.message)
                    .copy(partialBytes = 0L)
            )
            throw invalid
        } catch (failure: Throwable) {
            // A network/IO failure keeps the partial for a safe resume. A failure after the
            // archive was fully downloaded means it is corrupt or unextractable, so it is
            // discarded to avoid a resume loop on bad bytes.
            val archiveWasComplete = state.phase == ModelInstallPhase.VERIFYING ||
                state.phase == ModelInstallPhase.EXTRACTING
            if (archiveWasComplete) part.delete()
            emit(
                state.withPhase(ModelInstallPhase.FAILED, error = failure.message)
                    .copy(partialBytes = if (archiveWasComplete) 0L else part.lengthOrZero())
            )
            throw failure
        }
    }

    private fun archiveFile(modelId: String): File = File(downloadsDirectory, "$modelId.zip.part")

    private fun File.lengthOrZero(): Long = if (isFile) length() else 0L

    private fun formatBytes(bytes: Long): String = StorageAnalyzer.formatBytes(bytes)

    private companion object {
        const val STORAGE_MARGIN_BYTES = 16L * 1024L * 1024L
    }
}
