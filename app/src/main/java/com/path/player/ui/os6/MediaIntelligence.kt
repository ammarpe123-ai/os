package com.path.player.ui.os6

import com.path.player.core.model.MediaIdentity
import com.path.player.designsystem.OsBidiText
import com.path.player.feature.player.DialogueSearch
import com.path.player.library.LibraryVideo
import com.path.player.library.normalizeLibrarySearchText
import com.path.player.studio.VideoTranscript
import java.util.Locale

/** One video whose title matches the query. [subtitle] is real file context, never invented. */
data class IntelligenceTitleHit(
    val uri: String,
    val title: String,
    val subtitle: String,
    val watched: Boolean
)

/** One dialogue line that matches the query, with its real transcript timing. */
data class IntelligenceDialogueHit(
    val mediaUri: String,
    val mediaTitle: String?,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val score: Int,
    val playable: Boolean
)

/** A transcript that already exists for a library item, used to browse dialogue. */
data class IntelligenceTranscriptSummary(
    val mediaUri: String,
    val mediaTitle: String?,
    val cueCount: Int,
    val languageTag: String,
    val playable: Boolean
)

/**
 * A complete, explainable answer to one query. Everything is derived from real library videos
 * and stored transcripts; [searchableTranscriptCount] lets the UI state how much of the library
 * actually has dialogue to search.
 */
data class MediaIntelligenceResult(
    val query: String,
    val titleHits: List<IntelligenceTitleHit>,
    val dialogueHits: List<IntelligenceDialogueHit>,
    val transcriptSummaries: List<IntelligenceTranscriptSummary>,
    val searchableTranscriptCount: Int
) {
    val hasQuery: Boolean get() = query.isNotBlank()
    val isEmpty: Boolean get() = titleHits.isEmpty() && dialogueHits.isEmpty()
    val canSearchDialogue: Boolean get() = searchableTranscriptCount > 0
}

/**
 * Local, offline media intelligence over what the app already owns.
 *
 * This is deliberately lexical: titles use the same normalizer as library search, and dialogue
 * uses the Arabic/Persian folding of [DialogueSearch]. It is not an embedding model and makes no
 * semantic or generative claim. Every hit points at a real library item and a real cue time.
 */
object MediaIntelligenceSearch {
    const val MAX_TITLE_HITS = 24
    const val MAX_DIALOGUE_HITS = 40

    fun search(
        query: String,
        videos: List<LibraryVideo>,
        transcripts: Map<String, VideoTranscript>,
        watchedUris: Set<String> = emptySet(),
        titleLimit: Int = MAX_TITLE_HITS,
        dialogueLimit: Int = MAX_DIALOGUE_HITS
    ): MediaIntelligenceResult {
        val safeVideos = videos.filterNot { MediaIdentity.isVault(it.uri) }
        // Vault transcripts are already rejected at the storage boundary; skip defensively so a
        // malformed vault key can never surface private dialogue in this screen.
        val searchable = transcripts
            .filterKeys { !MediaIdentity.isVault(it) }
            .values
            .filter { it.isUsable }
            .associateBy { MediaIdentity.normalize(it.mediaUri) }
        val byUri = safeVideos.associateBy { MediaIdentity.normalize(it.uri) }
        val trimmed = query.trim()
        val summaries = summarize(searchable.values, byUri)

        if (trimmed.isEmpty()) {
            return MediaIntelligenceResult(
                query = trimmed,
                titleHits = emptyList(),
                dialogueHits = emptyList(),
                transcriptSummaries = summaries,
                searchableTranscriptCount = searchable.size
            )
        }

        val normalizedWatched = watchedUris.mapTo(HashSet()) { MediaIdentity.normalize(it) }
        val titles = titleHits(trimmed, safeVideos, normalizedWatched, titleLimit)
        val dialogue = dialogueHits(trimmed, searchable.values, byUri, dialogueLimit)
        return MediaIntelligenceResult(
            query = trimmed,
            titleHits = titles,
            dialogueHits = dialogue,
            // Keep the browse list only when there is nothing to show; a result list should not
            // be padded with unrelated transcripts.
            transcriptSummaries = if (titles.isEmpty() && dialogue.isEmpty()) summaries else emptyList(),
            searchableTranscriptCount = searchable.size
        )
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

    private fun titleHits(
        query: String,
        videos: List<LibraryVideo>,
        watchedUris: Set<String>,
        limit: Int
    ): List<IntelligenceTitleHit> {
        if (limit <= 0) return emptyList()
        val normalizedQuery = normalizeLibrarySearchText(query)
        val queryTokens = tokens(normalizedQuery)
        if (queryTokens.isEmpty()) return emptyList()
        return videos.asSequence()
            .mapNotNull { video ->
                val title = normalizeLibrarySearchText(video.displayName)
                val path = video.relativePath?.let(::normalizeLibrarySearchText).orEmpty()
                if (!matchesAll(queryTokens, title) && !matchesAll(queryTokens, path)) {
                    return@mapNotNull null
                }
                val score = when {
                    title == normalizedQuery -> 100
                    title.startsWith(normalizedQuery) -> 60
                    queryTokens.all { title.contains(it) } -> 40
                    else -> 20
                }
                video to score
            }
            .sortedWith(
                compareByDescending<Pair<LibraryVideo, Int>> { it.second }
                    .thenByDescending { it.first.lastModified }
            )
            .take(limit)
            .map { (video, _) ->
                IntelligenceTitleHit(
                    uri = video.uri,
                    title = video.displayName,
                    subtitle = contextLine(video),
                    watched = MediaIdentity.normalize(video.uri) in watchedUris
                )
            }
            .toList()
    }

    private fun dialogueHits(
        query: String,
        transcripts: Collection<VideoTranscript>,
        byUri: Map<String, LibraryVideo>,
        limit: Int
    ): List<IntelligenceDialogueHit> {
        if (limit <= 0) return emptyList()
        val foldedQuery = DialogueSearch.fold(query)
        val queryTokens = tokens(foldedQuery)
        if (queryTokens.isEmpty()) return emptyList()
        val ranked = ArrayList<RankedHit>()
        transcripts.forEach { transcript ->
            val video = byUri[MediaIdentity.normalize(transcript.mediaUri)]
            transcript.cues.forEach { cue ->
                val folded = DialogueSearch.fold(cue.text)
                if (!matchesAll(queryTokens, folded)) return@forEach
                val matched = queryTokens.count { folded.contains(it) }
                val phraseBonus = if (folded.contains(foldedQuery)) 30 else 0
                val score = matched * 10 + phraseBonus + if (video != null) 5 else 0
                ranked.add(
                    RankedHit(
                        IntelligenceDialogueHit(
                            mediaUri = transcript.mediaUri,
                            mediaTitle = video?.displayName,
                            startMs = cue.startMs,
                            endMs = cue.endMs,
                            text = cue.text,
                            score = score,
                            playable = video != null
                        ),
                        score
                    )
                )
            }
        }
        return ranked.asSequence()
            .sortedWith(
                compareByDescending<RankedHit> { it.score }
                    .thenBy { it.hit.startMs }
                    .thenBy { it.hit.mediaUri }
            )
            .take(limit)
            .map { it.hit }
            .toList()
    }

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

    private data class RankedHit(val hit: IntelligenceDialogueHit, val score: Int)

    private const val KB = 1024L
    private const val MB = KB * 1024L
    private const val GB = MB * 1024L
}
