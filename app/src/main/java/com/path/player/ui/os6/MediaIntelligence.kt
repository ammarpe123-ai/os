package com.path.player.ui.os6

import com.path.player.library.LibraryVideo
import com.path.player.studio.VideoTranscript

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
    val playable: Boolean,
    /** Position of this cue in the stored transcript; -1 when the caller did not supply one. */
    val cueIndex: Int = -1
) {
    /** Stable reference to the source cue, or null when no cue position is known. */
    val cueId: String?
        get() = if (cueIndex >= 0) CueDocument.cueIdOf(mediaUri, cueIndex) else null
}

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
 *
 * The work is delegated to [MediaIntelligenceIndex]; this object is the one-shot entry point used
 * by tests and any caller that does not hold a snapshot. Interactive callers build the index once
 * and reuse it across keystrokes.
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
    ): MediaIntelligenceResult = MediaIntelligenceIndex.build(videos, transcripts)
        .query(query, watchedUris, titleLimit, dialogueLimit)
}

