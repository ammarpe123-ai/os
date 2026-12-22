package com.path.player.library

enum class MediaKind { SERIES_EPISODE, MOVIE }

data class ParsedMediaTitle(
    val title: String,
    val kind: MediaKind,
    val season: Int? = null,
    val episode: Int? = null,
    val year: Int? = null
) {
    fun episodeLabel(): String? {
        val s = season ?: return null
        val e = episode ?: return null
        return "S${s.toString().padStart(2, '0')} • E${e.toString().padStart(2, '0')}"
    }
}

object MediaTitleParser {
    private val patterns = listOf(
        // S01E02, S01.E02, S01EP02 and "S01 EP02" are the same episode in the wild.
        Regex("""(?i)^(.+?)[ ._\-]+S(\d{1,2})[ ._\-]*EP?(\d{1,3})(?:[ ._\-]*E\d{1,3})?.*$"""),
        Regex("""(?i)^(.+?)[ ._\-]+(\d{1,2})x(\d{1,3}).*$"""),
        Regex("""(?i)^(.+?)[ ._\-]+Season[ ._\-]*(\d{1,2})[ ._\-]+Episode[ ._\-]*(\d{1,3}).*$""")
    )
    private val yearPattern = Regex("""(?:^|[ ._\-(\[])(19\d{2}|20\d{2})(?:$|[ ._\-)\]])""")
    private val extensionPattern = Regex("""(?i)\.(mp4|m4v|mkv|webm|mov|avi|3gp|ts|mts|m2ts|mpg|mpeg|flv|wmv|ogv)$""")
    private val separators = Regex("""[._]+""")
    private val spaces = Regex("""\s+""")

    fun parse(fileName: String): ParsedMediaTitle {
        val name = extensionPattern.replace(fileName.trim(), "")
        for (pattern in patterns) {
            val match = pattern.find(name) ?: continue
            val title = clean(match.groupValues[1])
            val season = match.groupValues[2].toIntOrNull()
            val episode = match.groupValues[3].toIntOrNull()
            if (title.isNotBlank() && season != null && episode != null) {
                return ParsedMediaTitle(title, MediaKind.SERIES_EPISODE, season, episode)
            }
        }
        val year = yearPattern.find(name)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val title = clean(name.replace(yearPattern, " "))
        return ParsedMediaTitle(title.ifBlank { clean(name) }, MediaKind.MOVIE, year = year)
    }

    private fun clean(value: String): String =
        spaces.replace(separators.replace(value, " "), " ")
            .trim(' ', '-', '_', '.', '[', ']', '(', ')')
            .trim()
}
