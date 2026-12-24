package com.path.player.studio

/** Why a candidate summary line was dropped instead of being shown. */
enum class SummaryGroundingIssue(val message: String) {
    EMPTY_TEXT("خط خالی بود"),
    TIMING_MISMATCH("زمان خط با هیچ cueای در همین رونویسی نمی‌خواند"),
    TEXT_MISMATCH("متن خط با متن cue منبع یکسان نیست")
}

/**
 * One summary sentence that is literally a transcript cue. [cueIds] are positions in the exact
 * [VideoTranscript.cues] list the summary was built from; the text and timing are copied from that
 * cue, never rewritten.
 */
data class GroundedSummarySentence(
    val cueIds: List<Int>,
    val startMs: Long,
    val endMs: Long,
    val text: String
) {
    init {
        require(cueIds.isNotEmpty()) { "A grounded sentence needs at least one source cue." }
        require(cueIds.all { it >= 0 }) { "Cue ids must not be negative." }
        require(startMs >= 0L && endMs > startMs) { "Grounded sentence timing is invalid." }
        require(text.isNotBlank()) { "A grounded sentence cannot be blank." }
    }
}

/** A summary candidate that failed grounding, kept so the UI can report it honestly. */
data class DroppedSummaryLine(
    val text: String,
    val startMs: Long,
    val issue: SummaryGroundingIssue
)

/**
 * Result of grounding a summary against one transcript. [isAvailable] is false when no candidate
 * survived: the UI must then say the analysis is unavailable instead of showing a summary.
 */
data class GroundedSummary(
    val mediaUri: String,
    val sentences: List<GroundedSummarySentence>,
    val dropped: List<DroppedSummaryLine>
) {
    val isAvailable: Boolean get() = sentences.isNotEmpty()

    /** Every cue position the emitted sentences cite, for traceability checks and UI counts. */
    val citedCueIds: List<Int> get() = sentences.flatMap { it.cueIds }.distinct()
}

/**
 * Grounds an extractive summary in the transcript it came from.
 *
 * [TranscriptInsights.summarizeTranscript] already copies cue text, but nothing forced the copy to
 * stay tied to a cue. This check re-resolves every candidate against the exact transcript: the
 * timing must match a cue, the whitespace-collapsed text must equal that cue's text, and the line is
 * emitted only with the cue positions that matched. Unsupported lines are dropped and counted; if
 * nothing survives, the result is unavailable rather than an invented summary.
 */
object SummaryGrounding {
    const val MAX_SENTENCES = 6

    fun ground(
        transcript: VideoTranscript,
        lines: List<TranscriptSummaryLine>,
        maxSentences: Int = MAX_SENTENCES
    ): GroundedSummary {
        require(maxSentences in 1..30) { "Summary sentence limit is outside the supported range." }
        if (transcript.cues.isEmpty() || lines.isEmpty()) {
            return GroundedSummary(transcript.mediaUri, emptyList(), emptyList())
        }

        val cuesByTiming = HashMap<Long, MutableList<Int>>()
        transcript.cues.forEachIndexed { index, cue ->
            cuesByTiming.getOrPut(timingKey(cue.startMs, cue.endMs)) { ArrayList() }.add(index)
        }

        val sentences = ArrayList<GroundedSummarySentence>()
        val dropped = ArrayList<DroppedSummaryLine>()
        val emittedCueIds = HashSet<Int>()

        for (line in lines) {
            if (sentences.size >= maxSentences) break
            if (line.text.isBlank()) {
                dropped.add(DroppedSummaryLine(line.text, line.startMs, SummaryGroundingIssue.EMPTY_TEXT))
                continue
            }
            val sameSlot = cuesByTiming[timingKey(line.startMs, line.endMs)]
            if (sameSlot.isNullOrEmpty()) {
                dropped.add(DroppedSummaryLine(line.text, line.startMs, SummaryGroundingIssue.TIMING_MISMATCH))
                continue
            }
            val wanted = collapse(line.text)
            val cueIds = sameSlot.filter { index ->
                val cue = transcript.cues[index]
                cue.startMs == line.startMs && cue.endMs == line.endMs && collapse(cue.text) == wanted
            }
            if (cueIds.isEmpty()) {
                dropped.add(DroppedSummaryLine(line.text, line.startMs, SummaryGroundingIssue.TEXT_MISMATCH))
                continue
            }
            if (cueIds.all { it in emittedCueIds }) continue
            emittedCueIds.addAll(cueIds)
            val source = transcript.cues[cueIds.first()]
            sentences.add(
                GroundedSummarySentence(
                    cueIds = cueIds.toList(),
                    startMs = source.startMs,
                    endMs = source.endMs,
                    text = source.text.trim()
                )
            )
        }
        return GroundedSummary(transcript.mediaUri, sentences, dropped)
    }

    /** Extractive summary plus grounding in one call; no text is generated. */
    fun summarizeAndGround(
        transcript: VideoTranscript,
        maxLines: Int = 5,
        maxSentences: Int = MAX_SENTENCES
    ): GroundedSummary = ground(
        transcript = transcript,
        lines = TranscriptInsights.summarizeTranscript(transcript.cues, maxLines),
        maxSentences = maxSentences
    )

    private fun timingKey(startMs: Long, endMs: Long): Long = (startMs shl 32) xor (endMs and 0xFFFF_FFFFL)

    private fun collapse(text: String): String = text.trim().replace(Regex("\\s+"), " ")
}
