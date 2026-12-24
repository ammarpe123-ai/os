package com.path.player.studio

import com.path.player.core.model.MediaLibraryEntry
import com.path.player.feature.library.LocalPlaylist
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class BackupHistoryEntry(
    val uri: String,
    val displayName: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastPlayedAt: Long
) {
    fun toEntry(): MediaLibraryEntry = MediaLibraryEntry(
        uri = uri,
        displayName = displayName,
        lastPositionMs = positionMs,
        durationMs = durationMs,
        lastPlayedAt = lastPlayedAt
    )

    companion object {
        fun from(entry: MediaLibraryEntry) = BackupHistoryEntry(
            entry.uri, entry.displayName, entry.lastPositionMs, entry.durationMs, entry.lastPlayedAt
        )
    }
}

data class BackupPlaylist(
    val id: String,
    val name: String,
    val videoUris: List<String>,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toPlaylist(): LocalPlaylist = LocalPlaylist(id, name, videoUris, createdAtMs, updatedAtMs)

    companion object {
        fun from(playlist: LocalPlaylist) = BackupPlaylist(
            playlist.id, playlist.name, playlist.videoUris, playlist.createdAtMs, playlist.updatedAtMs
        )
    }
}

data class BackupTranscript(
    val mediaUri: String,
    val languageTag: String,
    val source: TranscriptSource,
    val updatedAtMs: Long,
    val cues: List<TranscriptCue>,
    val providerId: String? = null,
    val modelId: String? = null,
    val translatedFrom: String? = null,
    val translationProviderId: String? = null,
    val sourceLanguageTag: String? = null,
    val detectionEvidence: String? = null
) {
    fun toTranscript(): VideoTranscript = VideoTranscript(
        mediaUri = mediaUri,
        languageTag = languageTag,
        cues = cues,
        source = source,
        updatedAtMs = updatedAtMs,
        providerId = providerId,
        modelId = modelId,
        translatedFrom = translatedFrom,
        translationProviderId = translationProviderId,
        sourceLanguageTag = sourceLanguageTag,
        detectionEvidence = detectionEvidence
    )

    companion object {
        fun from(transcript: VideoTranscript) = BackupTranscript(
            mediaUri = transcript.mediaUri,
            languageTag = transcript.languageTag,
            source = transcript.source,
            updatedAtMs = transcript.updatedAtMs,
            cues = transcript.cues,
            providerId = transcript.providerId,
            modelId = transcript.modelId,
            translatedFrom = transcript.translatedFrom,
            translationProviderId = transcript.translationProviderId,
            sourceLanguageTag = transcript.sourceLanguageTag,
            detectionEvidence = transcript.detectionEvidence
        )
    }
}

data class OsBackup(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val createdAtMs: Long,
    val appVersion: String,
    val history: List<BackupHistoryEntry> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList(),
    val metadata: List<LocalMediaMetadata> = emptyList(),
    val transcripts: List<BackupTranscript> = emptyList(),
    val collections: List<SmartCollection> = emptyList(),
    val settings: Map<String, String> = emptyMap()
) {
    init {
        require(schemaVersion in 1..CURRENT_SCHEMA_VERSION) { "Backup schema version is not supported." }
        require(createdAtMs >= 0L)
        require(appVersion.length <= 40)
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

/** Which part of a backup a skipped record belongs to. */
enum class BackupSection(val label: String) {
    HISTORY("تاریخچه"),
    PLAYLISTS("فهرست"),
    METADATA("فراداده"),
    TRANSCRIPTS("زیرنویس"),
    COLLECTIONS("مجموعه")
}

/** Why one record was skipped. Codes only: never record text, URIs or file names. */
enum class BackupSkipReason {
    MISSING_URI,
    MISSING_ID,
    MISSING_NAME,
    UNKNOWN_RULE,
    TOO_MANY_CUES,
    INVALID_RECORD
}

data class BackupSkippedRecord(
    val section: BackupSection,
    val index: Int,
    val reason: BackupSkipReason
)

/**
 * Result of a tolerant decode. [backup] holds only records that parsed and validated;
 * [skipped] lists what was left out, so the UI reports the loss instead of hiding it.
 */
data class BackupDecodeReport(
    val backup: OsBackup,
    val skipped: List<BackupSkippedRecord> = emptyList()
) {
    val hasSkipped: Boolean get() = skipped.isNotEmpty()

    fun skippedIn(section: BackupSection): Int = skipped.count { it.section == section }
}

object BackupCodec {
    const val MAX_SERIALIZED_CHARACTERS = 25 * 1024 * 1024
    private const val MAX_HISTORY = 1_000
    private const val MAX_PLAYLISTS = 100
    private const val MAX_PLAYLIST_ITEMS = 5_000
    private const val MAX_METADATA = 10_000
    private const val MAX_TRANSCRIPTS = 5_000
    private const val MAX_TRANSCRIPT_CUES = 100_000
    private const val MAX_COLLECTIONS = 100
    private const val MAX_SETTINGS = 500

    fun encode(backup: OsBackup): String {
        preflight(backup)
        val root = JSONObject()
            .put("schemaVersion", backup.schemaVersion)
            .put("createdAtMs", backup.createdAtMs)
            .put("appVersion", backup.appVersion)
        root.put("history", JSONArray().apply {
            backup.history.forEach { entry ->
                put(JSONObject().apply {
                    put("uri", entry.uri)
                    put("displayName", entry.displayName)
                    put("positionMs", entry.positionMs)
                    put("durationMs", entry.durationMs)
                    put("lastPlayedAt", entry.lastPlayedAt)
                })
            }
        })
        root.put("playlists", JSONArray().apply {
            backup.playlists.forEach { playlist ->
                put(JSONObject().apply {
                    put("id", playlist.id)
                    put("name", playlist.name)
                    put("createdAtMs", playlist.createdAtMs)
                    put("updatedAtMs", playlist.updatedAtMs)
                    put("videoUris", JSONArray().apply { playlist.videoUris.forEach(::put) })
                })
            }
        })
        root.put("metadata", JSONArray().apply {
            backup.metadata.forEach { metadata ->
                put(JSONObject().apply {
                    put("mediaUri", metadata.mediaUri)
                    put("updatedAtMs", metadata.updatedAtMs)
                    metadata.userTitle?.let { put("userTitle", it) }
                    metadata.kind?.let { put("kind", it.name) }
                    metadata.year?.let { put("year", it) }
                    metadata.genre?.let { put("genre", it) }
                    metadata.cast?.let { put("cast", it) }
                    metadata.season?.let { put("season", it) }
                    metadata.episode?.let { put("episode", it) }
                    metadata.collection?.let { put("collection", it) }
                    metadata.notes?.let { put("notes", it) }
                })
            }
        })
        root.put("transcripts", JSONArray().apply {
            backup.transcripts.forEach { transcript ->
                put(JSONObject().apply {
                    put("mediaUri", transcript.mediaUri)
                    put("languageTag", transcript.languageTag)
                    put("source", transcript.source.name)
                    put("updatedAtMs", transcript.updatedAtMs)
                    transcript.providerId?.let { put("providerId", it) }
                    transcript.modelId?.let { put("modelId", it) }
                    transcript.translatedFrom?.let { put("translatedFrom", it) }
                    transcript.translationProviderId?.let { put("translationProviderId", it) }
                    transcript.sourceLanguageTag?.let { put("sourceLanguageTag", it) }
                    transcript.detectionEvidence?.let { put("detectionEvidence", it) }
                    put("cues", JSONArray().apply {
                        transcript.cues.forEach { cue ->
                            put(JSONObject().apply {
                                put("startMs", cue.startMs)
                                put("endMs", cue.endMs)
                                put("text", cue.text)
                                cue.rawText?.let { put("rawText", it) }
                                cue.confidence?.let { put("confidence", it.toDouble()) }
                                cue.sourceText?.let { put("sourceText", it) }
                            })
                        }
                    })
                })
            }
        })
        root.put("collections", JSONArray().apply {
            backup.collections.forEach { collection ->
                put(JSONObject().apply {
                    put("id", collection.id)
                    put("name", collection.name)
                    put("rule", collection.rule.name)
                })
            }
        })
        root.put("settings", JSONObject().apply {
            backup.settings.forEach { (key, value) -> put(key, value) }
        })
        val canonical = canonicalJson(root)
        require(canonical.length <= MAX_SERIALIZED_CHARACTERS) {
            "حجم فایل پشتیبان از حد مجاز ۲۵ مگابایت بیشتر است."
        }
        root.put("checksum", sha256(canonical))
        return root.toString()
    }

    /** Rejects one record with a reason the UI can report, without discarding the file. */
    private class BackupRecordException(
        val reason: BackupSkipReason,
        message: String
    ) : IllegalArgumentException(message)

    /**
     * Strict decode: one malformed record rejects the whole file. Used where a partial apply
     * would be worse than none, such as the restore journal rollback.
     */
    fun decode(serialized: String): OsBackup = decodeInternal(serialized, skipped = null)

    /**
     * Tolerant decode for a user-selected backup file. The checksum, the schema version and the
     * per-section count limits stay strict, but a malformed record is skipped and reported
     * instead of discarding every valid record around it. A transcript is skipped whole when it
     * is invalid, because restoring a partial cue list would silently change subtitle timing.
     */
    fun decodeReporting(serialized: String): BackupDecodeReport {
        val skipped = mutableListOf<BackupSkippedRecord>()
        return BackupDecodeReport(decodeInternal(serialized, skipped), skipped.toList())
    }

    private fun decodeInternal(
        serialized: String,
        skipped: MutableList<BackupSkippedRecord>?
    ): OsBackup {
        require(serialized.isNotBlank()) { "فایل پشتیبان خالی است." }
        require(serialized.length <= MAX_SERIALIZED_CHARACTERS) { "فایل پشتیبان بیش از حد بزرگ است." }
        val root = JSONObject(serialized)
        val expectedChecksum = root.optString("checksum")
        require(expectedChecksum.isNotBlank()) {
            "فایل پشتیبان چک‌سام ندارد؛ نمی‌توان یکپارچگی آن را تأیید کرد."
        }
        root.remove("checksum")
        require(sha256(canonicalJson(root)).equals(expectedChecksum, ignoreCase = true)) {
            "چک‌سام فایل پشتیبان معتبر نیست؛ فایل تغییر کرده یا ناقص است."
        }
        val schemaVersion = root.optInt("schemaVersion", -1)
        require(schemaVersion in 1..OsBackup.CURRENT_SCHEMA_VERSION) {
            "نسخهٔ فایل پشتیبان با این نسخهٔ OS سازگار نیست."
        }
        val history = root.optJSONArray("history")
            .toObjectList(MAX_HISTORY, skipped, BackupSection.HISTORY, ::parseHistory)
        val playlists = root.optJSONArray("playlists")
            .toObjectList(MAX_PLAYLISTS, skipped, BackupSection.PLAYLISTS, ::parsePlaylist)
        val metadata = root.optJSONArray("metadata")
            .toObjectList(MAX_METADATA, skipped, BackupSection.METADATA, ::parseMetadata)
        val transcripts = root.optJSONArray("transcripts")
            .toObjectList(MAX_TRANSCRIPTS, skipped, BackupSection.TRANSCRIPTS, ::parseTranscript)
        val collections = root.optJSONArray("collections")
            .toObjectList(MAX_COLLECTIONS, skipped, BackupSection.COLLECTIONS, ::parseCollection)
        val settingsJson = root.optJSONObject("settings") ?: JSONObject()
        require(settingsJson.length() <= MAX_SETTINGS) { "تعداد تنظیمات فایل پشتیبان بیش از حد مجاز است." }
        val settings = buildMap {
            settingsJson.keys().forEach { key ->
                if (key.length <= 120) put(key, settingsJson.optString(key).take(2_000))
            }
        }
        return OsBackup(
            schemaVersion = schemaVersion,
            createdAtMs = root.optLong("createdAtMs", 0L).coerceAtLeast(0L),
            appVersion = root.optString("appVersion", "unknown").take(40),
            history = history,
            playlists = playlists,
            metadata = metadata,
            transcripts = transcripts,
            collections = collections,
            settings = settings
        )
    }

    private fun parseHistory(item: JSONObject) = BackupHistoryEntry(
        uri = item.requireString("uri", BackupSkipReason.MISSING_URI),
        displayName = item.optString("displayName", "Video").ifBlank { "Video" },
        positionMs = item.optLong("positionMs", 0L).coerceAtLeast(0L),
        durationMs = item.optLong("durationMs", 0L).coerceAtLeast(0L),
        lastPlayedAt = item.optLong("lastPlayedAt", 0L).coerceAtLeast(0L)
    )

    private fun parsePlaylist(item: JSONObject) = BackupPlaylist(
        id = item.requireString("id", BackupSkipReason.MISSING_ID),
        name = item.requireString("name", BackupSkipReason.MISSING_NAME),
        videoUris = item.optJSONArray("videoUris").toStringList(MAX_PLAYLIST_ITEMS),
        createdAtMs = item.optLong("createdAtMs", 0L).coerceAtLeast(0L),
        updatedAtMs = item.optLong("updatedAtMs", 0L).coerceAtLeast(0L)
    )

    private fun parseMetadata(item: JSONObject) = LocalMediaMetadata(
        mediaUri = item.requireString("mediaUri", BackupSkipReason.MISSING_URI),
        userTitle = item.optStringOrNull("userTitle"),
        kind = item.optStringOrNull("kind")?.let {
            runCatching { LocalMediaKind.valueOf(it) }.getOrNull()
        },
        year = item.optIntOrNull("year"),
        genre = item.optStringOrNull("genre"),
        cast = item.optStringOrNull("cast"),
        season = item.optIntOrNull("season"),
        episode = item.optIntOrNull("episode"),
        collection = item.optStringOrNull("collection"),
        notes = item.optStringOrNull("notes"),
        updatedAtMs = item.optLong("updatedAtMs", 0L).coerceAtLeast(0L)
    )

    private fun parseTranscript(item: JSONObject): BackupTranscript {
        val mediaUri = item.requireString("mediaUri", BackupSkipReason.MISSING_URI)
        val cueArray = item.optJSONArray("cues")
        if (cueArray != null && cueArray.length() > MAX_TRANSCRIPT_CUES) {
            throw BackupRecordException(
                BackupSkipReason.TOO_MANY_CUES,
                "تعداد دیالوگ‌های یک زیرنویس بیش از حد مجاز است."
            )
        }
        val cues = cueArray.toObjectList(
            MAX_TRANSCRIPT_CUES,
            skipped = null,
            section = BackupSection.TRANSCRIPTS,
            transform = ::parseCue
        )
        return BackupTranscript(
            mediaUri = mediaUri,
            languageTag = item.optString("languageTag", "und").take(24),
            source = runCatching { TranscriptSource.valueOf(item.optString("source")) }
                .getOrDefault(TranscriptSource.IMPORTED),
            updatedAtMs = item.optLong("updatedAtMs", 0L).coerceAtLeast(0L),
            cues = cues,
            providerId = item.optStringOrNull("providerId"),
            modelId = item.optStringOrNull("modelId"),
            translatedFrom = item.optStringOrNull("translatedFrom"),
            translationProviderId = item.optStringOrNull("translationProviderId"),
            sourceLanguageTag = item.optStringOrNull("sourceLanguageTag"),
            detectionEvidence = item.optStringOrNull("detectionEvidence")
        )
    }

    private fun parseCue(cue: JSONObject) = TranscriptCue(
        startMs = cue.optLong("startMs", -1L),
        endMs = cue.optLong("endMs", -1L),
        text = cue.optString("text"),
        rawText = cue.optStringOrNull("rawText"),
        confidence = if (cue.has("confidence") && !cue.isNull("confidence")) {
            cue.optDouble("confidence").toFloat().coerceIn(0f, 1f)
        } else {
            null
        },
        sourceText = cue.optStringOrNull("sourceText")
    )

    private fun parseCollection(item: JSONObject): SmartCollection {
        val id = item.requireString("id", BackupSkipReason.MISSING_ID)
        val name = item.requireString("name", BackupSkipReason.MISSING_NAME)
        val ruleName = item.requireString("rule", BackupSkipReason.UNKNOWN_RULE)
        val rule = try {
            SmartCollectionRule.valueOf(ruleName)
        } catch (error: IllegalArgumentException) {
            throw BackupRecordException(
                BackupSkipReason.UNKNOWN_RULE,
                "قاعدهٔ مجموعه در فایل پشتیبان ناشناخته است."
            )
        }
        return SmartCollection(id, name, rule)
    }

    /**
     * Rejects oversized payloads before any large JSON tree is allocated. The final
     * [MAX_SERIALIZED_CHARACTERS] check after canonicalization stays as the authoritative
     * guard; this preflight prevents an out-of-memory spike first.
     */
    private fun preflight(backup: OsBackup) {
        require(backup.history.size <= MAX_HISTORY) { "تعداد تاریخچهٔ فایل پشتیبان بیش از حد مجاز است." }
        require(backup.playlists.size <= MAX_PLAYLISTS) { "تعداد فهرست‌های فایل پشتیبان بیش از حد مجاز است." }
        require(backup.metadata.size <= MAX_METADATA) { "تعداد فرادادهٔ فایل پشتیبان بیش از حد مجاز است." }
        require(backup.transcripts.size <= MAX_TRANSCRIPTS) { "تعداد زیرنویس‌های فایل پشتیبان بیش از حد مجاز است." }
        require(backup.collections.size <= MAX_COLLECTIONS) { "تعداد مجموعه‌های فایل پشتیبان بیش از حد مجاز است." }
        require(backup.settings.size <= MAX_SETTINGS) { "تعداد تنظیمات فایل پشتیبان بیش از حد مجاز است." }
        var estimate = 512L
        estimate += backup.history.sumOf { escapedLength(it.uri) + escapedLength(it.displayName) + 64L }
        estimate += backup.playlists.sumOf { playlist ->
            escapedLength(playlist.id) + escapedLength(playlist.name) + 64L +
                playlist.videoUris.sumOf { escapedLength(it) + 3L }
        }
        estimate += backup.metadata.sumOf { metadata ->
            64L + escapedLength(metadata.mediaUri) + listOfNotNull(
                metadata.userTitle, metadata.genre, metadata.cast, metadata.collection, metadata.notes
            ).sumOf(::escapedLength)
        }
        backup.transcripts.forEach { transcript ->
            estimate += 128L + escapedLength(transcript.mediaUri)
            require(transcript.cues.size <= MAX_TRANSCRIPT_CUES) {
                "تعداد دیالوگ‌های یک زیرنویس بیش از حد مجاز است."
            }
            estimate += transcript.cues.sumOf {
                escapedLength(it.text) + escapedLength(it.rawText.orEmpty()) +
                    escapedLength(it.sourceText.orEmpty()) + 48L
            }
        }
        estimate += backup.settings.entries.sumOf { escapedLength(it.key) + escapedLength(it.value) + 8L }
        require(estimate <= MAX_SERIALIZED_CHARACTERS) {
            "حجم فایل پشتیبان از حد مجاز ۲۵ مگابایت بیشتر است."
        }
    }


    /** JSON escaping can expand control characters up to six characters. */
    private fun escapedLength(value: String): Long {
        var length = 2L
        value.forEach { character ->
            length += when (character) {
                '"', '\\', '\b', '\u000C', '\n', '\r', '\t' -> 2L
                in '\u0000'..'\u001F' -> 6L
                else -> 1L
            }
        }
        return length
    }

    private fun <T> JSONArray?.toObjectList(
        max: Int,
        skipped: MutableList<BackupSkippedRecord>?,
        section: BackupSection,
        transform: (JSONObject) -> T
    ): List<T> {
        if (this == null) return emptyList()
        require(length() <= max) { "تعداد رکوردهای فایل پشتیبان بیش از حد مجاز است." }
        val records = ArrayList<T>(length())
        for (index in 0 until length()) {
            val item = optJSONObject(index)
            if (item == null) {
                if (skipped == null) throw IllegalArgumentException("رکورد نامعتبر در فایل پشتیبان.")
                skipped += BackupSkippedRecord(section, index, BackupSkipReason.INVALID_RECORD)
                continue
            }
            if (skipped == null) {
                records += transform(item)
            } else {
                try {
                    records += transform(item)
                } catch (error: BackupRecordException) {
                    skipped += BackupSkippedRecord(section, index, error.reason)
                } catch (error: IllegalArgumentException) {
                    skipped += BackupSkippedRecord(section, index, BackupSkipReason.INVALID_RECORD)
                }
            }
        }
        return records
    }

    private fun JSONArray?.toStringList(max: Int): List<String> {
        if (this == null) return emptyList()
        require(length() <= max) { "تعداد شناسه‌های فایل پشتیبان بیش از حد مجاز است." }
        return (0 until length()).mapNotNull { index -> optString(index).takeIf { it.isNotBlank() } }
    }

    private fun JSONObject.requireString(key: String, reason: BackupSkipReason): String =
        optString(key).takeIf { it.isNotBlank() }
            ?: throw BackupRecordException(reason, "فیلد «$key» در فایل پشتیبان معتبر نیست.")

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun canonicalJson(value: Any?): String = when (value) {
        null, JSONObject.NULL -> "null"
        is JSONObject -> value.keys().asSequence().sorted().joinToString(",", "{", "}") { key ->
            JSONObject.quote(key) + ":" + canonicalJson(value.get(key))
        }
        is JSONArray -> (0 until value.length()).joinToString(",", "[", "]") { index ->
            canonicalJson(value.get(index))
        }
        is String -> JSONObject.quote(value)
        is Number, is Boolean -> value.toString()
        else -> JSONObject.quote(value.toString())
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}

object BackupMerger {
    fun mergeHistory(
        current: List<MediaLibraryEntry>,
        imported: List<BackupHistoryEntry>
    ): List<MediaLibraryEntry> {
        val merged = current.associateBy { it.uri }.toMutableMap()
        imported.forEach { entry ->
            val candidate = entry.toEntry()
            val existing = merged[candidate.uri]
            if (existing == null || candidate.lastPlayedAt >= existing.lastPlayedAt) {
                merged[candidate.uri] = candidate
            }
        }
        return merged.values.sortedByDescending { it.lastPlayedAt }
    }

    fun mergePlaylists(
        current: List<LocalPlaylist>,
        imported: List<BackupPlaylist>
    ): List<LocalPlaylist> {
        val merged = current.associateBy { it.id }.toMutableMap()
        imported.forEach { entry ->
            val candidate = entry.toPlaylist()
            val existing = merged[candidate.id]
            if (existing == null || candidate.updatedAtMs >= existing.updatedAtMs) {
                merged[candidate.id] = candidate
            }
        }
        return merged.values.sortedBy { it.createdAtMs }
    }

    fun mergeMetadata(
        current: Map<String, LocalMediaMetadata>,
        imported: List<LocalMediaMetadata>
    ): Map<String, LocalMediaMetadata> {
        val merged = current.toMutableMap()
        imported.forEach { candidate ->
            val existing = merged[candidate.mediaUri]
            if (existing == null || candidate.updatedAtMs >= existing.updatedAtMs) {
                merged[candidate.mediaUri] = candidate
            }
        }
        return merged
    }

    fun mergeTranscripts(
        current: Map<String, VideoTranscript>,
        imported: List<BackupTranscript>
    ): Map<String, VideoTranscript> {
        val merged = current.toMutableMap()
        imported.forEach { entry ->
            val candidate = entry.toTranscript()
            val existing = merged[candidate.mediaUri]
            if (existing == null || candidate.updatedAtMs >= existing.updatedAtMs) {
                merged[candidate.mediaUri] = candidate
            }
        }
        return merged
    }
}
