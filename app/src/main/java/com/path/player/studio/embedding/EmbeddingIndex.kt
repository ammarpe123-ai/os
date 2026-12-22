package com.path.player.studio.embedding

import com.path.player.core.io.AtomicFileWriter
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException

data class EmbeddingEntry(
    val cueIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val vector: FloatArray
) {
    init {
        require(cueIndex >= 0) { "Cue index must not be negative." }
        require(startMs >= 0L && endMs >= startMs) { "Cue timing is invalid." }
        require(vector.isNotEmpty()) { "Embedding vector must not be empty." }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EmbeddingEntry) return false
        return cueIndex == other.cueIndex && startMs == other.startMs && endMs == other.endMs &&
            text == other.text && vector.contentEquals(other.vector)
    }

    override fun hashCode(): Int {
        var result = cueIndex
        result = 31 * result + startMs.hashCode()
        result = 31 * result + endMs.hashCode()
        result = 31 * result + text.hashCode()
        result = 31 * result + vector.contentHashCode()
        return result
    }
}

data class EmbeddingHit(
    val cueIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val score: Double
)

/**
 * Persistent, versioned vector index for transcript cues.
 *
 * Vectors are L2-normalized on write, so ranking is a cosine comparison. The on-disk format is a
 * small binary container with a magic marker, a schema version, the model id and the vector
 * dimension; a corrupt or mismatched file is rejected instead of being silently trusted. Pure I/O,
 * so round-trip and corruption handling are unit tested.
 */
class EmbeddingIndex(
    val modelId: String,
    val dimensions: Int,
    val entries: List<EmbeddingEntry>
) {
    init {
        require(modelId.isNotBlank()) { "Model id must not be blank." }
        require(dimensions > 0) { "Vector dimension must be positive." }
        require(dimensions <= MAX_DIMENSION) { "Vector dimension is outside the supported range." }
        require(entries.size <= MAX_ENTRIES) { "Vector index contains too many entries." }
        require(entries.size.toLong() * dimensions <= MAX_VECTOR_VALUES) {
            "Vector index is larger than the supported on-disk size."
        }
        require(entries.all { it.vector.size == dimensions }) {
            "Every entry must match the declared dimension."
        }
        entries.forEach { VectorMath.requireUsable(it.vector, "Embedding vector ${it.cueIndex}") }
        require(entries.all { it.text.length <= MAX_TEXT_CHARACTERS }) {
            "Vector index entry text is too long."
        }
    }

    fun search(query: FloatArray, limit: Int = 20): List<EmbeddingHit> {
        require(limit in 1..1_000) { "Search limit is outside the supported range." }
        require(query.size == dimensions) {
            "Query dimension ${query.size} does not match the index dimension $dimensions."
        }
        VectorMath.requireUsable(query, "Query vector")
        return entries
            .map { entry ->
                EmbeddingHit(entry.cueIndex, entry.startMs, entry.endMs, entry.text, VectorMath.cosine(query, entry.vector))
            }
            .filter { it.score > MIN_SCORE }
            .sortedWith(compareByDescending<EmbeddingHit> { it.score }.thenBy { it.startMs })
            .take(limit)
    }

    fun save(file: File) {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(VERSION)
            out.writeUTF(modelId)
            out.writeInt(dimensions)
            out.writeInt(entries.size)
            entries.forEach { entry ->
                out.writeInt(entry.cueIndex)
                out.writeLong(entry.startMs)
                out.writeLong(entry.endMs)
                out.writeUTF(entry.text)
                entry.vector.forEach { out.writeFloat(it) }
            }
        }
        AtomicFileWriter.write(file, buffer.toByteArray())
    }

    companion object {
        private const val MAGIC = 0x4F53454D // "OSEM"
        private const val VERSION = 1
        private const val MIN_SCORE = 0.0
        private const val MAX_ENTRIES = 200_000
        private const val MAX_TEXT_CHARACTERS = 8_192
        private const val MAX_DIMENSION = 4_096
        private const val MAX_VECTOR_VALUES = 20_000_000L

        fun load(file: File): EmbeddingIndex {
            if (!file.isFile) throw IOException("فایل شاخص برداری وجود ندارد.")
            DataInputStream(file.inputStream().buffered()).use { input ->
                val magic = input.readInt()
                if (magic != MAGIC) throw IOException("فایل شاخص برداری معتبر نیست.")
                val version = input.readInt()
                if (version != VERSION) throw IOException("نسخهٔ فایل شاخص برداری پشتیبانی نمی‌شود.")
                val modelId = input.readUTF()
                val dimensions = input.readInt()
                if (dimensions !in 1..MAX_DIMENSION) throw IOException("ابعاد شاخص برداری نامعتبر است.")
                val count = input.readInt()
                if (count < 0 || count > MAX_ENTRIES) throw IOException("تعداد ورودی‌های شاخص نامعتبر است.")
                if (count.toLong() * dimensions > MAX_VECTOR_VALUES) {
                    throw IOException("حجم شاخص برداری بیش از حد مجاز است.")
                }
                val entries = ArrayList<EmbeddingEntry>(count)
                try {
                    repeat(count) {
                        val cueIndex = input.readInt()
                        val startMs = input.readLong()
                        val endMs = input.readLong()
                        val text = input.readUTF()
                        if (text.length > MAX_TEXT_CHARACTERS) throw IOException("متن ورودی شاخص بیش از حد بلند است.")
                        val vector = FloatArray(dimensions) { input.readFloat() }
                        entries += EmbeddingEntry(cueIndex, startMs, endMs, text, vector)
                    }
                    return EmbeddingIndex(modelId, dimensions, entries)
                } catch (invalid: IllegalArgumentException) {
                    // A structurally readable header can still describe invalid entries (negative
                    // timing, zero vectors, oversized dimensions). Keep the load contract of a
                    // rejected corrupt file on IOException, not a raw argument error.
                    throw IOException("فایل شاخص برداری نامعتبر است.", invalid)
                }
            }
        }

        /** Builds an index by normalizing each raw vector before storage. */
        fun build(modelId: String, dimensions: Int, raw: List<EmbeddingEntry>): EmbeddingIndex =
            EmbeddingIndex(
                modelId = modelId,
                dimensions = dimensions,
                entries = raw.map { entry ->
                    val normalized = VectorMath.l2Normalize(entry.vector)
                    VectorMath.requireUsable(normalized, "Embedding vector ${entry.cueIndex}")
                    entry.copy(vector = normalized)
                }
            )
    }
}
