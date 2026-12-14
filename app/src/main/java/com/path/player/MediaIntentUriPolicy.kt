package com.path.player

import java.util.Locale

/**
 * Schemes accepted when OS receives media through Android's VIEW/SEND intents.
 * Keep this deliberately narrow: arbitrary webpage schemes must never be treated
 * as playable media sources.
 */
internal object MediaIntentUriPolicy {
    private val allowedSchemes = setOf("content", "file", "http", "https")

    fun acceptsScheme(scheme: String?): Boolean =
        scheme?.lowercase(Locale.ROOT) in allowedSchemes

    /** Extracts the scheme without constructing an Android [android.net.Uri]. */
    fun schemeOf(uri: String): String? {
        val value = uri.trim()
        val separator = value.indexOf(':')
        if (separator <= 0) return null
        return value.substring(0, separator).lowercase(Locale.ROOT).takeIf { it.isNotBlank() }
    }
}
