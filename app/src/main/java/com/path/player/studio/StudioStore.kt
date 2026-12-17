package com.path.player.studio

import android.content.Context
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
 */
class StudioStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val transcriptDirectory = File(appContext.filesDir, "studio/transcripts")

    @Synchronized
    fun metadata(): Map<String, LocalMediaMetadata> {
        val raw = preferences.getString(KEY_METADATA, "{}") ?: "{}"
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                root.keys().forEach { key ->
                    root.optJSONObject(key)?.let { item ->
                        runCatching { metadataFromJson(item) }.getOrNull()
                            ?.takeUnless { MediaIdentity.isVault(it.mediaUri) }
                            ?.let { put(it.mediaUri, it) }
                    }
                }
            }
        }.getOrDefault(emptyMap())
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
        persistMetadata(values.filterNot { MediaIdentity.isVault(it.mediaUri) })
    }

    /**
     * Loads every stored transcript in a deterministic order. It must not cap the result:
     * callers merge this set and later replace the directory, so a hidden tail would be
     * deleted. Unreadable files are skipped, never used to truncate the set.
     */
    fun transcripts(): Map<String, VideoTranscript> {
        if (!transcriptDirectory.isDirectory) return emptyMap()
        return transcriptDirectory.listFiles()
            ?.asSequence()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.sortedBy { it.name }
            ?.mapNotNull { file ->
                runCatching {
                    val root = JSONObject(file.readText(Charsets.UTF_8))
                    transcriptFromJson(root)
                }.getOrNull()?.takeUnless { MediaIdentity.isVault(it.mediaUri) }
            }
            ?.associateBy { it.mediaUri }
            ?: emptyMap()
    }

    fun transcript(mediaUri: String): VideoTranscript? {
        if (MediaIdentity.isVault(mediaUri)) return null
        val file = transcriptFile(mediaUri)
        if (!file.isFile) return null
        return runCatching { transcriptFromJson(JSONObject(file.readText(Charsets.UTF_8))) }.getOrNull()
    }

    @Synchronized
    fun saveTranscript(transcript: VideoTranscript) {
        require(transcript.mediaUri.isNotBlank()) { "Transcript media URI cannot be blank." }
        require(!MediaIdentity.isVault(transcript.mediaUri)) {
            "Vault transcripts must stay inside the encrypted vault."
        }
        transcriptDirectory.mkdirs()
        val target = transcriptFile(transcript.mediaUri)
        AtomicFileWriter.writeText(target, transcriptToJson(transcript).toString())
    }

    @Synchronized
    fun deleteTranscript(mediaUri: String): Boolean {
        val file = transcriptFile(mediaUri)
        return !file.exists() || file.delete()
    }

    /**
     * Writes every replacement before deleting old files. A failure leaves the
     * previous transcripts in place instead of emptying the directory first.
     */
    @Synchronized
    fun replaceTranscripts(values: Collection<VideoTranscript>) {
        val targets = LinkedHashMap<File, String>()
        values.filterNot { MediaIdentity.isVault(it.mediaUri) }.forEach { transcript ->
            require(transcript.mediaUri.isNotBlank()) { "Transcript media URI cannot be blank." }
            targets[transcriptFile(transcript.mediaUri)] = transcriptToJson(transcript).toString()
        }
        // A corrupt file cannot be represented in the parsed map. Keep it on disk instead of
        // letting replace delete evidence the user may still recover manually.
        val unreadable = transcriptDirectory.listFiles()
            ?.asSequence()
            ?.filter { it.isFile && it.name.endsWith(".json") && it !in targets }
            ?.filter { file ->
                runCatching { transcriptFromJson(JSONObject(file.readText(Charsets.UTF_8))) }.isFailure
            }
            ?.associateWith { it.readText(Charsets.UTF_8) }
            ?.toMap()
            .orEmpty()
        TranscriptFileSet.replace(transcriptDirectory, targets + unreadable)
    }

    @Synchronized
    fun watchEvents(): List<WatchEvent> {
        val raw = preferences.getString(KEY_WATCH_EVENTS, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val uri = item.optString("mediaUri")
                val watched = item.optLong("watchedMs", 0L)
                if (uri.isBlank() || watched <= 0L || MediaIdentity.isVault(uri)) return@mapNotNull null
                WatchEvent(uri, item.optLong("epochDay", 0L), watched)
            }
        }.getOrDefault(emptyList())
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
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                root.keys().forEach { key ->
                    if (key.length <= 120) put(key, root.optString(key).take(2_000))
                }
            }
        }.getOrDefault(emptyMap())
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
        persistSettings(settings.filterKeys { it.length <= 120 })
    }

    @Synchronized
    fun userCollections(): List<SmartCollection> {
        val raw = preferences.getString(KEY_COLLECTIONS, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val rule = runCatching { SmartCollectionRule.valueOf(item.optString("rule")) }.getOrNull()
                    ?: return@mapNotNull null
                val id = item.optString("id")
                val name = item.optString("name")
                if (id.isBlank() || name.isBlank()) null else SmartCollection(id, name, rule)
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun saveUserCollection(collection: SmartCollection) {
        val updated = (userCollections().filterNot { it.id == collection.id } + collection)
            .take(MAX_USER_COLLECTIONS)
        val array = JSONArray()
        updated.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("rule", item.rule.name)
            })
        }
        preferences.edit().putString(KEY_COLLECTIONS, array.toString()).apply()
    }

    @Synchronized
    fun replaceUserCollections(collections: List<SmartCollection>) {
        val updated = collections.take(MAX_USER_COLLECTIONS)
        val array = JSONArray()
        updated.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("rule", item.rule.name)
            })
        }
        preferences.edit().putString(KEY_COLLECTIONS, array.toString()).apply()
    }

    @Synchronized
    fun deleteUserCollection(id: String) {
        val updated = userCollections().filterNot { it.id == id }
        val array = JSONArray()
        updated.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("rule", item.rule.name)
            })
        }
        preferences.edit().putString(KEY_COLLECTIONS, array.toString()).apply()
    }

    private fun persistMetadata(values: Collection<LocalMediaMetadata>) {
        val root = JSONObject()
        values.forEach { metadata -> root.put(metadata.mediaUri, metadataToJson(metadata)) }
        preferences.edit().putString(KEY_METADATA, root.toString()).apply()
    }

    private fun persistSettings(values: Map<String, String>) {
        val root = JSONObject()
        values.forEach { (key, value) -> root.put(key, value) }
        preferences.edit().putString(KEY_SETTINGS, root.toString()).apply()
    }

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
        put("cues", JSONArray().apply {
            transcript.cues.forEach { cue ->
                put(JSONObject().apply {
                    put("startMs", cue.startMs)
                    put("endMs", cue.endMs)
                    put("text", cue.text)
                    cue.rawText?.let { put("rawText", it) }
                    cue.confidence?.let { put("confidence", it.toDouble()) }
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
                }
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
            translationProviderId = root.optStringOrNull("translationProviderId")
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private companion object {
        const val PREFERENCES_NAME = "os_studio_v2"
        const val KEY_METADATA = "metadata"
        const val KEY_WATCH_EVENTS = "watch_events"
        const val KEY_SETTINGS = "settings"
        const val KEY_COLLECTIONS = "user_collections"
        const val MAX_TRANSCRIPT_CUES = 100_000
        const val MAX_USER_COLLECTIONS = 30
    }
}
