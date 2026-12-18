package com.path.player.subtitles.diarization

import kotlin.math.sqrt

/**
 * A compact speaker embedding derived from the statistics of a segment's MFCC frames.
 *
 * This is a real acoustic embedding (mean and standard deviation of every cepstral coefficient
 * except c0, which mostly tracks loudness) — not a pause label. It is intentionally lightweight so
 * it fits low-RAM phones; a trained x-vector would be more accurate, which is why the feature is
 * labelled PARTIAL rather than a full DNN diarizer.
 */
object SpeakerEmbedding {

    fun fromMfcc(frames: Array<FloatArray>, dropC0: Boolean = true): FloatArray? {
        if (frames.isEmpty()) return null
        val coefficientCount = frames[0].size
        if (coefficientCount <= 0 || frames.any { it.size != coefficientCount }) return null
        val start = if (dropC0 && coefficientCount > 1) 1 else 0
        val used = coefficientCount - start
        if (used <= 0) return null
        val mean = DoubleArray(used)
        frames.forEach { frame ->
            for (index in start until coefficientCount) mean[index - start] += frame[index]
        }
        for (index in 0 until used) mean[index] /= frames.size
        val variance = DoubleArray(used)
        frames.forEach { frame ->
            for (index in start until coefficientCount) {
                val delta = frame[index] - mean[index - start]
                variance[index - start] += delta * delta
            }
        }
        for (index in 0 until used) variance[index] /= frames.size
        val embedding = FloatArray(used * 2)
        for (index in 0 until used) {
            embedding[index] = mean[index].toFloat()
            embedding[used + index] = sqrt(variance[index]).toFloat()
        }
        // A silent or non-finite frame set carries no speaker information. Returning null
        // lets the pipeline mark the segment unknown instead of clustering a zero vector.
        // A constant frame set (silence or a steady tone) has no temporal variation either.
        val variation = variance.sum()
        if (!variation.isFinite() || variation <= MIN_VARIATION) return null
        return l2Normalize(embedding).takeIf { isUsable(it) }
    }

    /** True when every component is finite and the vector has enough energy to compare. */
    fun isUsable(vector: FloatArray): Boolean {
        if (vector.isEmpty()) return false
        var sumSquares = 0.0
        for (value in vector) {
            if (!value.isFinite()) return false
            sumSquares += value.toDouble() * value
        }
        return sumSquares > MIN_ENERGY
    }

    fun l2Normalize(vector: FloatArray): FloatArray {
        var sumSquares = 0.0
        vector.forEach { sumSquares += it.toDouble() * it }
        val norm = sqrt(sumSquares)
        if (norm <= 1e-12) return FloatArray(vector.size)
        return FloatArray(vector.size) { (vector[it] / norm).toFloat() }
    }

    fun centroid(vectors: List<FloatArray>): FloatArray {
        require(vectors.isNotEmpty()) { "Cannot compute a centroid of no vectors." }
        val dimensions = vectors[0].size
        require(vectors.all { it.size == dimensions }) { "Embeddings must share a dimension." }
        val sum = DoubleArray(dimensions)
        vectors.forEach { vector -> for (index in 0 until dimensions) sum[index] += vector[index] }
        val mean = FloatArray(dimensions) { (sum[it] / vectors.size).toFloat() }
        return l2Normalize(mean)
    }

    /**
     * Cosine similarity, or [Double.NaN] when either vector is unusable.
     *
     * A zero or non-finite vector has no direction. Returning 0.0 for that case used to make a
     * self-comparison look like a neutral 0.5 confidence, so callers must treat NaN as "unknown".
     */
    fun cosine(a: FloatArray, b: FloatArray): Double {
        require(a.size == b.size) { "Embeddings must share a dimension." }
        if (!isUsable(a) || !isUsable(b)) return Double.NaN
        var dot = 0.0
        var na = 0.0
        var nb = 0.0
        for (index in a.indices) {
            dot += a[index].toDouble() * b[index]
            na += a[index].toDouble() * a[index]
            nb += b[index].toDouble() * b[index]
        }
        val denominator = sqrt(na) * sqrt(nb)
        return if (denominator <= MIN_ENERGY) Double.NaN else (dot / denominator).coerceIn(-1.0, 1.0)
    }

    private const val MIN_ENERGY = 1e-12
    private const val MIN_VARIATION = 1e-10
}
