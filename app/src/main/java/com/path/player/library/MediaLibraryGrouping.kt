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
    /**
     * Groups series seasons. Delegates to [SeriesModel] so the deterministic, Persian-digit-aware
     * rules live in one place; existing callers keep the same [SeriesSeasonGroup] shape.
     */
    fun groupSeries(entries: List<ClassifiedLibraryVideo>): List<SeriesSeasonGroup> =
        SeriesModel.groupSeries(entries)
}
