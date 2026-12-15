package com.path.player.subtitles

/**
 * Combines two subtitle tracks, for example a Persian track and an English track. Overlapping
 * cues are preserved because two languages may legitimately share the same time range; only
 * byte-identical duplicates are removed.
 */
object SubtitleMerger {
    const val MAX_MERGED_CUES = 50_000

    fun merge(
        base: List<SubtitleCue>,
        addition: List<SubtitleCue>,
        additionOffsetMs: Long = 0L,
        removeIdenticalDuplicates: Boolean = true
    ): List<SubtitleCue> {
        require(additionOffsetMs in -86_400_000L..86_400_000L) {
            "Merge offset is outside the supported range."
        }
        val shifted = if (additionOffsetMs == 0L) addition else SubtitleTiming.applyOffset(addition, additionOffsetMs)
        val combined = (base + shifted)
            .filter { it.text.isNotBlank() && it.endMs > it.startMs && it.startMs >= 0L }
            .sortedWith(compareBy<SubtitleCue> { it.startMs }.thenBy { it.endMs })
        require(combined.size <= MAX_MERGED_CUES) { "The merged subtitle has too many cues." }
        if (!removeIdenticalDuplicates) return combined
        val seen = HashSet<Triple<Long, Long, String>>()
        return combined.filter { cue ->
            seen.add(Triple(cue.startMs, cue.endMs, cue.text.trim()))
        }
    }
}
