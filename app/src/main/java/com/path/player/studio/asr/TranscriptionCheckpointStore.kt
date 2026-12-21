package com.path.player.studio.asr

import android.content.Context
import com.path.player.core.io.AtomicFileWriter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

data class TranscriptionCheckpoint(
    val mediaUri: String,
    val modelId: String,
    val languageTag: String?,
    val words: List<AsrWord>,
    val updatedAtMs: Long
) {
    /**
     * Seek slightly before the last recognized word so the resumed recognizer
     * has acoustic context. The provider drops re-recognized words that begin
     * before the last saved word.
     */
    val resumeFromMs: Long
        get() {
            val lastEnd = words.maxOfOrNull { it.endMs } ?: 0L
            return (lastEnd - RESUME_OVERLAP_MS).coerceAtLeast(0L)
        }

    companion object {
        const val RESUME_OVERLAP_MS = 1_500L
    }
}

/**
 * Stores a bounded, resumable word checkpoint for a (media, model) pair.
 * Checkpoints contain recognized text only; no audio is copied.
 */
class TranscriptionCheckpointStore(private val directory: File) {
    constructor(context: Context) : this(File(context.applicationContext.filesDir, "studio/asr"))

    fun exists(mediaUri: String, modelId: String): Boolean = fileFor(mediaUri, modelId).isFile

    fun load(mediaUri: String, modelId: String): TranscriptionCheckpoint? =
        synchronized(lockFor(mediaUri, modelId)) {
            val file = fileFor(mediaUri, modelId)
            if (!file.isFile) return@synchronized null
            if (file.length() > MAX_CHECKPOINT_BYTES) {
                quarantine(file)
                return@synchronized null
            }
            val checkpoint = runCatching {
                val root = JSONObject(file.readText(Charsets.UTF_8))
                require(root.optInt("version", 0) == VERSION) { "Unsupported checkpoint version." }
                require(root.optString("mediaUri") == mediaUri) { "Checkpoint media mismatch." }
                require(root.optString("modelId") == modelId) { "Checkpoint model mismatch." }
                val rows = root.optJSONArray("words") ?: JSONArray()
                require(rows.length() <= MAX_WORDS) { "Checkpoint has too many words." }
                val words = ArrayList<AsrWord>(rows.length())
                for (index in 0 until rows.length()) {
                    val row = rows.optJSONObject(index)
                        ?: error("Checkpoint word row is not an object.")
                    val text = row.optString("text").trim()
                    val start = row.optLong("startMs", -1L)
                    val end = row.optLong("endMs", -1L)
                    require(text.isNotEmpty() && start >= 0L && end > start) {
                        "Checkpoint word row is malformed."
                    }
                    val confidence = if (row.has("confidence")) {
                        val value = row.optDouble("confidence")
                        require(value.isFinite() && value in 0.0..1.0) {
                            "Checkpoint confidence is malformed."
                        }
                        value.toFloat()
                    } else {
                        null
                    }
                    words += AsrWord(text, start, end, confidence)
                }
                TranscriptionCheckpoint(
                    mediaUri = mediaUri,
                    modelId = modelId,
                    languageTag = root.optString("languageTag").takeIf { it.isNotBlank() },
                    words = words.sortedBy { it.startMs },
                    updatedAtMs = root.optLong("updatedAtMs", 0L).coerceAtLeast(0L)
                )
            }.getOrNull()
            if (checkpoint == null) quarantine(file)
            checkpoint
        }

    @Synchronized
    fun save(checkpoint: TranscriptionCheckpoint): Boolean =
        synchronized(lockFor(checkpoint.mediaUri, checkpoint.modelId)) {
            if (checkpoint.words.size > MAX_WORDS) return@synchronized false
            runCatching {
                directory.mkdirs()
                val target = fileFor(checkpoint.mediaUri, checkpoint.modelId)
                val rows = JSONArray()
                checkpoint.words.forEach { word ->
                    rows.put(JSONObject().apply {
                        put("text", word.text)
                        put("startMs", word.startMs)
                        put("endMs", word.endMs)
                        word.confidence?.let {
                            put("confidence", (kotlin.math.round(it * 100f) / 100f).toDouble())
                        }
                    })
                }
                val root = JSONObject().apply {
                    put("version", VERSION)
                    put("mediaUri", checkpoint.mediaUri)
                    put("modelId", checkpoint.modelId)
                    put("languageTag", checkpoint.languageTag.orEmpty())
                    put("updatedAtMs", checkpoint.updatedAtMs)
                    put("words", rows)
                }
                val serialized = root.toString()
                if (serialized.toByteArray(Charsets.UTF_8).size > MAX_CHECKPOINT_BYTES) {
                    return@runCatching false
                }
                AtomicFileWriter.writeText(target, serialized)
                true
            }.getOrDefault(false)
        }

    @Synchronized
    fun delete(mediaUri: String, modelId: String): Boolean =
        synchronized(lockFor(mediaUri, modelId)) { fileFor(mediaUri, modelId).delete() }

    /**
     * Preserves malformed checkpoint bytes instead of silently overwriting them on the next
     * save. The original file is moved aside only after a unique quarantine name is chosen.
     */
    private fun quarantine(file: File) {
        if (!file.isFile) return
        var stamp = System.currentTimeMillis()
        var target = File(file.parentFile, "${file.name}.corrupt-$stamp")
        while (target.exists()) {
            stamp += 1
            target = File(file.parentFile, "${file.name}.corrupt-$stamp")
        }
        file.renameTo(target)
    }

    fun fileFor(mediaUri: String, modelId: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$mediaUri\u0000$modelId".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(directory, "checkpoint-$digest.json")
    }

    private fun lockFor(mediaUri: String, modelId: String): Any =
        LOCKS.computeIfAbsent(fileFor(mediaUri, modelId).absolutePath) { Any() }

    private companion object {
        val LOCKS = java.util.concurrent.ConcurrentHashMap<String, Any>()
        const val VERSION = 1
        const val MAX_WORDS = 200_000
        const val MAX_CHECKPOINT_BYTES = 32L * 1024L * 1024L
    }
}
