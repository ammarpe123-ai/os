package com.path.player.library

import java.text.Normalizer
import java.util.Locale

private val searchDiacritics = Regex("\\p{Mn}+")
private val searchWhitespace = Regex("\\s+")

/**
 * Normalizes text only for matching local media search.
 * The original filename/title must always be retained for display.
 */
internal fun normalizeLibrarySearchText(value: String): String {
    val compatibilityNormalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
    return compatibilityNormalized
        .replace('\u0640'.toString(), "")
        .replace('\u200C'.toString(), "")
        .replace('\u064A', '\u06CC')
        .replace('\u0649', '\u06CC')
        .replace('\u0643', '\u06A9')
        .replace(searchDiacritics, "")
        .replace(searchWhitespace, " ")
        .trim()
        .lowercase(Locale.ROOT)
}
