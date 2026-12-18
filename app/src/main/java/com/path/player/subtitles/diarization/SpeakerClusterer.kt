package com.path.player.subtitles.diarization

data class DiarizationOptions(
    val maxSpeakers: Int = 4,
    val mergeDistanceThreshold: Double = 0.35,
    val minConfidence: Double = 0.45,
    val minSegmentDurationMs: Long = 600L,
    /** Hard CPU/memory bound for agglomerative clustering; longer inputs are truncated. */
    val maxAnalysisSegments: Int = 256
) {
    init {
        require(maxSpeakers in 1..8) { "Speaker count is outside the supported range." }
        require(mergeDistanceThreshold in 0.0..1.5) { "Distance threshold is outside the supported range." }
        require(minConfidence in 0.0..1.0) { "Confidence threshold is outside the supported range." }
        require(minSegmentDurationMs in 0L..30_000L) { "Minimum segment duration is outside the supported range." }
        require(maxAnalysisSegments in 8..512) { "Analysis segment cap is outside the supported range." }
    }
}

data class ClusteredSegment(
    val index: Int,
    val speakerId: Int,
    val confidence: Double,
    val isUnknown: Boolean
)

data class ClusteringResult(
    val segments: List<ClusteredSegment>,
    val speakerCount: Int
)

/**
 * Agglomerative speaker clustering over acoustic embeddings.
 *
 * Clusters merge on centroid cosine distance until the closest pair exceeds the threshold, or until
 * the cluster count reaches [DiarizationOptions.maxSpeakers]. A segment is marked unknown when its
 * similarity to its own cluster centroid is low or when it is too short to embed reliably, so the
 * UI can say "نامشخص" instead of guessing. This is identity clustering, not pause segmentation.
 */
object SpeakerClusterer {

    fun cluster(
        embeddings: List<FloatArray>,
        durationsMs: List<Long>,
        options: DiarizationOptions = DiarizationOptions()
    ): ClusteringResult {
        require(embeddings.size == durationsMs.size) { "Embeddings and durations must align." }
        if (embeddings.isEmpty()) return ClusteringResult(emptyList(), 0)
        require(embeddings.size <= options.maxAnalysisSegments) {
            "Too many embeddings for bounded clustering; truncate before calling."
        }
        require(embeddings.all { it.isNotEmpty() }) { "Embeddings must not be empty." }
        val dimensions = embeddings[0].size
        require(embeddings.all { it.size == dimensions }) { "Embeddings must share a dimension." }

        val usable = BooleanArray(embeddings.size) { SpeakerEmbedding.isUsable(embeddings[it]) }
        val validIndices = embeddings.indices.filter { usable[it] }
        if (validIndices.isEmpty()) {
            return ClusteringResult(
                embeddings.indices.map { ClusteredSegment(it, UNKNOWN_SPEAKER, 0.0, true) },
                0
            )
        }

        val clusters = validIndices.map { mutableListOf(it) }.toMutableList()
        while (clusters.size > 1) {
            val centroids = clusters.map { SpeakerEmbedding.centroid(it.map { index -> embeddings[index] }) }
            var bestPair = -1 to -1
            var bestDistance = Double.MAX_VALUE
            for (first in clusters.indices) {
                for (second in first + 1 until clusters.size) {
                    val distance = 1.0 - SpeakerEmbedding.cosine(centroids[first], centroids[second])
                    if (distance.isFinite() && distance < bestDistance) {
                        bestDistance = distance
                        bestPair = first to second
                    }
                }
            }
            // No comparable pair means the remaining vectors cannot be merged safely.
            if (bestPair.first < 0) break
            val mustMergeForLimit = clusters.size > options.maxSpeakers
            if (bestDistance > options.mergeDistanceThreshold && !mustMergeForLimit) break
            val (first, second) = bestPair
            clusters[first].addAll(clusters[second])
            clusters.removeAt(second)
        }

        // Stable ids ordered by first appearance.
        val ordered = clusters.sortedBy { it.min() }
        val assignments = IntArray(embeddings.size) { -1 }
        ordered.forEachIndexed { speakerId, members ->
            members.forEach { assignments[it] = speakerId }
        }

        val segments = embeddings.indices.map { index ->
            if (!usable[index]) {
                return@map ClusteredSegment(index, UNKNOWN_SPEAKER, 0.0, true)
            }
            val speakerId = assignments[index]
            val members = ordered[speakerId]
            // Confidence is measured against a centroid that excludes the segment itself.
            // Including it would make a two-member cluster score near 1.0 by construction,
            // and a singleton would score exactly 1.0 with no independent evidence.
            val confidence = if (members.size <= 1) {
                0.0
            } else {
                val leaveOneOut = SpeakerEmbedding.centroid(
                    members.filter { it != index }.map { embeddings[it] }
                )
                val similarity = SpeakerEmbedding.cosine(embeddings[index], leaveOneOut)
                if (similarity.isFinite()) ((similarity + 1.0) / 2.0).coerceIn(0.0, 1.0) else 0.0
            }
            val tooShort = durationsMs[index] < options.minSegmentDurationMs
            val unknown = tooShort || confidence < options.minConfidence
            ClusteredSegment(index, if (unknown) UNKNOWN_SPEAKER else speakerId, confidence, unknown)
        }
        val speakerCount = segments.filterNot { it.isUnknown }.map { it.speakerId }.toSet().size
        return ClusteringResult(segments, speakerCount)
    }

    const val UNKNOWN_SPEAKER = -1
}
