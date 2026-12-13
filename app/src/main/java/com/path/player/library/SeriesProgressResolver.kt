package com.path.player.library

data class NextEpisodeSuggestion(
    val seriesTitle: String,
    val watchedEpisode: ClassifiedLibraryVideo,
    val nextEpisode: ClassifiedLibraryVideo
)

object SeriesProgressResolver {
    /**
     * Suggests the next available episode after the most recently watched episode
     * for each series. It never assumes an episode is complete; it uses history
     * recency as the user's current point in that series.
     */
    fun suggestions(
        library: List<ClassifiedLibraryVideo>,
        history: List<MediaEntry>
    ): List<NextEpisodeSuggestion> {
        val historyByUri = history.associateBy { it.uri }
        val seriesEntries = library.filter {
            it.parsed.kind == MediaKind.SERIES_EPISODE &&
                it.parsed.season != null && it.parsed.episode != null
        }
        return seriesEntries
            .groupBy { it.parsed.title.trim().lowercase(java.util.Locale.ROOT) }
            .mapNotNull { (_, episodes) ->
                val watched = episodes.mapNotNull { episode ->
                    historyByUri[episode.video.uri]?.let { episode to it }
                }.maxByOrNull { it.second.lastPlayedAt }?.first ?: return@mapNotNull null
                val season = watched.parsed.season ?: return@mapNotNull null
                val number = watched.parsed.episode ?: return@mapNotNull null
                val next = episodes.asSequence()
                    .filter { candidate ->
                        val candidateSeason = candidate.parsed.season ?: return@filter false
                        val candidateNumber = candidate.parsed.episode ?: return@filter false
                        candidateSeason > season ||
                            (candidateSeason == season && candidateNumber > number)
                    }
                    .sortedWith(
                        compareBy<ClassifiedLibraryVideo> { it.parsed.season }
                            .thenBy { it.parsed.episode }
                            .thenBy { it.video.displayName.lowercase(java.util.Locale.ROOT) }
                    )
                    .firstOrNull() ?: return@mapNotNull null
                NextEpisodeSuggestion(watched.parsed.title, watched, next)
            }
            .sortedBy { it.seriesTitle.lowercase(java.util.Locale.ROOT) }
    }
}
