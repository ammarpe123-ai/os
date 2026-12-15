package com.path.player.designsystem

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * The application's internal language is Persian. This object makes that explicit for
 * TalkBack, date formatting and platform text services, and supplies a consistent numeral
 * policy:
 *
 * - Human counts, percentages, step numbers and file sizes use Persian digits (۰–۹).
 * - Clocks, durations, codecs, bitrates and URLs stay in Latin digits inside an LTR
 *   isolation run, because mixing them with Persian digits breaks scanning and
 *   round-tripping of technical values.
 */
object OsLocale {
    val PERSIAN: Locale = Locale.forLanguageTag("fa-IR")
    const val LANGUAGE_TAG = "fa-IR"

    /** Wraps a context with a Persian configuration without touching stored preferences. */
    fun wrap(context: Context): Context {
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(PERSIAN)
        configuration.setLayoutDirection(PERSIAN)
        return context.createConfigurationContext(configuration)
    }
}

object OsNumbers {
    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    /** Converts ASCII digits to Persian digits. Other characters are preserved. */
    fun toPersian(value: String): String = buildString(value.length) {
        value.forEach { character ->
            append(if (character in '0'..'9') PERSIAN_DIGITS[character - '0'] else character)
        }
    }

    fun count(value: Int): String = toPersian(value.coerceAtLeast(0).toString())

    fun count(value: Long): String = toPersian(value.coerceAtLeast(0L).toString())

    /** Formats an already-formatted decimal string (for sizes and percentages). */
    fun count(value: String): String = toPersian(value)

    fun count(value: Int, unit: String): String = "${count(value)} $unit"

    fun percent(value: Int): String = "${count(value.coerceIn(0, 100))}٪"

    fun percent(fraction: Float): String = percent((fraction * 100f).toInt())

    /** "۱ از ۴" step indicator, used by the onboarding and wizard surfaces. */
    fun step(current: Int, total: Int): String = "${count(current)} از ${count(total)}"

    /** Persian-digit file size with Persian unit words; safe inside RTL sentences. */
    fun size(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        if (safe < 1024L) return "${count(safe)} بایت"
        val units = listOf("کیلوبایت", "مگابایت", "گیگابایت", "ترابایت")
        var value = safe.toDouble()
        var unitIndex = -1
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        val formatted = if (value >= 100.0) {
            String.format(java.util.Locale.US, "%.0f", value)
        } else {
            String.format(java.util.Locale.US, "%.1f", value)
        }
        return "${toPersian(formatted).replace('.', '٫')} ${units[unitIndex]}"
    }
}
