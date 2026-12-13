package com.path.player.library

data class ClassifiedLibraryVideo(
    val video: LibraryVideo,
    val parsed: ParsedMediaTitle
)

data class SeriesSeasonGroup(
    val title: String,
    val season: Int,
    val episodes: List<ClassifiedLibraryVideo>
) {
    val key: String
        get() = title.lowercase(java.util.Locale.ROOT) + "#season=" + season
}

object MediaLibraryGrouping {
    fun groupSeries(entries: List<ClassifiedLibraryVideo>): List<SeriesSeasonGroup> {
        return entries.asSequence()
            .filter {
                it.parsed.kind == MediaKind.SERIES_EPISODE &&
                    it.parsed.season != null &&
                    it.parsed.episode != null
            }
            .groupBy {
                it.parsed.title.trim().lowercase(java.util.Locale.ROOT) to it.parsed.season!!
            }
            .map { (identity, items) ->
                val ordered = items.sortedWith(
                    compareBy<ClassifiedLibraryVideo> { it.parsed.episode ?: Int.MAX_VALUE }
                        .thenBy { it.video.displayName.lowercase(java.util.Locale.ROOT) }
                        .thenByDescending { it.video.lastModified }
                )
                SeriesSeasonGroup(
                    title = ordered.first().parsed.title,
                    season = identity.second,
                    episodes = ordered
                )
            }
            .sortedWith(
                compareBy<SeriesSeasonGroup> { it.title.lowercase(java.util.Locale.ROOT) }
                    .thenBy { it.season }
            )
    }
}
