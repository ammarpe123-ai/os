package com.path.player.studio.asr

import android.content.Context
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

    @Synchronized
    fun load(mediaUri: String, modelId: String): TranscriptionCheckpoint? {
        val file = fileFor(mediaUri, modelId)
        if (!file.isFile) return null
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            if (root.optInt("version", 0) != VERSION) return@runCatching null
            if (root.optString("mediaUri") != mediaUri || root.optString("modelId") != modelId) {
                return@runCatching null
            }
            val rows = root.optJSONArray("words") ?: JSONArray()
            if (rows.length() > MAX_WORDS) return@runCatching null
            val words = ArrayList<AsrWord>(rows.length())
            for (index in 0 until rows.length()) {
                val row = rows.optJSONObject(index) ?: continue
                val text = row.optString("text").trim()
                val start = row.optLong("startMs", -1L)
                val end = row.optLong("endMs", -1L)
                if (text.isEmpty() || start < 0L || end <= start) continue
                val confidence = if (row.has("confidence")) {
                    row.optDouble("confidence").toFloat().coerceIn(0f, 1f)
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
                updatedAtMs = root.optLong("updatedAtMs", 0L)
            )
        }.getOrNull()
    }

    @Synchronized
    fun save(checkpoint: TranscriptionCheckpoint): Boolean {
        if (checkpoint.words.size > MAX_WORDS) return false
        return runCatching {
            directory.mkdirs()
            val target = fileFor(checkpoint.mediaUri, checkpoint.modelId)
            val temporary = File(directory, "${target.name}.tmp")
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
            temporary.writeText(root.toString(), Charsets.UTF_8)
            if (!temporary.renameTo(target)) {
                temporary.delete()
                return@runCatching false
            }
            true
        }.getOrDefault(false)
    }

    @Synchronized
    fun delete(mediaUri: String, modelId: String): Boolean = fileFor(mediaUri, modelId).delete()

    fun fileFor(mediaUri: String, modelId: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$mediaUri\u0000$modelId".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(directory, "checkpoint-$digest.json")
    }

    private companion object {
        const val VERSION = 1
        const val MAX_WORDS = 200_000
    }
}
