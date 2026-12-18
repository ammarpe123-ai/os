package com.path.player.studio.embedding

import kotlin.math.sqrt

/** Small, dependency-free vector operations used by the embedding index. Pure and unit tested. */
object VectorMath {

    /** Mean-pools token vectors, ignoring padding positions (mask value 0). */
    fun meanPool(tokenVectors: Array<FloatArray>, attentionMask: LongArray): FloatArray {
        require(tokenVectors.isNotEmpty()) { "No token vectors to pool." }
        val dimensions = tokenVectors[0].size
        require(tokenVectors.all { it.size == dimensions }) { "Token vectors must share a dimension." }
        val sum = FloatArray(dimensions)
        var count = 0
        for (index in tokenVectors.indices) {
            if (index < attentionMask.size && attentionMask[index] == 0L) continue
            val vector = tokenVectors[index]
            for (dimension in 0 until dimensions) sum[dimension] += vector[dimension]
            count++
        }
        if (count == 0) return sum
        for (dimension in 0 until dimensions) sum[dimension] /= count.toFloat()
        return sum
    }

    fun l2Normalize(vector: FloatArray): FloatArray {
        var sumSquares = 0.0
        vector.forEach { sumSquares += it.toDouble() * it }
        val norm = sqrt(sumSquares)
        if (norm <= 1e-12) return FloatArray(vector.size)
        return FloatArray(vector.size) { (vector[it] / norm).toFloat() }
    }

    /** Rejects the three values that make cosine ranking meaningless: NaN, infinity and zero norm. */
    fun requireUsable(vector: FloatArray, label: String = "Vector") {
        require(vector.isNotEmpty()) { "$label must not be empty." }
        require(vector.all { it.isFinite() }) { "$label contains NaN or infinite values." }
        var sumSquares = 0.0
        vector.forEach { sumSquares += it.toDouble() * it }
        require(sumSquares > 1e-24) { "$label has zero norm." }
    }

    fun dot(a: FloatArray, b: FloatArray): Double {
        require(a.size == b.size) { "Vectors must share a dimension." }
        var total = 0.0
        for (index in a.indices) total += a[index].toDouble() * b[index]
        return total
    }

    /** Cosine similarity in [-1, 1]; returns 0 for a zero vector instead of dividing by zero. */
    fun cosine(a: FloatArray, b: FloatArray): Double {
        require(a.size == b.size) { "Vectors must share a dimension." }
        require(a.all { it.isFinite() } && b.all { it.isFinite() }) {
            "Cosine vectors must not contain NaN or infinite values."
        }
        var dotProduct = 0.0
        var normA = 0.0
        var normB = 0.0
        for (index in a.indices) {
            dotProduct += a[index].toDouble() * b[index]
            normA += a[index].toDouble() * a[index]
            normB += b[index].toDouble() * b[index]
        }
        val denominator = sqrt(normA) * sqrt(normB)
        return if (denominator <= 1e-12) 0.0 else dotProduct / denominator
    }
}
