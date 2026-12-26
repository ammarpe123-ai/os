package com.path.player.library

import java.util.Locale

/** One unambiguous series episode resolved from a file name. */
data class SeriesDetection(
    val title: String,
    val season: Int,
    val episode: Int
)

/**
 * Deterministic series/episode grouping derived only from file names.
 *
 * This is intentionally stricter than a "best guess": [detect] returns null unless the file name
 * carries a clear, single season/episode marker (`S01E02`, `S01 EP02`, `1x03`, or
 * `Season 1 Episode 3`) that does not conflict with another marker. Ambiguous names are never
 * assigned an invented series or episode number.
 *
 * Persian (۰-۹) and Arabic-Indic (٠-٩) digits are folded to ASCII before matching so a Persian
 * release name is recognized exactly like its ASCII equivalent.
 *
 * Grouping preserves the original [LibraryVideo] identity and sorts by a stable, total order, so
 * the same library always produces the same groups. It does not persist anything; groups are
 * recomputed from the current snapshot.
 */
object SeriesModel {

    private val extensionPattern = Regex(
        """(?i)\.(mp4|m4v|mkv|webm|mov|avi|3gp|ts|mts|m2ts|mpg|mpeg|flv|wmv|ogv)$"""
    )

    // Kept in lock-step with MediaTitleParser so an ASCII name is grouped exactly as before.
    private val episodePatterns = listOf(
        Regex("""(?i)^(.+?)[ ._\-]+S(\d{1,2})[ ._\-]*EP?(\d{1,3})(?:[ ._\-]*E\d{1,3})?.*$"""),
        Regex("""(?i)^(.+?)[ ._\-]+(\d{1,2})x(\d{1,3}).*$"""),
        Regex("""(?i)^(.+?)[ ._\-]+Season[ ._\-]*(\d{1,2})[ ._\-]+Episode[ ._\-]*(\d{1,3}).*$""")
    )
    private val separators = Regex("""[._]+""")
    private val spaces = Regex("""\s+""")
    private val seasonFolderPattern = Regex("""(?i)^(?:season|s)[ ._\-]*(\d{1,2})$""")
    // Matched against a digit-folded segment, so ASCII digits cover every supported numeral set.
    private val persianSeasonFolderPattern = Regex("""^فصل[ ]*(\d{1,2})$""")
    private val episodeMarkerPattern = Regex(
        """(?:^|[ ._\-])(?:E|EP|Episode)[ ._\-]?(\d{1,3})(?:$|[ ._\-])""",
        RegexOption.IGNORE_CASE
    )
    private val episodeAnywherePattern = Regex(
        """(?:S\d{1,2}[ ._\-]*E\d{1,3})|(?:\d{1,2}x\d{1,3})""",
        RegexOption.IGNORE_CASE
    )
    private val seasonOnlyPattern = Regex(
        """(?:^|[ ._\-])S(\d{1,2})(?:$|[ ._\-])""",
        RegexOption.IGNORE_CASE
    )

    private const val MAX_SEASON = 99
    private const val MAX_EPISODE = 999

    /**
     * Resolves a single, unambiguous season/episode marker, or null.
     *
     * Null is returned when there is no marker, when the parsed numbers are out of range, or when
     * two different markers in the same name disagree. A single repeated marker (for example
     * `S01E02` matching one pattern and `1x02` matching another for the same pair) is fine.
     */
    fun detect(fileName: String): SeriesDetection? {
        val name = extensionPattern.replace(fileName.trim(), "")
        if (name.isBlank()) return null
        val normalized = foldDigits(name)
        var chosen: SeriesDetection? = null
        val pairs = HashSet<Pair<Int, Int>>()
        for (pattern in episodePatterns) {
            val match = pattern.find(normalized) ?: continue
            val title = clean(match.groupValues[1])
            val season = match.groupValues[2].toIntOrNull() ?: continue
            val episode = match.groupValues[3].toIntOrNull() ?: continue
            if (title.isBlank()) continue
            if (season !in 1..MAX_SEASON || episode !in 1..MAX_EPISODE) continue
            pairs += season to episode
            if (chosen == null) chosen = SeriesDetection(title, season, episode)
        }
        return if (pairs.size == 1) chosen else null
    }

    /**
     * Folder-assisted detection: used only when the file name alone has no complete marker.
     *
     * It requires exactly one path segment that names a season, an explicit episode marker in the
     * file name, and a parent folder that supplies the series title. Anything else stays null —
     * a bare trailing number is never treated as an episode.
     */
    fun detect(fileName: String, relativePath: String?): SeriesDetection? {
        detect(fileName)?.let { return it }
        return detectFromFolder(fileName, relativePath)
    }

    private fun detectFromFolder(fileName: String, relativePath: String?): SeriesDetection? {
        if (relativePath.isNullOrBlank()) return null
        val name = extensionPattern.replace(fileName.trim(), "")
        val episodes = episodeMarkerPattern.findAll(foldDigits(name))
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .filter { it in 1..MAX_EPISODE }
            .toSet()
        if (episodes.size != 1) return null
        val segments = relativePath.split('/', '\\').filter { it.isNotBlank() }
        val seasonMatches = segments.mapIndexedNotNull { index, segment ->
            folderSeason(segment)?.let { index to it }
        }
        if (seasonMatches.size != 1) return null
        val (index, season) = seasonMatches.single()
        if (index == 0) return null
        val title = clean(segments[index - 1])
        if (title.isBlank()) return null
        return SeriesDetection(title, season, episodes.single())
    }

    private fun folderSeason(segment: String): Int? {
        // Folder segments are folded exactly like file names, so `فصل ٢` (Arabic-Indic) and
        // `Season ۲` (Persian) resolve the same way their ASCII equivalents do.
        val trimmed = foldDigits(segment.trim())
        val season = seasonFolderPattern.matchEntire(trimmed)?.groupValues?.get(1)?.toIntOrNull()
            ?: persianSeasonFolderPattern.matchEntire(trimmed)?.groupValues?.get(1)?.toIntOrNull()
            ?: return null
        // Seasons are 1-based, exactly like the file-name parser: `Season 0` / `S00` / `فصل ۰`
        // is not a season this app models (specials are not grouped), so it must stay unresolved
        // instead of producing a season the name parser would reject.
        return season.takeIf { it in 1..MAX_SEASON }
    }

    /**
     * Entries that look episodic but were not grouped. Surfaced so the UI can say so instead of
     * silently dropping them; they are never assigned an invented series or episode number.
     */
    fun ambiguousEntries(entries: List<ClassifiedLibraryVideo>): List<ClassifiedLibraryVideo> =
        entries.filter { entry ->
            val parsed = entry.parsed
            val grouped = parsed.kind == MediaKind.SERIES_EPISODE &&
                parsed.season != null && parsed.episode != null
            !grouped && looksEpisodic(entry.video)
        }

    /** True when a file name or folder hints at an episode without a complete, single marker. */
    fun looksEpisodic(video: LibraryVideo): Boolean {
        val name = extensionPattern.replace(video.displayName.trim(), "")
        val folded = foldDigits(name)
        if (episodeMarkerPattern.containsMatchIn(folded)) return true
        if (episodeAnywherePattern.containsMatchIn(folded)) return true
        if (seasonOnlyPattern.containsMatchIn(folded)) return true
        return video.relativePath
            ?.split('/', '\\')
            ?.filter { it.isNotBlank() }
            ?.any { folderSeason(it) != null } == true
    }

    /**
     * Upgrades a title that the general parser classified as a movie but that carries an
     * unambiguous episode marker (typically a Persian-digit release). A title already classified
     * as an episode is returned unchanged, so existing behaviour is preserved.
     */
    fun refine(parsed: ParsedMediaTitle, fileName: String, relativePath: String?): ParsedMediaTitle {
        if (parsed.kind == MediaKind.SERIES_EPISODE && parsed.season != null && parsed.episode != null) {
            return parsed
        }
        val detection = detect(fileName, relativePath) ?: return parsed
        return ParsedMediaTitle(
            title = detection.title,
            kind = MediaKind.SERIES_EPISODE,
            season = detection.season,
            episode = detection.episode,
            year = parsed.year
        )
    }

    fun refine(parsed: ParsedMediaTitle, fileName: String): ParsedMediaTitle =
        refine(parsed, fileName, null)

    /**
     * Groups entries into series seasons.
     *
     * An entry is grouped when [detect] resolves it, or — to avoid hiding anything the existing
     * parser already classified — when the entry is already a complete `SERIES_EPISODE`. The
     * returned episodes keep their original [LibraryVideo] and are ordered by episode, then name,
     * then most-recently-modified, then URI, so the order is fully deterministic.
     */
    fun groupSeries(entries: List<ClassifiedLibraryVideo>): List<SeriesSeasonGroup> {
        val resolved = entries.mapNotNull { entry ->
            val parsed = entry.parsed
            if (parsed.kind == MediaKind.SERIES_EPISODE &&
                parsed.season != null && parsed.episode != null
            ) {
                ResolvedEpisode(entry, parsed.title, parsed.season, parsed.episode)
            } else {
                val detection = detect(entry.video.displayName, entry.video.relativePath) ?: return@mapNotNull null
                // Reuse the strict detection so a caller that did not run [refine] still gets a
                // correct season/episode label for a Persian-digit release.
                val corrected = ClassifiedLibraryVideo(
                    entry.video,
                    ParsedMediaTitle(
                        title = detection.title,
                        kind = MediaKind.SERIES_EPISODE,
                        season = detection.season,
                        episode = detection.episode,
                        year = parsed.year
                    )
                )
                ResolvedEpisode(corrected, detection.title, detection.season, detection.episode)
            }
        }

        return resolved
            .groupBy { it.normalizedTitle to it.season }
            .map { (_, items) ->
                val ordered = items.sortedWith(
                    compareBy<ResolvedEpisode> { it.episode }
                        .thenBy { it.entry.video.displayName.lowercase(Locale.ROOT) }
                        .thenByDescending { it.entry.video.lastModified }
                        .thenBy { it.entry.video.uri }
                )
                val first = ordered.first()
                SeriesSeasonGroup(
                    title = first.title,
                    season = first.season,
                    episodes = ordered.map { it.entry }
                )
            }
            .sortedWith(
                compareBy<SeriesSeasonGroup> { it.title.lowercase(Locale.ROOT) }
                    .thenBy { it.season }
                    .thenBy { it.key }
            )
    }

    /** Folds Persian and Arabic-Indic digits to ASCII so marker matching is script-agnostic. */
    fun foldDigits(value: String): String = buildString(value.length) {
        value.forEach { character ->
            append(
                when (character) {
                    in '\u06F0'..'\u06F9' -> '0' + (character - '\u06F0')
                    in '\u0660'..'\u0669' -> '0' + (character - '\u0660')
                    else -> character
                }
            )
        }
    }

    private fun clean(value: String): String =
        spaces.replace(separators.replace(value, " "), " ")
            .trim(' ', '-', '_', '.', '[', ']', '(', ')')
            .trim()

    private data class ResolvedEpisode(
        val entry: ClassifiedLibraryVideo,
        val title: String,
        val season: Int,
        val episode: Int
    ) {
        val normalizedTitle: String get() = title.trim().lowercase(Locale.ROOT)
    }
}
