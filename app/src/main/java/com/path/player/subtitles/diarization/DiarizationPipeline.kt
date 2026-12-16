package com.path.player.subtitles.diarization

import com.path.player.subtitles.SubtitleCue

/** A stretch of mono PCM audio to embed and cluster. */
data class AudioSegment(
    val startMs: Long,
    val endMs: Long,
    val samples: FloatArray
) {
    init {
        require(startMs >= 0L && endMs > startMs) { "Audio segment timing is invalid." }
    }
}

data class DiarizedSegment(
    val startMs: Long,
    val endMs: Long,
    val speakerId: Int,
    val confidence: Double,
    val isUnknown: Boolean
)

data class DiarizationReport(
    val segments: List<DiarizedSegment>,
    val speakerCount: Int,
    val unknownSegments: Int,
    val truncated: Boolean = false
) {
    val isEmpty: Boolean get() = segments.isEmpty()
}

/**
 * Real speaker-identity diarization over decoded audio segments: MFCC features → acoustic
 * embeddings → agglomerative clustering. Segments that are too short or weakly matched become
 * "unknown" instead of a fabricated identity. The PCM decoding lives in the Android layer; this
 * pipeline is pure and unit tested with synthetic audio.
 */
object DiarizationPipeline {

    fun diarize(
        segments: List<AudioSegment>,
        sampleRateHz: Int,
        options: DiarizationOptions = DiarizationOptions()
    ): DiarizationReport {
        if (segments.isEmpty()) return DiarizationReport(emptyList(), 0, 0)
        val analyzed = if (segments.size > options.maxAnalysisSegments) {
            segments.take(options.maxAnalysisSegments)
        } else {
            segments
        }
        val truncated = analyzed.size < segments.size
        val extractor = MfccExtractor(sampleRateHz = sampleRateHz)
        val embeddings = ArrayList<FloatArray>()
        val durations = ArrayList<Long>()
        val sourceIndices = ArrayList<Int>()
        analyzed.forEachIndexed { index, segment ->
            val frames = extractor.compute(segment.samples)
            val embedding = SpeakerEmbedding.fromMfcc(frames)
            if (embedding != null) {
                embeddings += embedding
                durations += segment.endMs - segment.startMs
                sourceIndices += index
            }
        }

        if (embeddings.isEmpty()) {
            val unknown = analyzed.map {
                DiarizedSegment(it.startMs, it.endMs, SpeakerClusterer.UNKNOWN_SPEAKER, 0.0, true)
            }
            return DiarizationReport(unknown, 0, unknown.size, truncated)
        }

        val clustering = SpeakerClusterer.cluster(embeddings, durations, options)
        val bySource = clustering.segments.associateBy { sourceIndices[it.index] }
        val output = analyzed.mapIndexed { index, segment ->
            val clustered = bySource[index]
            if (clustered == null) {
                DiarizedSegment(segment.startMs, segment.endMs, SpeakerClusterer.UNKNOWN_SPEAKER, 0.0, true)
            } else {
                DiarizedSegment(segment.startMs, segment.endMs, clustered.speakerId, clustered.confidence, clustered.isUnknown)
            }
        }
        return DiarizationReport(
            segments = output,
            speakerCount = clustering.speakerCount,
            unknownSegments = output.count { it.isUnknown },
            truncated = truncated
        )
    }

    /**
     * Assigns each subtitle cue the speaker whose known segment overlaps it most. A cue with no
     * confident overlap gets -1 (unknown) — never a guess.
     */
    fun assignToCues(cues: List<SubtitleCue>, report: DiarizationReport): List<Int> =
        cues.map { cue ->
            val overlaps = report.segments.filter { segment ->
                !segment.isUnknown && segment.startMs < cue.endMs && segment.endMs > cue.startMs
            }
            val best = overlaps
                .groupBy { it.speakerId }
                .maxByOrNull { (_, group) ->
                    group.sumOf { overlapMs(it, cue) }
                }
            best?.key ?: SpeakerClusterer.UNKNOWN_SPEAKER
        }

    private fun overlapMs(segment: DiarizedSegment, cue: SubtitleCue): Long {
        val start = maxOf(segment.startMs, cue.startMs)
        val end = minOf(segment.endMs, cue.endMs)
        return (end - start).coerceAtLeast(0L)
    }
}
