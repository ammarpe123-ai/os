package com.path.player.subtitles

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.path.player.core.io.AtomicFileWriter
import com.path.player.core.model.MediaIdentity
import org.json.JSONObject
import java.io.File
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
    val languageTag: String = "und"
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
    val versions: List<SubtitleAttachmentVersion> = emptyList()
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

    @Synchronized
    fun saveCues(
        mediaUri: String,
        cues: List<SubtitleCue>,
        format: SubtitleFormat = SubtitleFormat.SRT,
        displayName: String = DEFAULT_DISPLAY_NAME,
        languageTag: String = "und"
    ): AttachedSubtitle {
        val key = requireKey(mediaUri)
        require(cues.isNotEmpty()) { "Cannot attach an empty subtitle document." }
        val text = when (format) {
            SubtitleFormat.SRT -> SrtWriter.write(cues)
            SubtitleFormat.WEBVTT -> WebVttWriter.write(cues)
        }
        val extension = extensionFor(format)
        return persist(
            mediaUri = key,
            bytes = text.toByteArray(Charsets.UTF_8),
            extension = extension,
            mimeType = mimeTypeFor(extension),
            format = format,
            displayName = displayName,
            languageTag = languageTag
        )
    }

    @Synchronized
    fun saveBytes(
        mediaUri: String,
        bytes: ByteArray,
        extension: String,
        mimeType: String,
        format: SubtitleFormat?,
        displayName: String = DEFAULT_DISPLAY_NAME,
        languageTag: String = "und"
    ): AttachedSubtitle {
        val key = requireKey(mediaUri)
        require(bytes.isNotEmpty()) { "Subtitle file is empty." }
        require(bytes.size <= MAX_ATTACHMENT_BYTES) { "Subtitle file exceeds the attachment size limit." }
        val safeExtension = extension.lowercase().removePrefix(".")
        require(safeExtension in SUPPORTED_EXTENSIONS) { "Unsupported subtitle attachment format." }
        return persist(
            mediaUri = key,
            bytes = bytes,
            extension = safeExtension,
            mimeType = mimeType,
            format = format,
            displayName = displayName,
            languageTag = languageTag
        )
    }

    @Synchronized
    fun load(mediaUri: String): AttachedSubtitle? {
        val key = MediaIdentity.normalize(mediaUri)
        if (key.isEmpty() || MediaIdentity.isVault(key)) return null
        val records = index.load()
        val record = records[key] ?: return null
        val file = File(attachmentsDirectory, record.fileName)
        if (!file.isFile || file.length() <= 0L) {
            // The current file vanished, but a previous revision may still be intact.
            val fallback = record.versions.firstOrNull {
                val candidate = File(attachmentsDirectory, it.fileName)
                candidate.isFile && candidate.length() > 0L
            }
            if (fallback == null) {
                index.save(records - key)
                return null
            }
            val recovered = record.copy(
                fileName = fallback.fileName,
                mimeType = fallback.mimeType,
                format = fallback.format,
                displayName = fallback.displayName,
                updatedAtMs = fallback.updatedAtMs,
                languageTag = fallback.languageTag,
                versions = record.versions.filterNot { it.id == fallback.id }
            )
            if (!index.save(records + (key to recovered))) return null
            return AttachedSubtitle(
                mediaUri = key,
                file = File(attachmentsDirectory, fallback.fileName),
                mimeType = fallback.mimeType,
                format = fallback.format,
                displayName = fallback.displayName,
                updatedAtMs = fallback.updatedAtMs,
                languageTag = fallback.languageTag
            )
        }
        return AttachedSubtitle(
            mediaUri = key,
            file = file,
            mimeType = record.mimeType,
            format = record.format,
            displayName = record.displayName,
            updatedAtMs = record.updatedAtMs,
            languageTag = record.languageTag
        )
    }

    @Synchronized
    fun all(): List<AttachedSubtitle> {
        val records = index.load()
        return records.mapNotNull { (key, record) ->
            if (MediaIdentity.isVault(key)) return@mapNotNull null
            val file = File(attachmentsDirectory, record.fileName)
            if (!file.isFile) null else AttachedSubtitle(
                mediaUri = key,
                file = file,
                mimeType = record.mimeType,
                format = record.format,
                displayName = record.displayName,
                updatedAtMs = record.updatedAtMs,
                languageTag = record.languageTag
            )
        }.sortedByDescending { it.updatedAtMs }
    }

    @Synchronized
    fun versions(mediaUri: String): List<SubtitleAttachmentVersion> {
        val key = MediaIdentity.normalize(mediaUri)
        if (key.isEmpty() || MediaIdentity.isVault(key)) return emptyList()
        val record = index.load()[key] ?: return emptyList()
        val existing = record.versions.filter { File(attachmentsDirectory, it.fileName).isFile }
        if (existing.size != record.versions.size) {
            val records = index.load().toMutableMap()
            records[key] = record.copy(versions = existing)
            index.save(records)
        }
        return existing.sortedByDescending { it.updatedAtMs }
    }

    /**
     * Makes a previous revision current again. The outgoing current file becomes
     * a version, so restore is itself reversible. The restored snapshot is then
     * removed to prevent restoring the same revision twice.
     */
    @Synchronized
    fun restoreVersion(mediaUri: String, versionId: String): AttachedSubtitle? {
        val key = MediaIdentity.normalize(mediaUri)
        if (key.isEmpty() || MediaIdentity.isVault(key)) return null
        val record = index.load()[key] ?: return null
        val version = record.versions.firstOrNull { it.id == versionId } ?: return null
        val versionFile = File(attachmentsDirectory, version.fileName)
        if (!versionFile.isFile) return null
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
        val latest = records[key] ?: return restored
        records[key] = latest.copy(versions = latest.versions.filterNot { it.id == versionId })
        if (!index.save(records)) {
            throw IOException("ثبت نسخهٔ بازیابی‌شده در فهرست زیرنویس ناموفق بود.")
        }
        versionFile.delete()
        return restored
    }

    @Synchronized
    fun deleteVersion(mediaUri: String, versionId: String): Boolean {
        val key = MediaIdentity.normalize(mediaUri)
        if (key.isEmpty() || MediaIdentity.isVault(key)) return false
        val records = index.load().toMutableMap()
        val record = records[key] ?: return false
        val version = record.versions.firstOrNull { it.id == versionId } ?: return false
        records[key] = record.copy(versions = record.versions.filterNot { it.id == versionId })
        if (!index.save(records)) return false
        File(attachmentsDirectory, version.fileName).delete()
        return true
    }

    @Synchronized
    fun clear(mediaUri: String): Boolean {
        val key = MediaIdentity.normalize(mediaUri)
        if (key.isEmpty()) return false
        val records = index.load()
        val record = records[key] ?: return false
        if (!index.save(records - key)) return false
        File(attachmentsDirectory, record.fileName).delete()
        record.versions.forEach { File(attachmentsDirectory, it.fileName).delete() }
        return true
    }

    /** Removes index entries whose file disappeared and orphan files with no record. */
    @Synchronized
    fun prune() {
        val records = index.load()
        // A missing or unreadable index must never be treated as "no attachments":
        // deleting every file in that state would destroy recoverable subtitles.
        if (records.isEmpty() && attachmentsDirectory.listFiles()?.any { it.isFile } == true) return
        val present = records.mapValues { (_, record) ->
            val versions = record.versions.filter { File(attachmentsDirectory, it.fileName).isFile }
            if (versions.size != record.versions.size) record.copy(versions = versions) else record
        }.filter { (_, record) -> File(attachmentsDirectory, record.fileName).isFile }
        if (present != records && !index.save(present)) return
        val knownNames = buildSet {
            present.values.forEach { record ->
                add(record.fileName)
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

    private fun persist(
        mediaUri: String,
        bytes: ByteArray,
        extension: String,
        mimeType: String,
        format: SubtitleFormat?,
        displayName: String,
        languageTag: String
    ): AttachedSubtitle {
        attachmentsDirectory.mkdirs()
        val fileName = "${digest(mediaUri)}.$extension"
        val target = File(attachmentsDirectory, fileName)
        val records = index.load().toMutableMap()
        val previous = records[mediaUri]
        val versions = previous?.versions.orEmpty().toMutableList()
        val staged = File(attachmentsDirectory, "$fileName.${System.nanoTime()}.new")
        AtomicFileWriter.write(staged, bytes)

        var snapshot: File? = null
        var previousFile: File? = null
        val droppedVersions = ArrayList<SubtitleAttachmentVersion>()
        try {
            // Snapshot the outgoing revision before the new file replaces it.
            if (previous != null) {
                previousFile = File(attachmentsDirectory, previous.fileName)
                if (previousFile.isFile && previousFile.length() > 0L) {
                    val candidate = uniqueVersionFile(previousFile)
                    if (previousFile.renameTo(candidate)) {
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
                    } else if (previousFile == target) {
                        // The only copy of the previous revision is the file we are
                        // about to replace; without a snapshot a failed index write
                        // would lose it.
                        throw IOException("ذخیرهٔ نسخهٔ قبلی زیرنویس ناموفق بود.")
                    }
                }
            }
            while (versions.size > MAX_VERSIONS) {
                droppedVersions += versions.removeAt(versions.lastIndex)
            }

            if (!staged.renameTo(target)) {
                AtomicFileWriter.write(target, bytes)
                staged.delete()
            }
            val record = SubtitleAttachmentRecord(
                mediaUri = mediaUri,
                fileName = fileName,
                mimeType = mimeType,
                format = format,
                displayName = displayName.trim().take(MAX_DISPLAY_NAME).ifBlank { DEFAULT_DISPLAY_NAME },
                updatedAtMs = System.currentTimeMillis(),
                languageTag = normalizeLanguageTag(languageTag),
                versions = versions
            )
            records[mediaUri] = record
            if (!index.save(records)) {
                throw IOException("ثبت زیرنویس در فهرست دائمی ناموفق بود؛ نسخهٔ قبلی حفظ شد.")
            }
            droppedVersions.forEach { File(attachmentsDirectory, it.fileName).delete() }
            return AttachedSubtitle(
                mediaUri = mediaUri,
                file = target,
                mimeType = mimeType,
                format = format,
                displayName = record.displayName,
                updatedAtMs = record.updatedAtMs,
                languageTag = record.languageTag
            )
        } catch (failure: Throwable) {
            staged.delete()
            // Any failure before the index commit must put the previous file back in place.
            rollback(target, previous, previousFile, snapshot)
            throw if (failure is IOException) failure else IOException("ذخیرهٔ زیرنویس ناموفق بود.", failure)
        }
    }

    private fun rollback(
        target: File,
        previous: SubtitleAttachmentRecord?,
        previousFile: File?,
        snapshot: File?
    ) {
        if (previous == null) {
            target.delete()
            return
        }
        if (snapshot != null && previousFile != null) {
            target.delete()
            if (!snapshot.renameTo(previousFile)) {
                runCatching { snapshot.copyTo(previousFile, overwrite = true) }
            }
        } else {
            // No snapshot means the outgoing file was already missing or could not
            // be moved aside. Never leave the new bytes behind under the old index
            // record, or a failed save would look like a ready subtitle.
            target.delete()
        }
    }

    private fun normalizeLanguageTag(languageTag: String): String =
        languageTag.trim().take(MAX_LANGUAGE_TAG).ifBlank { "und" }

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
                val item = root.optJSONObject(mediaUri) ?: return@forEach
                val fileName = item.optString("fileName")
                if (fileName.isBlank()) return@forEach
                put(
                    mediaUri,
                    SubtitleAttachmentRecord(
                        mediaUri = mediaUri,
                        fileName = fileName,
                        mimeType = item.optString("mimeType", "application/octet-stream"),
                        format = runCatching {
                            SubtitleFormat.valueOf(item.optString("format"))
                        }.getOrNull(),
                        displayName = item.optString("displayName", "زیرنویس OS"),
                        updatedAtMs = item.optLong("updatedAtMs", 0L).coerceAtLeast(0L),
                        languageTag = item.optString("languageTag", "und").take(24).ifBlank { "und" },
                        versions = parseVersions(item)
                    )
                )
            }
        }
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
                val version = array.optJSONObject(index) ?: continue
                val fileName = version.optString("fileName")
                if (fileName.isBlank()) continue
                add(
                    SubtitleAttachmentVersion(
                        id = version.optString("id", fileName).ifBlank { fileName },
                        fileName = fileName,
                        mimeType = version.optString("mimeType", "application/octet-stream"),
                        format = runCatching {
                            SubtitleFormat.valueOf(version.optString("format"))
                        }.getOrNull(),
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
        preferences.edit().putString(KEY_QUARANTINE, raw).commit()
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
