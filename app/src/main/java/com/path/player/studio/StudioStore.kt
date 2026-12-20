package com.path.player.studio

import android.content.Context
import android.content.SharedPreferences
import com.path.player.core.io.AtomicFileWriter
import com.path.player.core.model.MediaIdentity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Local-only persistence for OS 2.0 studio data. Nothing is uploaded.
 *
 * Metadata, analytics and settings live in app-private SharedPreferences;
 * transcripts live in individual app-private files so large documents do not
 * bloat a single preference value.
 *
 * Every JSON-backed preference quarantines the raw payload on a parse failure before it
 * can be overwritten by the next write. This mirrors the media-history store: a corrupt
 * value must stay recoverable instead of silently becoming an empty collection.
 */
class StudioStore internal constructor(
    private val preferences: SharedPreferences,
    private val transcriptDirectory: File
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE),
        File(context.applicationContext.filesDir, "studio/transcripts")
    )

    init {
        synchronized(TRANSCRIPT_LOCK) { TranscriptFileSet.recover(transcriptDirectory) }
    }

    @Synchronized
    fun metadata(): Map<String, LocalMediaMetadata> {
        val raw = preferences.getString(KEY_METADATA, "{}") ?: "{}"
        val root = try {
            JSONObject(raw)
        } catch (failure: Throwable) {
            quarantine(KEY_METADATA, raw)
            return emptyMap()
        }
        var malformed = false
        val parsed = buildMap {
            root.keys().forEach { key ->
                val item = root.optJSONObject(key)
                val metadata = item?.let { runCatching { metadataFromJson(it) }.getOrNull() }
                if (metadata == null || metadata.mediaUri.isBlank()) {
                    malformed = true
                    return@forEach
                }
                if (!MediaIdentity.isVault(metadata.mediaUri)) put(metadata.mediaUri, metadata)
            }
        }
        if (malformed) quarantine(KEY_METADATA, raw)
        return parsed
    }

    @Synchronized
    fun saveMetadata(metadata: LocalMediaMetadata) {
        require(!MediaIdentity.isVault(metadata.mediaUri)) {
            "Vault media metadata must stay inside the encrypted vault."
        }
        require(LocalMetadataRules.validate(metadata).isEmpty()) {
            LocalMetadataRules.validate(metadata).joinToString(" ")
        }
        val current = metadata().toMutableMap()
        current[metadata.mediaUri] = metadata
        persistMetadata(current.values)
    }

    @Synchronized
    fun deleteMetadata(mediaUri: String) {
        persistMetadata(metadata().values.filterNot { it.mediaUri == mediaUri })
    }

    @Synchronized
    fun replaceMetadata(values: Collection<LocalMediaMetadata>) {
        persistMetadata(values.filterNot { MediaIdentity.isVault(it.mediaUri) }, durable = true)
    }

    /**
     * Loads every stored transcript in a deterministic order. It must not cap the result:
     * callers merge this set and later replace the directory, so a hidden tail would be
     * deleted. Unreadable files are skipped, never used to truncate the set.
     */
    fun transcripts(): Map<String, VideoTranscript> = synchronized(TRANSCRIPT_LOCK) {
        TranscriptFileSet.recover(transcriptDirectory)
        if (!transcriptDirectory.isDirectory) return@synchronized emptyMap()
        transcriptDirectory.listFiles()
            ?.asSequence()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.filter { it.length() <= MAX_TRANSCRIPT_FILE_BYTES }
            ?.sortedBy { it.name }
            ?.mapNotNull { file ->
                runCatching {
                    val root = JSONObject(file.readText(Charsets.UTF_8))
                    transcriptFromJson(root)
                }.getOrNull()
                    ?.takeIf { it.mediaUri.isNotBlank() }
                    ?.takeUnless { MediaIdentity.isVault(it.mediaUri) }
            }
            ?.associateBy { it.mediaUri }
            ?: emptyMap()
    }

    fun transcript(mediaUri: String): VideoTranscript? = synchronized(TRANSCRIPT_LOCK) {
        if (mediaUri.isBlank() || MediaIdentity.isVault(mediaUri)) return@synchronized null
        val file = transcriptFile(mediaUri)
        if (!file.isFile) return@synchronized null
        if (file.length() > MAX_TRANSCRIPT_FILE_BYTES) return@synchronized null
        runCatching { transcriptFromJson(JSONObject(file.readText(Charsets.UTF_8))) }.getOrNull()
    }

    fun saveTranscript(transcript: VideoTranscript) = synchronized(TRANSCRIPT_LOCK) {
        require(transcript.mediaUri.isNotBlank()) { "Transcript media URI cannot be blank." }
        require(!MediaIdentity.isVault(transcript.mediaUri)) {
            "Vault transcripts must stay inside the encrypted vault."
        }
        transcriptDirectory.mkdirs()
        val target = transcriptFile(transcript.mediaUri)
        AtomicFileWriter.writeText(target, transcriptToJson(transcript).toString())
    }

    fun deleteTranscript(mediaUri: String): Boolean = synchronized(TRANSCRIPT_LOCK) {
        if (mediaUri.isBlank() || MediaIdentity.isVault(mediaUri)) return@synchronized false
        val file = transcriptFile(mediaUri)
        !file.exists() || file.delete()
    }

    /**
     * Removes transcript files written by older builds for vault media. Those files are
     * unencrypted, so keeping them after the vault isolation fix would leak subtitle text.
     */
    fun purgeLegacyVaultTranscripts(): Int = synchronized(TRANSCRIPT_LOCK) {
        if (!transcriptDirectory.isDirectory) return@synchronized 0
        var removed = 0
        transcriptDirectory.listFiles()?.forEach { file ->
            if (!file.isFile || !file.name.endsWith(".json")) return@forEach
            if (file.length() > MAX_TRANSCRIPT_FILE_BYTES) {
                // A transcript can exceed the parse bound but still start with its mediaUri.
                if (oversizedFileIsVaultTranscript(file) && file.delete()) removed++
                return@forEach
            }
            val parsed = runCatching {
                transcriptFromJson(JSONObject(file.readText(Charsets.UTF_8)))
            }.getOrNull()
            if (parsed != null && MediaIdentity.isVault(parsed.mediaUri) && file.delete()) removed++
        }
        removed
    }

    /**
     * Removes vault references that older builds wrote into unencrypted Studio preferences.
     * Malformed rows are left untouched so quarantine can still recover them; only vault
     * rows are dropped. Returns the number of entries removed.
     */
    @Synchronized
    fun purgeLegacyVaultData(): Int {
        var removed = 0
        removed += purgeVaultMetadata()
        removed += purgeVaultWatchEvents()
        removed += purgeVaultFavoritesSetting()
        return removed
    }

    private fun purgeVaultMetadata(): Int {
        val raw = preferences.getString(KEY_METADATA, null) ?: return 0
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return 0
        val filtered = JSONObject()
        var removed = 0
        root.keys().forEach { key ->
            val item = root.optJSONObject(key)
            val uri = item?.optString("mediaUri").orEmpty()
            if (MediaIdentity.isVault(key) || MediaIdentity.isVault(uri)) {
                removed++
            } else {
                filtered.put(key, if (root.isNull(key)) JSONObject.NULL else root.opt(key))
            }
        }
        if (removed == 0) return 0
        return if (preferences.edit().putString(KEY_METADATA, filtered.toString()).commit()) removed else 0
    }

    private fun purgeVaultWatchEvents(): Int {
        val raw = preferences.getString(KEY_WATCH_EVENTS, null) ?: return 0
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return 0
        val filtered = JSONArray()
        var removed = 0
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index)
            if (MediaIdentity.isVault(item?.optString("mediaUri").orEmpty())) {
                removed++
            } else {
                filtered.put(if (array.isNull(index)) JSONObject.NULL else array.opt(index))
            }
        }
        if (removed == 0) return 0
        return if (preferences.edit().putString(KEY_WATCH_EVENTS, filtered.toString()).commit()) removed else 0
    }

    private fun purgeVaultFavoritesSetting(): Int {
        val raw = preferences.getString(KEY_SETTINGS, null) ?: return 0
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return 0
        val favoritesRaw = root.optString(FAVORITES_SETTING_KEY, "")
        if (favoritesRaw.isBlank()) return 0
        val favorites = runCatching { JSONArray(favoritesRaw) }.getOrNull() ?: return 0
        val filtered = JSONArray()
        var removed = 0
        for (index in 0 until favorites.length()) {
            val uri = favorites.optString(index)
            if (MediaIdentity.isVault(uri)) {
                removed++
            } else if (uri.isNotBlank()) {
                filtered.put(uri)
            }
        }
        if (removed == 0) return 0
        root.put(FAVORITES_SETTING_KEY, filtered.toString())
        return if (preferences.edit().putString(KEY_SETTINGS, root.toString()).commit()) removed else 0
    }

    private fun oversizedFileIsVaultTranscript(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val buffer = ByteArray(OVERSIZED_PREFIX_BYTES)
            val read = input.read(buffer)
            if (read <= 0) return@use false
            val prefix = String(buffer, 0, read, Charsets.UTF_8)
            val keyIndex = prefix.indexOf("\"mediaUri\"")
            if (keyIndex < 0) return@use false
            val colon = prefix.indexOf(':', keyIndex)
            if (colon < 0) return@use false
            val open = prefix.indexOf('"', colon + 1)
            if (open < 0) return@use false
            val close = prefix.indexOf('"', open + 1)
            if (close < 0) return@use false
            MediaIdentity.isVault(prefix.substring(open + 1, close))
        }
    }.getOrDefault(false)

    /**
     * Writes every replacement before deleting old files. A failure leaves the
     * previous transcripts in place instead of emptying the directory first.
     */
    fun replaceTranscripts(values: Collection<VideoTranscript>) = synchronized(TRANSCRIPT_LOCK) {
        val targets = LinkedHashMap<File, String?>()
        values.filterNot { MediaIdentity.isVault(it.mediaUri) }.forEach { transcript ->
            require(transcript.mediaUri.isNotBlank()) { "Transcript media URI cannot be blank." }
            targets[transcriptFile(transcript.mediaUri)] = transcriptToJson(transcript).toString()
        }
        // A corrupt or oversized file cannot be represented in the parsed map. Keep it on
        // disk instead of letting replace delete evidence the user may still recover.
        transcriptDirectory.listFiles()
            ?.asSequence()
            ?.filter { it.isFile && it.name.endsWith(".json") && it !in targets }
            ?.filter { file ->
                file.length() > MAX_TRANSCRIPT_FILE_BYTES ||
                    runCatching {
                        transcriptFromJson(JSONObject(file.readText(Charsets.UTF_8)))
                    }.getOrNull()?.let { it.mediaUri.isBlank() } != false
            }
            ?.forEach { targets[it] = null }
        TranscriptFileSet.replace(transcriptDirectory, targets)
    }

    @Synchronized
    fun watchEvents(): List<WatchEvent> {
        val raw = preferences.getString(KEY_WATCH_EVENTS, "[]") ?: "[]"
        val array = try {
            JSONArray(raw)
        } catch (failure: Throwable) {
            quarantine(KEY_WATCH_EVENTS, raw)
            return emptyList()
        }
        var malformed = false
        val events = (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index)
            if (item == null) {
                malformed = true
                return@mapNotNull null
            }
            val uri = item.optString("mediaUri")
            val watched = item.optLong("watchedMs", 0L)
            if (uri.isBlank() || watched <= 0L || MediaIdentity.isVault(uri)) return@mapNotNull null
            WatchEvent(uri, item.optLong("epochDay", 0L), watched)
        }
        if (malformed) quarantine(KEY_WATCH_EVENTS, raw)
        return events
    }

    @Synchronized
    fun recordWatch(mediaUri: String, watchedMs: Long, nowMs: Long = System.currentTimeMillis()) {
        if (watchedMs <= 0L || MediaIdentity.isVault(mediaUri)) return
        val updated = WatchAnalytics.addWatch(watchEvents(), mediaUri, watchedMs, nowMs)
        val array = JSONArray()
        updated.forEach { event ->
            array.put(JSONObject().apply {
                put("mediaUri", event.mediaUri)
                put("epochDay", event.epochDay)
                put("watchedMs", event.watchedMs)
            })
        }
        preferences.edit().putString(KEY_WATCH_EVENTS, array.toString()).apply()
    }

    @Synchronized
    fun clearWatchHistory() {
        preferences.edit().remove(KEY_WATCH_EVENTS).apply()
    }

    @Synchronized
    fun settings(): Map<String, String> {
        val raw = preferences.getString(KEY_SETTINGS, "{}") ?: "{}"
        val root = try {
            JSONObject(raw)
        } catch (failure: Throwable) {
            quarantine(KEY_SETTINGS, raw)
            return emptyMap()
        }
        return buildMap {
            root.keys().forEach { key ->
                if (key.length <= 120) put(key, root.optString(key).take(2_000))
            }
        }
    }

    @Synchronized
    fun setting(key: String, defaultValue: String = ""): String = settings()[key] ?: defaultValue

    @Synchronized
    fun putSetting(key: String, value: String) {
        require(key.isNotBlank() && key.length <= 120) { "Setting key is invalid." }
        require(value.length <= 2_000) { "Setting value is too long." }
        val updated = settings().toMutableMap()
        updated[key] = value
        persistSettings(updated)
    }

    @Synchronized
    fun replaceSettings(settings: Map<String, String>) {
        persistSettings(settings.filterKeys { it.length <= 120 }, durable = true)
    }

    @Synchronized
    fun userCollections(): List<SmartCollection> {
        val raw = preferences.getString(KEY_COLLECTIONS, "[]") ?: "[]"
        val array = try {
            JSONArray(raw)
        } catch (failure: Throwable) {
            quarantine(KEY_COLLECTIONS, raw)
            return emptyList()
        }
        var malformed = false
        val collections = (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index)
            if (item == null) {
                malformed = true
                return@mapNotNull null
            }
            val rule = runCatching { SmartCollectionRule.valueOf(item.optString("rule")) }.getOrNull()
            val id = item.optString("id")
            val name = item.optString("name")
            if (rule == null || id.isBlank() || name.isBlank()) {
                malformed = true
                return@mapNotNull null
            }
            SmartCollection(id, name, rule)
        }
        if (malformed) quarantine(KEY_COLLECTIONS, raw)
        return collections
    }

    @Synchronized
    fun saveUserCollection(collection: SmartCollection) {
        val updated = userCollections().filterNot { it.id == collection.id } + collection
        require(updated.size <= MAX_USER_COLLECTIONS) {
            "تعداد مجموعه‌های ذخیره‌شده از حد مجاز بیشتر است."
        }
        persistCollections(updated)
    }

    @Synchronized
    fun replaceUserCollections(collections: List<SmartCollection>) {
        require(collections.size <= MAX_USER_COLLECTIONS) {
            "تعداد مجموعه‌های فایل پشتیبان بیش از حد مجاز است."
        }
        persistCollections(collections, durable = true)
    }

    @Synchronized
    fun deleteUserCollection(id: String) {
        persistCollections(userCollections().filterNot { it.id == id })
    }

    @Suppress("ApplySharedPref") // Restore must be durable before the next store is replaced.
    private fun persistCollections(values: List<SmartCollection>, durable: Boolean = false) {
        val array = JSONArray()
        values.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("rule", item.rule.name)
            })
        }
        val editor = preferences.edit().putString(KEY_COLLECTIONS, array.toString())
        if (durable) check(editor.commit()) { "فهرست مجموعه‌ها روی حافظه ذخیره نشد." } else editor.apply()
    }

    @Suppress("ApplySharedPref") // Restore must be durable before the next store is replaced.
    private fun persistMetadata(values: Collection<LocalMediaMetadata>, durable: Boolean = false) {
        val root = JSONObject()
        values.forEach { metadata -> root.put(metadata.mediaUri, metadataToJson(metadata)) }
        val editor = preferences.edit().putString(KEY_METADATA, root.toString())
        if (durable) check(editor.commit()) { "فراداده روی حافظه ذخیره نشد." } else editor.apply()
    }

    @Suppress("ApplySharedPref") // Restore must be durable before the next store is replaced.
    private fun persistSettings(values: Map<String, String>, durable: Boolean = false) {
        val root = JSONObject()
        values.forEach { (key, value) -> root.put(key, value) }
        val editor = preferences.edit().putString(KEY_SETTINGS, root.toString())
        if (durable) check(editor.commit()) { "تنظیمات روی حافظه ذخیره نشد." } else editor.apply()
    }

    /** True when any JSON preference failed to parse and its raw payload was preserved. */
    fun hasQuarantinedData(): Boolean = QUARANTINE_KEYS.any { preferences.contains(it) }

    /** Raw payload kept aside after a parse failure for [key], or null when none was kept. */
    fun quarantinedPayload(key: String): String? =
        preferences.getString(quarantineKey(key), null)

    fun clearQuarantine() {
        val editor = preferences.edit()
        QUARANTINE_KEYS.forEach { editor.remove(it) }
        editor.apply()
    }

    /**
     * Keeps the first corrupt payload for [key] so a later write cannot erase it. Vault
     * references are redacted: quarantine storage is unencrypted and must not leak them.
     */
    @Suppress("ApplySharedPref") // Must be durable before any later write can overwrite the corrupt value.
    private fun quarantine(key: String, raw: String) {
        if (raw.isBlank()) return
        val quarantineKey = quarantineKey(key)
        if (preferences.contains(quarantineKey)) return
        preferences.edit()
            .putString(quarantineKey, redactVaultReferences(raw))
            .putLong(quarantineTimestampKey(key), System.currentTimeMillis())
            .commit()
    }

    private fun quarantineKey(key: String): String = "$key$QUARANTINE_SUFFIX"

    private fun quarantineTimestampKey(key: String): String =
        "${quarantineKey(key)}$QUARANTINE_TIMESTAMP_SUFFIX"

    private fun redactVaultReferences(raw: String): String =
        raw.replace(VAULT_URI_PATTERN, "[redacted]")

    private fun transcriptFile(mediaUri: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(mediaUri.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(transcriptDirectory, "$digest.json")
    }

    private fun metadataToJson(metadata: LocalMediaMetadata): JSONObject = JSONObject().apply {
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
    }

    private fun metadataFromJson(item: JSONObject): LocalMediaMetadata = LocalMediaMetadata(
        mediaUri = item.optString("mediaUri"),
        userTitle = item.optStringOrNull("userTitle"),
        kind = item.optStringOrNull("kind")?.let { runCatching { LocalMediaKind.valueOf(it) }.getOrNull() },
        year = item.optIntOrNull("year"),
        genre = item.optStringOrNull("genre"),
        cast = item.optStringOrNull("cast"),
        season = item.optIntOrNull("season"),
        episode = item.optIntOrNull("episode"),
        collection = item.optStringOrNull("collection"),
        notes = item.optStringOrNull("notes"),
        updatedAtMs = item.optLong("updatedAtMs", 0L).coerceAtLeast(0L)
    )

    private fun transcriptToJson(transcript: VideoTranscript): JSONObject = JSONObject().apply {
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
    }

    private fun transcriptFromJson(root: JSONObject): VideoTranscript {
        val cuesJson = root.optJSONArray("cues") ?: JSONArray()
        require(cuesJson.length() <= MAX_TRANSCRIPT_CUES) { "Transcript contains too many cues." }
        val cues = (0 until cuesJson.length()).map { index ->
            val item = cuesJson.getJSONObject(index)
            TranscriptCue(
                startMs = item.getLong("startMs"),
                endMs = item.getLong("endMs"),
                text = item.getString("text"),
                rawText = item.optStringOrNull("rawText"),
                confidence = if (item.has("confidence") && !item.isNull("confidence")) {
                    item.optDouble("confidence").toFloat().coerceIn(0f, 1f)
                } else {
                    null
                },
                sourceText = item.optStringOrNull("sourceText")?.takeIf { it.isNotBlank() }
            )
        }
        return VideoTranscript(
            mediaUri = root.optString("mediaUri"),
            languageTag = root.optString("languageTag", "und").take(24),
            cues = cues,
            source = runCatching { TranscriptSource.valueOf(root.optString("source")) }
                .getOrDefault(TranscriptSource.IMPORTED),
            updatedAtMs = root.optLong("updatedAtMs", 0L).coerceAtLeast(0L),
            providerId = root.optStringOrNull("providerId"),
            modelId = root.optStringOrNull("modelId"),
            translatedFrom = root.optStringOrNull("translatedFrom"),
            translationProviderId = root.optStringOrNull("translationProviderId"),
            sourceLanguageTag = root.optStringOrNull("sourceLanguageTag"),
            detectionEvidence = root.optStringOrNull("detectionEvidence")
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    companion object {
        const val PREFERENCES_NAME = "os_studio_v2"
        const val KEY_METADATA = "metadata"
        const val KEY_WATCH_EVENTS = "watch_events"
        const val KEY_SETTINGS = "settings"
        const val KEY_COLLECTIONS = "user_collections"
        const val QUARANTINE_SUFFIX = "_quarantine"
        const val QUARANTINE_TIMESTAMP_SUFFIX = "_at"
        val QUARANTINE_KEYS = listOf(
            KEY_METADATA + QUARANTINE_SUFFIX,
            KEY_WATCH_EVENTS + QUARANTINE_SUFFIX,
            KEY_SETTINGS + QUARANTINE_SUFFIX,
            KEY_COLLECTIONS + QUARANTINE_SUFFIX
        )
        val VAULT_URI_PATTERN = Regex("osvault:[^\"\\s,}]*")
        const val MAX_TRANSCRIPT_CUES = 100_000
        const val MAX_TRANSCRIPT_FILE_BYTES = 32L * 1024L * 1024L
        const val FAVORITES_SETTING_KEY = "favorites.uris"
        private const val OVERSIZED_PREFIX_BYTES = 64 * 1024
        const val MAX_USER_COLLECTIONS = 100

        /** Serializes transcript file access across every StudioStore instance. */
        private val TRANSCRIPT_LOCK = Any()
    }
}
