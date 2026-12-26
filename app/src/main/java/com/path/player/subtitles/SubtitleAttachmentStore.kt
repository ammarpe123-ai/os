package com.path.player.subtitles

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.path.player.core.io.AtomicFileWriter
import com.path.player.core.model.MediaIdentity
import com.path.player.core.model.VaultReferenceRedaction
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

/** One subtitle document durably attached to a media identity. */
data class AttachedSubtitle(
    val mediaUri: String,
    val file: File,
    val mimeType: String,
    val format: SubtitleFormat?,
    val displayName: String,
    val updatedAtMs: Long,
    /** BCP-47 language of the subtitle content; "und" when unknown. */
    val languageTag: String = "und",
    /** Absolute timing offset baked into [file], measured from the immutable origin text. */
    val appliedOffsetMs: Int = 0
) {
    val extension: String get() = file.extension.lowercase()
    val supportsTimingOffset: Boolean get() = format != null
}

/** One previous revision of an attachment, kept for restore/compare. */
data class SubtitleAttachmentVersion(
    val id: String,
    val fileName: String,
    val mimeType: String,
    val format: SubtitleFormat?,
    val displayName: String,
    val updatedAtMs: Long,
    val sizeBytes: Long,
    val languageTag: String = "und"
)

/** Persisted pointer to an attachment file. Kept separate so the store is unit-testable. */
data class SubtitleAttachmentRecord(
    val mediaUri: String,
    val fileName: String,
    val mimeType: String,
    val format: SubtitleFormat?,
    val displayName: String,
    val updatedAtMs: Long,
    val languageTag: String = "und",
    /** Newest first. Older indexes without this field load as an empty list. */
    val versions: List<SubtitleAttachmentVersion> = emptyList(),
    /**
     * Immutable pre-offset copy of the subtitle. Timing offsets are always recomputed from
     * this file, so applying an offset twice is not cumulative. Null when no offset was
     * ever applied to the current attachment.
     */
    val originFileName: String? = null,
    /** Absolute offset currently baked into [fileName]; 0 when unshifted. */
    val appliedOffsetMs: Int = 0
)

interface SubtitleAttachmentIndex {
    fun load(): Map<String, SubtitleAttachmentRecord>

    /** Returns true only when the index was durably written. */
    fun save(records: Map<String, SubtitleAttachmentRecord>): Boolean
}

/**
 * Durable, app-private subtitle storage keyed by media identity.
 *
 * Generated, imported and translated subtitles are written here instead of the
 * cache directory, so they survive process death, cache eviction and app
 * restart. Media3 can read the resulting `file://` URI because the playback
 * service runs in the same application process.
 */
class SubtitleAttachmentStore(
    rootDirectory: File,
    private val index: SubtitleAttachmentIndex
) {
    private val attachmentsDirectory = File(rootDirectory, ATTACHMENTS_DIRECTORY)

    fun saveCues(
        mediaUri: String,
        cues: List<SubtitleCue>,
        format: SubtitleFormat = SubtitleFormat.SRT,
        displayName: String = DEFAULT_DISPLAY_NAME,
        languageTag: String = "und"
    ): AttachedSubtitle = synchronized(STORE_LOCK) {
        val key = requireKey(mediaUri)
        require(cues.isNotEmpty()) { "Cannot attach an empty subtitle document." }
        val text = when (format) {
            SubtitleFormat.SRT -> SrtWriter.write(cues)
            SubtitleFormat.WEBVTT -> WebVttWriter.write(cues)
        }
        val extension = extensionFor(format)
        persist(
            mediaUri = key,
            bytes = text.toByteArray(Charsets.UTF_8),
            extension = extension,
            mimeType = mimeTypeFor(extension),
            format = format,
            displayName = displayName,
            languageTag = languageTag
        )
    }

    fun saveBytes(
        mediaUri: String,
        bytes: ByteArray,
        extension: String,
        mimeType: String,
        format: SubtitleFormat?,
        displayName: String = DEFAULT_DISPLAY_NAME,
        languageTag: String = "und"
    ): AttachedSubtitle = synchronized(STORE_LOCK) {
        val key = requireKey(mediaUri)
        require(bytes.isNotEmpty()) { "Subtitle file is empty." }
        require(bytes.size <= MAX_ATTACHMENT_BYTES) { "Subtitle file exceeds the attachment size limit." }
        val safeExtension = extension.lowercase().removePrefix(".")
        require(safeExtension in SUPPORTED_EXTENSIONS) { "Unsupported subtitle attachment format." }
        persist(
            mediaUri = key,
            bytes = bytes,
            extension = safeExtension,
            mimeType = mimeType,
            format = format,
            displayName = displayName,
            languageTag = languageTag
        )
    }

    fun load(mediaUri: String): AttachedSubtitle? = synchronized(STORE_LOCK) {
        val key = MediaIdentity.normalize(mediaUri)
        if (key.isEmpty() || MediaIdentity.isVault(key)) return@synchronized null
        val records = index.load()
        val record = records[key] ?: return@synchronized null
        val file = safeAttachmentFile(record.fileName)
        if (file == null || !file.isFile || file.length() <= 0L) {
            // The current file vanished, but a previous revision may still be intact.
            val fallback = record.versions.firstOrNull {
                val candidate = safeAttachmentFile(it.fileName)
                candidate != null && candidate.isFile && candidate.length() > 0L
            }
            if (fallback == null) {
                index.save(records - key)
                return@synchronized null
            }
            val fallbackFile = safeAttachmentFile(fallback.fileName) ?: return@synchronized null
            // The recovered file is a version snapshot, not a derivative of the origin, so
            // the recorded offset no longer describes it. Keeping it would make the UI claim
            // an offset the file does not have.
            val recovered = record.copy(
                fileName = fallback.fileName,
                mimeType = fallback.mimeType,
                format = fallback.format,
                displayName = fallback.displayName,
                updatedAtMs = fallback.updatedAtMs,
                languageTag = fallback.languageTag,
                versions = record.versions.filterNot { it.id == fallback.id },
                appliedOffsetMs = 0
            )
            if (!index.save(records + (key to recovered))) return@synchronized null
            return@synchronized AttachedSubtitle(
                mediaUri = key,
                file = fallbackFile,
                mimeType = fallback.mimeType,
                format = fallback.format,
                displayName = fallback.displayName,
                updatedAtMs = fallback.updatedAtMs,
                languageTag = fallback.languageTag,
                appliedOffsetMs = 0
            )
        }
        AttachedSubtitle(
            mediaUri = key,
            file = file,
            mimeType = record.mimeType,
            format = record.format,
            displayName = record.displayName,
            updatedAtMs = record.updatedAtMs,
            languageTag = record.languageTag,
            appliedOffsetMs = record.appliedOffsetMs
        )
    }

    fun all(): List<AttachedSubtitle> = synchronized(STORE_LOCK) {
        val records = index.load()
        records.mapNotNull { (key, record) ->
            if (MediaIdentity.isVault(key)) return@mapNotNull null
            val file = safeAttachmentFile(record.fileName)
            if (file == null || !file.isFile) null else AttachedSubtitle(
                mediaUri = key,
                file = file,
                mimeType = record.mimeType,
                format = record.format,
                displayName = record.displayName,
                updatedAtMs = record.updatedAtMs,
                languageTag = record.languageTag,
                appliedOffsetMs = record.appliedOffsetMs
            )
        }.sortedByDescending { it.updatedAtMs }
    }

    fun versions(mediaUri: String): List<SubtitleAttachmentVersion> = synchronized(STORE_LOCK) {
        val key = MediaIdentity.normalize(mediaUri)
        if (key.isEmpty() || MediaIdentity.isVault(key)) return@synchronized emptyList()
        val record = index.load()[key] ?: return@synchronized emptyList()
        val existing = record.versions.filter { version ->
            val file = safeAttachmentFile(version.fileName)
            file != null && file.isFile
        }
        if (existing.size != record.versions.size) {
            val records = index.load().toMutableMap()
            records[key] = record.copy(versions = existing)
            index.save(records)
        }
        existing.sortedByDescending { it.updatedAtMs }
    }

    /**
     * Makes a previous revision current again. The outgoing current file becomes
     * a version, so restore is itself reversible. The restored snapshot is then
     * removed to prevent restoring the same revision twice.
     */
    fun restoreVersion(mediaUri: String, versionId: String): AttachedSubtitle? =
        synchronized(STORE_LOCK) {
            val key = MediaIdentity.normalize(mediaUri)
            if (key.isEmpty() || MediaIdentity.isVault(key)) return@synchronized null
            val record = index.load()[key] ?: return@synchronized null
            val version = record.versions.firstOrNull { it.id == versionId } ?: return@synchronized null
            val versionFile = safeAttachmentFile(version.fileName) ?: return@synchronized null
            if (!versionFile.isFile) return@synchronized null
            if (versionFile.length() > MAX_ATTACHMENT_BYTES) return@synchronized null
            val restored = saveBytes(
                mediaUri = key,
                bytes = versionFile.readBytes(),
                extension = versionFile.extension,
                mimeType = version.mimeType,
                format = version.format,
                displayName = "بازیابی‌شده: ${version.displayName}",
                languageTag = version.languageTag
            )
            val records = index.load().toMutableMap()
            val latest = records[key] ?: return@synchronized restored
            records[key] = latest.copy(versions = latest.versions.filterNot { it.id == versionId })
            if (!index.save(records)) {
                throw IOException("ثبت نسخهٔ بازیابی‌شده در فهرست زیرنویس ناموفق بود.")
            }
            versionFile.delete()
            restored
        }

    fun deleteVersion(mediaUri: String, versionId: String): Boolean = synchronized(STORE_LOCK) {
        val key = MediaIdentity.normalize(mediaUri)
        if (key.isEmpty() || MediaIdentity.isVault(key)) return@synchronized false
        val records = index.load().toMutableMap()
        val record = records[key] ?: return@synchronized false
        val version = record.versions.firstOrNull { it.id == versionId } ?: return@synchronized false
        records[key] = record.copy(versions = record.versions.filterNot { it.id == versionId })
        if (!index.save(records)) return@synchronized false
        safeAttachmentFile(version.fileName)?.delete()
        true
    }

    fun clear(mediaUri: String): Boolean = synchronized(STORE_LOCK) {
        val key = MediaIdentity.normalize(mediaUri)
        if (key.isEmpty()) return@synchronized false
        val records = index.load()
        val record = records[key] ?: return@synchronized false
        if (!index.save(records - key)) return@synchronized false
        safeAttachmentFile(record.fileName)?.delete()
        record.originFileName?.let { safeAttachmentFile(it)?.delete() }
        record.versions.forEach { safeAttachmentFile(it.fileName)?.delete() }
        true
    }

    /** Removes index entries whose file disappeared and orphan files with no record. */
    fun prune() = synchronized(STORE_LOCK) {
        val records = index.load()
        // A missing or unreadable index must never be treated as "no attachments":
        // deleting every file in that state would destroy recoverable subtitles.
        if (records.isEmpty() && attachmentsDirectory.listFiles()?.any { it.isFile } == true) {
            return@synchronized
        }
        val present = records.mapValues { (_, record) ->
            val versions = record.versions.filter { version ->
                val file = safeAttachmentFile(version.fileName)
                file != null && file.isFile
            }
            val origin = record.originFileName?.let { name ->
                safeAttachmentFile(name)?.takeIf { it.isFile }?.name
            }
            if (versions.size != record.versions.size || origin != record.originFileName) {
                record.copy(versions = versions, originFileName = origin)
            } else {
                record
            }
        }.filter { (_, record) ->
            val file = safeAttachmentFile(record.fileName)
            file != null && file.isFile
        }
        if (present != records && !index.save(present)) return@synchronized
        val knownNames = buildSet {
            present.values.forEach { record ->
                add(record.fileName)
                record.originFileName?.let { add(it) }
                record.versions.forEach { add(it.fileName) }
            }
        }
        attachmentsDirectory.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in knownNames && !file.name.endsWith(".tmp") &&
                !file.name.endsWith(".new")
            ) {
                file.delete()
            }
        }
    }

    /**
     * Drops attachment records and files that older builds stored for vault media.
     *
     * Plaintext files are deleted before the index is committed. If the process dies or the
     * index write fails, the remaining record points at missing files and is dropped by
     * [load]/[prune] on the next run; it can never restore the plaintext. A file that cannot
     * be deleted keeps its record so the next call retries.
     */
    fun purgeLegacyVaultAttachments(): Int = synchronized(STORE_LOCK) {
        val records = index.load()
        val vaultKeys = records.keys.filter(MediaIdentity::isVault)
        if (vaultKeys.isEmpty()) return@synchronized 0
        var removedFiles = 0
        val fullyRemoved = mutableSetOf<String>()
        vaultKeys.forEach { key ->
            val record = records[key] ?: return@forEach
            val files = buildList {
                safeAttachmentFile(record.fileName)?.let { add(it) }
                record.originFileName?.let { name -> safeAttachmentFile(name)?.let { add(it) } }
                record.versions.forEach { version ->
                    safeAttachmentFile(version.fileName)?.let { add(it) }
                }
            }
            var allGone = true
            files.forEach { file ->
                if (file.exists()) {
                    if (file.delete()) removedFiles++ else allGone = false
                }
            }
            if (allGone) fullyRemoved += key
        }
        if (fullyRemoved.isNotEmpty()) {
            index.save(records - fullyRemoved)
        }
        removedFiles
    }

    /**
     * Applies an absolute timing offset measured from the immutable original subtitle text.
     *
     * [fallbackBytes] is only used when the media has no stored attachment yet, for example
     * when the user picked an external file and offsets it before importing it. Every later
     * apply re-reads the stored origin, so offsets never accumulate and cues pushed out by a
     * large negative offset reappear when the offset is reduced.
     */
    fun applyTimingOffset(
        mediaUri: String,
        offsetMs: Long,
        fallbackBytes: ByteArray?,
        fallbackExtension: String,
        fallbackMimeType: String,
        fallbackFormat: SubtitleFormat,
        displayName: String = DEFAULT_DISPLAY_NAME,
        languageTag: String = "und"
    ): AttachedSubtitle = synchronized(STORE_LOCK) {
        val key = requireKey(mediaUri)
        val record = index.load()[key]
        val originFile = record?.originFileName?.let { safeAttachmentFile(it) }
        val currentFile = record?.let { safeAttachmentFile(it.fileName) }
        val originBytes: ByteArray
        val originExtension: String
        val format: SubtitleFormat
        // A new external source replaces the previous origin. Reusing it would silently
        // rewrite the new file with the old file's text.
        val keepStoredOrigin: Boolean
        // Offset already baked into the base that is used below. Only a lost origin leaves a
        // non-zero value: the current file then carries the previous shift.
        var baseOffsetMs = 0
        // The lost-origin base is already shifted, so it must never be stored as a new
        // "immutable origin": doing that would make every later absolute offset drift.
        var baseIsShiftedCurrent = false
        when {
            fallbackBytes != null -> {
                originBytes = fallbackBytes
                originExtension = fallbackExtension
                format = fallbackFormat
                keepStoredOrigin = false
            }
            originFile != null && originFile.isFile && originFile.length() > 0L -> {
                originBytes = originFile.readBytes()
                originExtension = originFile.extension
                format = record.format ?: fallbackFormat
                keepStoredOrigin = true
            }
            // The origin vanished, so the current file is the only base left. The requested
            // offset is absolute, so apply only the difference from the shift it already
            // carries; otherwise the slider and the rendered cues disagree.
            currentFile != null && currentFile.isFile && currentFile.length() > 0L -> {
                originBytes = currentFile.readBytes()
                originExtension = currentFile.extension
                format = record.format ?: fallbackFormat
                keepStoredOrigin = false
                baseOffsetMs = record.appliedOffsetMs
                // Only a base that already carries a shift must be kept out of the origin
                // slot. A zero offset means the current file is still the pristine source,
                // so it is a valid origin for restoring cues dropped by a later shift.
                baseIsShiftedCurrent = baseOffsetMs != 0
            }
            else -> {
                originBytes = fallbackBytes
                    ?: throw IllegalStateException("متن اصلی زیرنویس برای اعمال زمان در دسترس نیست.")
                originExtension = fallbackExtension
                format = fallbackFormat
                keepStoredOrigin = false
            }
        }
        require(originBytes.isNotEmpty()) { "Subtitle file is empty." }
        require(originBytes.size <= MAX_ATTACHMENT_BYTES) { "Subtitle file exceeds the attachment size limit." }
        val document = SubtitleDocumentParser.parse(
            SubtitleSourceReader.read(originBytes.inputStream()),
            format
        )
        val shifted = SubtitleTiming.applyOffset(document.cues, offsetMs - baseOffsetMs)
        require(shifted.isNotEmpty()) {
            "با این میزان جابه‌جایی، هیچ جمله‌ای در بازهٔ زمانی معتبر باقی نمی‌ماند."
        }
        val outputText = when (format) {
            SubtitleFormat.SRT -> SrtWriter.write(shifted)
            SubtitleFormat.WEBVTT -> WebVttWriter.write(
                shifted,
                document.headerBlocks,
                document.headerLines
            )
        }
        val extension = extensionFor(format)
        var createdOrigin: File? = null
        // A shifted base cannot become the new origin; keep it null so the next absolute
        // offset is measured from the current file plus its recorded shift.
        val originFileName = if (baseIsShiftedCurrent) {
            null
        } else {
            record?.originFileName?.takeIf { keepStoredOrigin } ?: run {
                attachmentsDirectory.mkdirs()
                val file = File(attachmentsDirectory, uniqueOriginFile(key, originExtension))
                AtomicFileWriter.write(file, originBytes)
                createdOrigin = file
                file.name
            }
        }
        try {
            persist(
                mediaUri = key,
                bytes = outputText.toByteArray(Charsets.UTF_8),
                extension = extension,
                mimeType = mimeTypeFor(extension),
                format = format,
                displayName = displayName,
                languageTag = record?.languageTag ?: languageTag,
                originFileName = originFileName,
                appliedOffsetMs = offsetMs
                    .coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong())
                    .toInt()
            )
        } catch (failure: Throwable) {
            createdOrigin?.delete()
            throw failure
        }
    }

    private fun persist(
        mediaUri: String,
        bytes: ByteArray,
        extension: String,
        mimeType: String,
        format: SubtitleFormat?,
        displayName: String,
        languageTag: String,
        originFileName: String? = null,
        appliedOffsetMs: Int = 0
    ): AttachedSubtitle {
        attachmentsDirectory.mkdirs()
        val fileName = uniqueCurrentFile(mediaUri, extension)
        val target = File(attachmentsDirectory, fileName)
        // Content files are immutable and uniquely named. The index is the only commit
        // point, so a process death can leave an unreferenced file but can never make an
        // old index entry point at newly written bytes.
        AtomicFileWriter.write(target, bytes)
        var snapshot: File? = null
        try {
            val records = index.load().toMutableMap()
            val previous = records[mediaUri]
            val versions = previous?.versions.orEmpty().toMutableList()
            val previousFile = previous?.let { safeAttachmentFile(it.fileName) }
            val droppedVersions = ArrayList<SubtitleAttachmentVersion>()
            if (previous != null && previousFile != null && previousFile.isFile && previousFile.length() > 0L) {
                val candidate = uniqueVersionFile(previousFile)
                try {
                    copyDurable(previousFile, candidate)
                } catch (failure: Throwable) {
                    candidate.delete()
                    throw IOException("ذخیرهٔ نسخهٔ قبلی زیرنویس ناموفق بود.", failure)
                }
                snapshot = candidate
                versions.add(
                    0,
                    SubtitleAttachmentVersion(
                        id = candidate.name,
                        fileName = candidate.name,
                        mimeType = previous.mimeType,
                        format = previous.format,
                        displayName = previous.displayName,
                        updatedAtMs = previous.updatedAtMs,
                        sizeBytes = candidate.length(),
                        languageTag = previous.languageTag
                    )
                )
            }
            while (versions.size > MAX_VERSIONS) {
                droppedVersions += versions.removeAt(versions.lastIndex)
            }
            val record = SubtitleAttachmentRecord(
                mediaUri = mediaUri,
                fileName = fileName,
                mimeType = mimeType,
                format = format,
                displayName = displayName.trim().take(MAX_DISPLAY_NAME).ifBlank { DEFAULT_DISPLAY_NAME },
                updatedAtMs = System.currentTimeMillis(),
                languageTag = normalizeLanguageTag(languageTag),
                versions = versions,
                originFileName = originFileName,
                appliedOffsetMs = appliedOffsetMs
            )
            records[mediaUri] = record
            if (!index.save(records)) {
                throw IOException("ثبت زیرنویس در فهرست دائمی ناموفق بود؛ نسخهٔ قبلی حفظ شد.")
            }
            previousFile?.takeIf { it != target }?.delete()
            previous?.originFileName
                ?.takeIf { it != originFileName }
                ?.let { safeAttachmentFile(it)?.delete() }
            droppedVersions.forEach { safeAttachmentFile(it.fileName)?.delete() }
            return AttachedSubtitle(
                mediaUri = mediaUri,
                file = target,
                mimeType = mimeType,
                format = format,
                displayName = record.displayName,
                updatedAtMs = record.updatedAtMs,
                languageTag = record.languageTag,
                appliedOffsetMs = appliedOffsetMs
            )
        } catch (failure: Throwable) {
            target.delete()
            snapshot?.delete()
            throw if (failure is IOException) failure else IOException("ذخیرهٔ زیرنویس ناموفق بود.", failure)
        }
    }

    private fun normalizeLanguageTag(languageTag: String): String =
        languageTag.trim().take(MAX_LANGUAGE_TAG).ifBlank { "und" }

    /**
     * Resolves an index file name to a direct child of the attachment directory.
     * The index is app-private, but a corrupted or tampered record must never read or
     * delete outside this directory (`../databases`, absolute paths, symlinks).
     */
    private fun safeAttachmentFile(fileName: String): File? {
        if (fileName.isBlank() || fileName == "." || fileName == "..") return null
        if (fileName.contains('/') || fileName.contains('\\')) return null
        val root = runCatching { attachmentsDirectory.canonicalFile }.getOrNull() ?: return null
        val candidate = File(attachmentsDirectory, fileName)
        val canonical = runCatching { candidate.canonicalFile }.getOrNull() ?: return null
        return candidate.takeIf { canonical.parentFile == root }
    }

    private fun uniqueCurrentFile(mediaUri: String, extension: String): String {
        val base = digest(mediaUri)
        var stamp = System.nanoTime()
        var candidate = File(attachmentsDirectory, "$base-$stamp.$extension")
        while (candidate.exists()) {
            stamp += 1
            candidate = File(attachmentsDirectory, "$base-$stamp.$extension")
        }
        return candidate.name
    }

    private fun uniqueVersionFile(previousFile: File): File {
        val base = previousFile.nameWithoutExtension
        val extension = previousFile.extension.takeIf { it.isNotBlank() } ?: "srt"
        var stamp = System.currentTimeMillis()
        var candidate = File(attachmentsDirectory, "$base-v$stamp.$extension")
        while (candidate.exists()) {
            stamp += 1
            candidate = File(attachmentsDirectory, "$base-v$stamp.$extension")
        }
        return candidate
    }

    private fun uniqueOriginFile(mediaUri: String, extension: String): String {
        val safeExtension = extension.lowercase().removePrefix(".").ifBlank { "srt" }
        val base = "${digest(mediaUri)}.origin"
        var stamp = System.nanoTime()
        var candidate = File(attachmentsDirectory, "$base-$stamp.$safeExtension")
        while (candidate.exists()) {
            stamp += 1
            candidate = File(attachmentsDirectory, "$base-$stamp.$safeExtension")
        }
        return candidate.name
    }

    private fun copyDurable(source: File, target: File) {
        FileOutputStream(target).use { output ->
            source.inputStream().use { input -> input.copyTo(output) }
            output.flush()
            output.fd.sync()
        }
    }

    private fun requireKey(mediaUri: String): String {
        val key = MediaIdentity.normalize(mediaUri)
        require(key.isNotEmpty()) { "Media URI is required to attach a subtitle." }
        require(!MediaIdentity.isVault(key)) {
            "Vault media must not store subtitle files in unencrypted app storage."
        }
        return key
    }

    companion object {
        private const val ATTACHMENTS_DIRECTORY = "subtitles/attachments"
        private const val DEFAULT_DISPLAY_NAME = "زیرنویس OS"
        private const val MAX_DISPLAY_NAME = 160
        private const val MAX_LANGUAGE_TAG = 24
        private const val MAX_ATTACHMENT_BYTES = 10 * 1024 * 1024
        private const val MAX_VERSIONS = 8
        private val SUPPORTED_EXTENSIONS = setOf("srt", "vtt", "ass", "ssa", "ttml", "xml")

        /** Serializes index and file mutations across every store instance in the process. */
        private val STORE_LOCK = Any()

        fun extensionFor(format: SubtitleFormat): String = when (format) {
            SubtitleFormat.SRT -> "srt"
            SubtitleFormat.WEBVTT -> "vtt"
        }

        fun mimeTypeFor(extension: String): String = when (extension.lowercase()) {
            "srt" -> "application/x-subrip"
            "vtt" -> "text/vtt"
            "ass", "ssa" -> "text/x-ssa"
            "ttml", "xml" -> "application/ttml+xml"
            else -> "application/octet-stream"
        }

        fun create(context: Context): SubtitleAttachmentStore {
            val preferences = context.applicationContext
                .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            return SubtitleAttachmentStore(
                rootDirectory = context.applicationContext.filesDir,
                index = SharedPreferencesSubtitleAttachmentIndex(preferences)
            )
        }

        private fun digest(value: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }

        internal const val PREFERENCES_NAME = "os_subtitle_attachments"
    }
}

/** Pure JSON codec so corruption handling and round-trips are JVM-testable. */
internal object SubtitleAttachmentIndexCodec {
    fun decode(raw: String): Map<String, SubtitleAttachmentRecord> {
        val root = JSONObject(raw)
        return buildMap {
            root.keys().forEach { mediaUri ->
                require(mediaUri.isNotBlank()) { "Subtitle index contains a blank media URI." }
                val item = root.optJSONObject(mediaUri)
                    ?: throw IllegalArgumentException("Subtitle index entry is not an object.")
                val fileName = item.optString("fileName")
                require(isSafeFileName(fileName)) { "Subtitle index entry has an unsafe file name." }
                put(
                    mediaUri,
                    SubtitleAttachmentRecord(
                        mediaUri = mediaUri,
                        fileName = fileName,
                        mimeType = item.optString("mimeType", "application/octet-stream"),
                        format = parseFormat(item),
                        displayName = item.optString("displayName", "زیرنویس OS"),
                        updatedAtMs = item.optLong("updatedAtMs", 0L).coerceAtLeast(0L),
                        languageTag = item.optString("languageTag", "und").take(24).ifBlank { "und" },
                        versions = parseVersions(item),
                        originFileName = item.optString("originFileName").takeIf { isSafeFileName(it) },
                        appliedOffsetMs = item.optInt("appliedOffsetMs", 0)
                    )
                )
            }
        }
    }

    private fun isSafeFileName(fileName: String): Boolean =
        fileName.isNotBlank() && fileName != "." && fileName != ".." &&
            !fileName.contains('/') && !fileName.contains('\\')

    private fun parseFormat(item: JSONObject): SubtitleFormat? {
        if (!item.has("format") || item.isNull("format")) return null
        return SubtitleFormat.valueOf(item.optString("format"))
    }

    fun encode(records: Map<String, SubtitleAttachmentRecord>): String {
        val root = JSONObject()
        records.forEach { (mediaUri, record) ->
            root.put(mediaUri, JSONObject().apply {
                put("fileName", record.fileName)
                put("mimeType", record.mimeType)
                record.format?.let { put("format", it.name) }
                put("displayName", record.displayName)
                put("updatedAtMs", record.updatedAtMs)
                put("languageTag", record.languageTag)
                record.originFileName?.let { put("originFileName", it) }
                if (record.appliedOffsetMs != 0) put("appliedOffsetMs", record.appliedOffsetMs)
                put("versions", org.json.JSONArray().apply {
                    record.versions.forEach { version ->
                        put(JSONObject().apply {
                            put("id", version.id)
                            put("fileName", version.fileName)
                            put("mimeType", version.mimeType)
                            version.format?.let { put("format", it.name) }
                            put("displayName", version.displayName)
                            put("updatedAtMs", version.updatedAtMs)
                            put("sizeBytes", version.sizeBytes)
                            put("languageTag", version.languageTag)
                        })
                    }
                })
            })
        }
        return root.toString()
    }

    private fun parseVersions(item: JSONObject): List<SubtitleAttachmentVersion> {
        val array = item.optJSONArray("versions") ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val version = array.optJSONObject(index)
                    ?: throw IllegalArgumentException("Subtitle index version is not an object.")
                val fileName = version.optString("fileName")
                require(isSafeFileName(fileName)) { "Subtitle index version has an unsafe file name." }
                add(
                    SubtitleAttachmentVersion(
                        id = version.optString("id", fileName).ifBlank { fileName },
                        fileName = fileName,
                        mimeType = version.optString("mimeType", "application/octet-stream"),
                        format = parseFormat(version),
                        displayName = version.optString("displayName", "زیرنویس OS"),
                        updatedAtMs = version.optLong("updatedAtMs", 0L).coerceAtLeast(0L),
                        sizeBytes = version.optLong("sizeBytes", 0L).coerceAtLeast(0L),
                        languageTag = version.optString("languageTag", "und").take(24).ifBlank { "und" }
                    )
                )
            }
        }
    }
}

/** JSON index backed by app-private SharedPreferences. Writes synchronously for durability. */
class SharedPreferencesSubtitleAttachmentIndex(
    private val preferences: SharedPreferences
) : SubtitleAttachmentIndex {
    override fun load(): Map<String, SubtitleAttachmentRecord> {
        val raw = preferences.getString(KEY_RECORDS, "{}") ?: "{}"
        return runCatching { SubtitleAttachmentIndexCodec.decode(raw) }.getOrElse {
            // A later save replaces `records`; keep the raw payload so the user can still
            // recover it instead of losing every attachment pointer silently.
            quarantine(raw)
            emptyMap()
        }
    }

    fun quarantinedRaw(): String? = preferences.getString(KEY_QUARANTINE, null)

    @SuppressLint("ApplySharedPref")
    private fun quarantine(raw: String) {
        if (raw.isBlank()) return
        // The index is unencrypted; a legacy build could have written an `osvault://` attachment
        // pointer into it. The quarantine copy must not preserve that reference.
        preferences.edit().putString(KEY_QUARANTINE, VaultReferenceRedaction.redact(raw)).commit()
    }

    // Synchronous commit is deliberate: the index must be durable before an
    // attachment is reported as saved, including across immediate process death.
    @SuppressLint("ApplySharedPref")
    override fun save(records: Map<String, SubtitleAttachmentRecord>): Boolean =
        preferences.edit()
            .putString(KEY_RECORDS, SubtitleAttachmentIndexCodec.encode(records))
            .commit()

    private companion object {
        const val KEY_RECORDS = "records"
        const val KEY_QUARANTINE = "records_quarantine"
    }
}

fun AttachedSubtitle.toUri(): Uri = Uri.fromFile(file)

fun AttachedSubtitle.descriptor(): SubtitleSourceDescriptor? =
    SubtitleSourceResolver.resolve(file.name, mimeType)
