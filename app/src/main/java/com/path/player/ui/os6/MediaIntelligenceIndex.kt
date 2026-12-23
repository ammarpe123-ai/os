package com.path.player.ui.os6

import com.path.player.core.model.MediaIdentity
import com.path.player.designsystem.OsBidiText
import com.path.player.feature.player.DialogueSearch
import com.path.player.library.LibraryVideo
import com.path.player.library.normalizeLibrarySearchText
import com.path.player.studio.VideoTranscript
import java.util.Locale

/**
 * Precomputed, immutable lexical index over library titles and stored transcript cues.
 *
 * The previous implementation re-ran the title normalizer and the Arabic/Persian folding on
 * every title and every cue for each keystroke. Building that work once per snapshot makes a
 * query a set of cheap `contains` checks and keeps typing responsive on large libraries.
 *
 * This is still deliberately lexical: it folds letters and digits and matches every query token
 * as a substring, exactly like [com.path.player.ui.os6.MediaIntelligenceSearch] did. It is not an
 * embedding model, an inverted postings list or a semantic index, and makes no such claim.
 *
 * Invalidation is explicit: an instance is a snapshot. Callers rebuild it when the library list or
 * the transcript map changes (the screen keys a `remember` on both), and [snapshotKey] exposes the
 * same idea as a comparable value for callers and tests. Watched state is passed per query so a
 * history change does not force a rebuild.
 */
class MediaIntelligenceIndex private constructor(
    private val titleEntries: List<TitleEntry>,
    private val cueEntries: List<CueEntry>,
    private val summaries: List<IntelligenceTranscriptSummary>,
    private val searchableTranscriptCount: Int
) {

    /** Number of transcripts that actually carry usable cues. */
    val transcriptCount: Int get() = searchableTranscriptCount

    /** Library videos considered by this snapshot (vault items are excluded at build time). */
    val titleCount: Int get() = titleEntries.size

    /** Cues considered by this snapshot, across all searchable transcripts. */
    val cueCount: Int get() = cueEntries.size

    /**
     * Answers one query from the precomputed data. [watchedUris] only affects the reported
     * `watched` flag on title hits and is normalized once per call, never per item.
     */
    fun query(
        query: String,
        watchedUris: Set<String> = emptySet(),
        titleLimit: Int = MediaIntelligenceSearch.MAX_TITLE_HITS,
        dialogueLimit: Int = MediaIntelligenceSearch.MAX_DIALOGUE_HITS
    ): MediaIntelligenceResult {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return MediaIntelligenceResult(
                query = trimmed,
                titleHits = emptyList(),
                dialogueHits = emptyList(),
                transcriptSummaries = summaries,
                searchableTranscriptCount = searchableTranscriptCount
            )
        }

        val normalizedWatched =
            if (watchedUris.isEmpty()) emptySet()
            else watchedUris.mapTo(HashSet()) { MediaIdentity.normalize(it) }

        val titles = titleHits(trimmed, normalizedWatched, titleLimit)
        val dialogue = dialogueHits(trimmed, dialogueLimit)
        return MediaIntelligenceResult(
            query = trimmed,
            titleHits = titles,
            dialogueHits = dialogue,
            // Keep the browse list only when there is nothing to show; a result list should not
            // be padded with unrelated transcripts.
            transcriptSummaries = if (titles.isEmpty() && dialogue.isEmpty()) summaries else emptyList(),
            searchableTranscriptCount = searchableTranscriptCount
        )
    }

    private fun titleHits(
        query: String,
        watchedUris: Set<String>,
        limit: Int
    ): List<IntelligenceTitleHit> {
        if (limit <= 0) return emptyList()
        val normalizedQuery = normalizeLibrarySearchText(query)
        val queryTokens = tokens(normalizedQuery)
        if (queryTokens.isEmpty()) return emptyList()
        val ranked = ArrayList<RankedTitle>()
        titleEntries.forEach { entry ->
            val title = entry.normalizedTitle
            if (!matchesAll(queryTokens, title) && !matchesAll(queryTokens, entry.normalizedPath)) {
                return@forEach
            }
            val score = when {
                title == normalizedQuery -> 100
                title.startsWith(normalizedQuery) -> 60
                queryTokens.all { title.contains(it) } -> 40
                else -> 20
            }
            ranked.add(RankedTitle(entry, score))
        }
        return ranked.asSequence()
            .sortedWith(
                compareByDescending<RankedTitle> { it.score }
                    .thenByDescending { it.entry.video.lastModified }
            )
            .take(limit)
            .map { it.entry }
            .map { entry ->
                IntelligenceTitleHit(
                    uri = entry.video.uri,
                    title = entry.video.displayName,
                    subtitle = entry.contextLine,
                    watched = entry.normalizedUri in watchedUris
                )
            }
            .toList()
    }

    private fun dialogueHits(query: String, limit: Int): List<IntelligenceDialogueHit> {
        if (limit <= 0) return emptyList()
        val foldedQuery = DialogueSearch.fold(query)
        val queryTokens = tokens(foldedQuery)
        if (queryTokens.isEmpty()) return emptyList()
        val ranked = ArrayList<RankedCue>()
        cueEntries.forEach { entry ->
            val folded = entry.foldedText
            if (!matchesAll(queryTokens, folded)) return@forEach
            val matched = queryTokens.count { folded.contains(it) }
            val phraseBonus = if (folded.contains(foldedQuery)) 30 else 0
            val score = matched * 10 + phraseBonus + if (entry.hasVideo) 5 else 0
            ranked.add(RankedCue(entry, score))
        }
        return ranked.asSequence()
            .sortedWith(
                compareByDescending<RankedCue> { it.score }
                    .thenBy { it.entry.startMs }
                    .thenBy { it.entry.mediaUri }
            )
            .take(limit)
            .map { it.entry.toHit(it.score) }
            .toList()
    }

    private data class TitleEntry(
        val video: LibraryVideo,
        val normalizedTitle: String,
        val normalizedPath: String,
        val normalizedUri: String,
        val contextLine: String
    )

    private data class CueEntry(
        val mediaUri: String,
        val mediaTitle: String?,
        val startMs: Long,
        val endMs: Long,
        val text: String,
        val foldedText: String,
        val hasVideo: Boolean
    ) {
        fun toHit(score: Int): IntelligenceDialogueHit = IntelligenceDialogueHit(
            mediaUri = mediaUri,
            mediaTitle = mediaTitle,
            startMs = startMs,
            endMs = endMs,
            text = text,
            score = score,
            playable = hasVideo
        )
    }

    private data class RankedTitle(val entry: TitleEntry, val score: Int)
    private data class RankedCue(val entry: CueEntry, val score: Int)

    companion object {
        /**
         * Builds a snapshot from real library videos and stored transcripts. Vault items are
         * excluded from both sides so private media can never surface here, even if a malformed
         * key slipped past the storage boundary.
         */
        fun build(
            videos: List<LibraryVideo>,
            transcripts: Map<String, VideoTranscript>
        ): MediaIntelligenceIndex {
            val safeVideos = videos.filterNot { MediaIdentity.isVault(it.uri) }
            val titleEntries = safeVideos.map { video ->
                TitleEntry(
                    video = video,
                    normalizedTitle = normalizeLibrarySearchText(video.displayName),
                    normalizedPath = video.relativePath?.let(::normalizeLibrarySearchText).orEmpty(),
                    normalizedUri = MediaIdentity.normalize(video.uri),
                    contextLine = contextLine(video)
                )
            }
            val byUri = safeVideos.associateBy { MediaIdentity.normalize(it.uri) }

            // Mirror the previous searchable-set construction: drop vault keys, keep usable
            // transcripts, key by normalized media URI (a later duplicate wins).
            val searchable = LinkedHashMap<String, VideoTranscript>()
            transcripts.forEach { (key, transcript) ->
                if (MediaIdentity.isVault(key)) return@forEach
                if (!transcript.isUsable) return@forEach
                searchable[MediaIdentity.normalize(transcript.mediaUri)] = transcript
            }

            val cueEntries = ArrayList<CueEntry>()
            searchable.values.forEach { transcript ->
                val video = byUri[MediaIdentity.normalize(transcript.mediaUri)]
                transcript.cues.forEach { cue ->
                    cueEntries.add(
                        CueEntry(
                            mediaUri = transcript.mediaUri,
                            mediaTitle = video?.displayName,
                            startMs = cue.startMs,
                            endMs = cue.endMs,
                            text = cue.text,
                            foldedText = DialogueSearch.fold(cue.text),
                            hasVideo = video != null
                        )
                    )
                }
            }

            return MediaIntelligenceIndex(
                titleEntries = titleEntries,
                cueEntries = cueEntries,
                summaries = summarize(searchable.values, byUri),
                searchableTranscriptCount = searchable.size
            )
        }

        /**
         * Stable snapshot identity for the inputs the index depends on. Two snapshots with the
         * same key produce the same index; a changed library item, transcript revision or cue
         * count changes the key. It is a rebuild trigger, not a cryptographic hash.
         */
        fun snapshotKey(videos: List<LibraryVideo>, transcripts: Map<String, VideoTranscript>): Long {
            var hash = 1_125_899_906_842_597L
            videos.forEach { video ->
                val uri = MediaIdentity.normalize(video.uri)
                hash = hash * 31 + uri.hashCode()
                hash = hash * 31 + video.lastModified
                hash = hash * 31 + video.sizeBytes
            }
            transcripts.entries
                .sortedBy { it.key }
                .forEach { (key, transcript) ->
                    hash = hash * 31 + MediaIdentity.normalize(key).hashCode()
                    hash = hash * 31 + transcript.updatedAtMs
                    hash = hash * 31 + transcript.cues.size
                    transcript.cues.forEach { cue ->
                        hash = hash * 31 + cue.startMs
                        hash = hash * 31 + cue.endMs
                        hash = hash * 31 + cue.text.hashCode()
                    }
                }
            return hash
        }

        private fun summarize(
            transcripts: Collection<VideoTranscript>,
            byUri: Map<String, LibraryVideo>
        ): List<IntelligenceTranscriptSummary> =
            transcripts
                .map { transcript ->
                    val video = byUri[MediaIdentity.normalize(transcript.mediaUri)]
                    IntelligenceTranscriptSummary(
                        mediaUri = transcript.mediaUri,
                        mediaTitle = video?.displayName,
                        cueCount = transcript.cues.size,
                        languageTag = transcript.languageTag,
                        playable = video != null
                    )
                }
                .sortedWith(
                    compareByDescending<IntelligenceTranscriptSummary> { it.cueCount }
                        .thenBy { it.mediaTitle.orEmpty().lowercase(Locale.ROOT) }
                )

        private fun contextLine(video: LibraryVideo): String {
            val size = video.sizeBytes
            val label = when {
                size >= GB -> String.format(Locale.ROOT, "%.1f GB", size / GB.toDouble())
                size >= MB -> String.format(Locale.ROOT, "%.0f MB", size / MB.toDouble())
                size >= KB -> String.format(Locale.ROOT, "%.0f KB", size / KB.toDouble())
                else -> "$size B"
            }
            val safeLabel = OsBidiText.isolateTechnical(label)
            return video.relativePath?.takeIf { it.isNotBlank() }?.let { "$it · $safeLabel" } ?: safeLabel
        }

        private fun tokens(value: String): List<String> =
            value.split(' ', '\t', '\n', '\u200c').filter { it.isNotBlank() }.distinct()

        private fun matchesAll(tokens: List<String>, haystack: String): Boolean =
            tokens.isNotEmpty() && tokens.all { haystack.contains(it) }

        private const val KB = 1024L
        private const val MB = KB * 1024L
        private const val GB = MB * 1024L
    }
}
