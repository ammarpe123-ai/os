package com.path.player.studio

import com.path.player.library.LibraryVideo
import com.path.player.library.MediaKind
import com.path.player.library.MediaTitleParser
import java.util.Locale

enum class LocalMediaKind { MOVIE, SERIES_EPISODE, EDUCATIONAL, OTHER }

/**
 * User-entered metadata. Nothing here is fetched from an online provider.
 * Fields remain null until the user explicitly saves them.
 */
data class LocalMediaMetadata(
    val mediaUri: String,
    val userTitle: String? = null,
    val kind: LocalMediaKind? = null,
    val year: Int? = null,
    val genre: String? = null,
    val cast: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val collection: String? = null,
    val notes: String? = null,
    val updatedAtMs: Long = 0L
) {
    init {
        require(mediaUri.isNotBlank()) { "Metadata media URI cannot be blank." }
        require(updatedAtMs >= 0L) { "Metadata timestamp cannot be negative." }
        require(userTitle == null || userTitle.length <= 200) { "Metadata title is too long." }
        require(genre == null || genre.length <= 200) { "Metadata genre is too long." }
        require(cast == null || cast.length <= 1_000) { "Metadata cast is too long." }
        require(collection == null || collection.length <= 120) { "Metadata collection is too long." }
        require(notes == null || notes.length <= 2_000) { "Metadata notes are too long." }
        require(year == null || year in 1870..2200) { "Metadata year is outside the supported range." }
        require(season == null || season in 0..500) { "Metadata season is outside the supported range." }
        require(episode == null || episode in 0..10_000) { "Metadata episode is outside the supported range." }
    }

    val hasUserEdits: Boolean
        get() = listOfNotNull(userTitle, kind, year, genre, cast, season, episode, collection, notes).isNotEmpty()
}

enum class TitleSource { FILENAME, USER }

data class RecognizedMedia(
    val title: String,
    val kind: LocalMediaKind,
    val season: Int?,
    val episode: Int?,
    val year: Int?,
    val titleSource: TitleSource,
    val userEdited: Boolean
)

object LocalMetadataRules {
    fun resolve(video: LibraryVideo, metadata: LocalMediaMetadata?): RecognizedMedia {
        val parsed = MediaTitleParser.parse(video.displayName)
        val userTitle = metadata?.userTitle?.trim()?.takeIf { it.isNotBlank() }
        val kind = metadata?.kind ?: when (parsed.kind) {
            MediaKind.SERIES_EPISODE -> LocalMediaKind.SERIES_EPISODE
            MediaKind.MOVIE -> if (looksEducational(parsed.title)) LocalMediaKind.EDUCATIONAL else LocalMediaKind.MOVIE
        }
        return RecognizedMedia(
            title = userTitle ?: parsed.title,
            kind = kind,
            season = metadata?.season ?: parsed.season,
            episode = metadata?.episode ?: parsed.episode,
            year = metadata?.year ?: parsed.year,
            titleSource = if (userTitle != null) TitleSource.USER else TitleSource.FILENAME,
            userEdited = metadata?.hasUserEdits == true
        )
    }

    fun looksEducational(title: String): Boolean {
        val normalized = title.lowercase(Locale.ROOT)
        return educationalTokens.any { normalized.contains(it) }
    }

    fun validate(metadata: LocalMediaMetadata): List<String> {
        val errors = mutableListOf<String>()
        metadata.userTitle?.let {
            if (it.isBlank()) errors += "عنوان نمی‌تواند فقط فاصله باشد."
        }
        if (metadata.kind == LocalMediaKind.SERIES_EPISODE) {
            if (metadata.season == null || metadata.episode == null) {
                errors += "برای قسمت سریال، شمارهٔ فصل و قسمت لازم است."
            }
        }
        return errors
    }

    private val educationalTokens = listOf(
        "documentary", "lecture", "course", "tutorial", "lesson", "class", "seminar", "training",
        "مستند", "آموزش", "درس", "دوره", "کلاس", "کارگاه", "سخنرانی"
    )
}

data class SmartCollection(
    val id: String,
    val name: String,
    val rule: SmartCollectionRule
) {
    init {
        require(id.isNotBlank()) { "Smart collection ID cannot be blank." }
        require(name.isNotBlank()) { "Smart collection name cannot be blank." }
    }
}

enum class SmartCollectionRule {
    UNFINISHED,
    FAVORITES,
    RECENTLY_ADDED,
    EDUCATIONAL,
    SERIES,
    MOVIES,
    LARGE_FILES
}

object SmartCollections {
    val builtIn: List<SmartCollection> = listOf(
        SmartCollection("builtin-unfinished", "ادامهٔ ناتمام", SmartCollectionRule.UNFINISHED),
        SmartCollection("builtin-favorites", "علاقه‌مندی‌ها", SmartCollectionRule.FAVORITES),
        SmartCollection("builtin-recent", "تازه اضافه‌شده", SmartCollectionRule.RECENTLY_ADDED),
        SmartCollection("builtin-educational", "آموزشی و مستند", SmartCollectionRule.EDUCATIONAL),
        SmartCollection("builtin-series", "سریال‌ها", SmartCollectionRule.SERIES),
        SmartCollection("builtin-movies", "فیلم‌ها", SmartCollectionRule.MOVIES),
        SmartCollection("builtin-large", "فایل‌های حجیم", SmartCollectionRule.LARGE_FILES)
    )

    fun evaluate(
        rule: SmartCollectionRule,
        videos: List<LibraryVideo>,
        history: List<com.path.player.core.model.MediaLibraryEntry>,
        favorites: Set<String>,
        metadata: Map<String, LocalMediaMetadata>,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 300
    ): List<LibraryVideo> {
        require(limit in 1..2_000) { "Smart collection limit is outside the supported range." }
        val historyByUri = history.associateBy { it.uri }
        val result: List<LibraryVideo> = if (rule == SmartCollectionRule.UNFINISHED) {
            videos.filter { video ->
                val entry = historyByUri[video.uri]
                entry != null &&
                    entry.durationMs > 0L &&
                    entry.lastPositionMs >= 10_000L &&
                    entry.lastPositionMs < (entry.durationMs * 9 / 10)
            }
        } else if (rule == SmartCollectionRule.FAVORITES) {
            videos.filter { it.uri in favorites }
        } else if (rule == SmartCollectionRule.RECENTLY_ADDED) {
            videos.filter { video ->
                video.lastModified > 0L && nowMs - video.lastModified in 0..RECENT_WINDOW_MS
            }.sortedByDescending { it.lastModified }
        } else if (rule == SmartCollectionRule.EDUCATIONAL) {
            videos.filter { video ->
                LocalMetadataRules.resolve(video, metadata[video.uri]).kind == LocalMediaKind.EDUCATIONAL
            }
        } else if (rule == SmartCollectionRule.SERIES) {
            videos.filter { video ->
                LocalMetadataRules.resolve(video, metadata[video.uri]).kind == LocalMediaKind.SERIES_EPISODE
            }
        } else if (rule == SmartCollectionRule.MOVIES) {
            videos.filter { video ->
                LocalMetadataRules.resolve(video, metadata[video.uri]).kind == LocalMediaKind.MOVIE
            }
        } else {
            videos.filter { it.sizeBytes >= LARGE_FILE_THRESHOLD_BYTES }
                .sortedByDescending { it.sizeBytes }
        }
        return result.take(limit)
    }

    const val RECENT_WINDOW_MS = 14L * 24L * 60L * 60L * 1_000L
    const val LARGE_FILE_THRESHOLD_BYTES = 1L * 1024L * 1024L * 1024L
}
