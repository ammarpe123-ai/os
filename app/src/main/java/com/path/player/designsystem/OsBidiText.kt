package com.path.player.designsystem

/**
 * Direction-safe text helpers. Persian UI text is RTL; timestamps, codec ids and numbers
 * stay LTR inside it, otherwise Android's bidi algorithm can reorder "1:02 / 3:40".
 */
object OsBidiText {
    private const val LRM = "\u200E"
    private const val LRI = "\u2066"
    private const val PDI = "\u2069"

    fun isolateLtr(value: String): String =
        if (value.isEmpty()) value else "$LRM$value$LRM"

    /** Strong LTR isolation for filenames, URLs and technical tokens embedded in Persian. */
    fun isolateTechnical(value: String): String =
        if (value.isEmpty()) value else "$LRI$value$PDI"

    /** A filename may mix Persian and Latin; isolate it so the extension stays readable. */
    fun filename(value: String): String = isolateTechnical(value)

    /** "m:ss" or "h:mm:ss", wrapped so it renders left-to-right in an RTL paragraph. */
    fun clock(milliseconds: Long): String {
        val totalSeconds = (milliseconds.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        val raw = if (hours > 0) {
            "%d:%02d:%02d".format(java.util.Locale.US, hours, minutes, seconds)
        } else {
            "%d:%02d".format(java.util.Locale.US, minutes, seconds)
        }
        return isolateLtr(raw)
    }

    fun clockPair(positionMs: Long, durationMs: Long): String =
        if (durationMs > 0L) "${clock(positionMs)} / ${clock(durationMs)}" else clock(positionMs)

    /** Joins metadata fragments with a bullet, skipping blanks. */
    fun metadata(vararg parts: String?): String =
        parts.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }.joinToString(" • ")

    /** Directory label for a folder name, e.g. "Movies" from "Movies/" or "/Movies". */
    fun folderLabel(path: String?): String? =
        path?.trim()?.trim('/')?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
}
