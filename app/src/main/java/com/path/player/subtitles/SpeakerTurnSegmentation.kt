package com.path.player.subtitles

/**
 * A stretch of cues attributed to one turn label. The label is a positional turn marker, not a
 * person identity: no voiceprint model ships with the app.
 */
data class SpeakerTurn(
    val speakerIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val cueIndices: List<Int>
)

data class SpeakerTurnReport(
    val turns: List<SpeakerTurn>,
    val speakerCount: Int,
    val pauseThresholdMs: Long,
    /** True when [turns] was capped at [SpeakerTurnSegmentation.MAX_TURNS]. */
    val truncated: Boolean = false
) {
    val isEmpty: Boolean get() = turns.isEmpty()
}

/**
 * Pause-based speaker turn segmentation. A silence longer than [pauseThresholdMs] starts the
 * next turn. This is a real timeline segmentation, but it is **not** diarization: it cannot
 * identify who spoke, only where a speaker change is plausible. The UI must say so.
 */
object SpeakerTurnSegmentation {
    const val DEFAULT_PAUSE_MS = 1_200L
    const val DEFAULT_MAX_SPEAKERS = 2
    const val MAX_TURNS = 5_000

    fun segment(
        cues: List<SubtitleCue>,
        pauseThresholdMs: Long = DEFAULT_PAUSE_MS,
        maxSpeakers: Int = DEFAULT_MAX_SPEAKERS
    ): SpeakerTurnReport {
        require(pauseThresholdMs in 100L..60_000L) { "Pause threshold is outside the supported range." }
        require(maxSpeakers in 1..8) { "Speaker label count is outside the supported range." }
        if (cues.isEmpty()) return SpeakerTurnReport(emptyList(), 0, pauseThresholdMs)

        val ordered = cues.sortedBy { it.startMs }
        val turns = ArrayList<SpeakerTurn>()
        var speaker = 0
        var turnStart = ordered.first().startMs
        var turnEnd = ordered.first().endMs
        var indices = mutableListOf(0)
        var truncated = false

        for (index in 1 until ordered.size) {
            val previous = ordered[index - 1]
            val cue = ordered[index]
            val gap = cue.startMs - previous.endMs
            if (gap >= pauseThresholdMs && maxSpeakers > 1) {
                turns += SpeakerTurn(speaker, turnStart, turnEnd, indices.toList())
                if (turns.size >= MAX_TURNS) {
                    truncated = true
                    break
                }
                speaker = (speaker + 1) % maxSpeakers
                turnStart = cue.startMs
                turnEnd = cue.endMs
                indices = mutableListOf(index)
            } else {
                turnEnd = maxOf(turnEnd, cue.endMs)
                indices += index
            }
        }
        if (turns.size < MAX_TURNS) {
            turns += SpeakerTurn(speaker, turnStart, turnEnd, indices.toList())
        } else {
            truncated = true
        }
        val distinct = turns.map { it.speakerIndex }.toSet().size
        return SpeakerTurnReport(turns, distinct, pauseThresholdMs, truncated)
    }
}
