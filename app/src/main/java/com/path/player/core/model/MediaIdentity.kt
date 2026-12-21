package com.path.player.core.model

import java.util.Locale

/**
 * Stable key for one media item. The playable URI is the identity the rest of the
 * app already uses (history, per-media preferences, transcripts), so this helper
 * only removes the non-semantic fragment and normalizes the scheme casing. It is
 * intentionally string-based so the rule can be unit-tested without Android.
 */
object MediaIdentity {
    fun normalize(rawUri: String): String {
        val trimmed = rawUri.trim()
        if (trimmed.isEmpty()) return ""
        val withoutFragment = trimmed.substringBefore('#')
        val separator = withoutFragment.indexOf("://")
        if (separator <= 0) return withoutFragment
        val scheme = withoutFragment.substring(0, separator).lowercase(Locale.ROOT)
        return scheme + withoutFragment.substring(separator)
    }

    fun same(first: String, second: String): Boolean {
        val left = normalize(first)
        return left.isNotEmpty() && left == normalize(second)
    }

    fun isUsable(rawUri: String): Boolean = normalize(rawUri).isNotEmpty()

    /** Canonical scheme for private-vault media. */
    const val VAULT_SCHEME = "osvault"

    /** Longest vault item id accepted from a URI; real ids are UUID-sized. */
    const val MAX_VAULT_ID_LENGTH = 128

    /**
     * True for every `osvault:` URI, well-formed or not. Storage boundaries use this so a
     * malformed vault URI can never be treated as ordinary media and leak into plaintext
     * history, favorites, playlists, transcripts or subtitle attachments.
     */
    fun isVault(rawUri: String): Boolean = vaultSchemeRemainder(rawUri) != null

    /**
     * Canonical vault item id, or null when [rawUri] is not a well-formed vault URI.
     *
     * Accepts `osvault://<id>`, `osvault:///<id>` and the platform's opaque `osvault:<id>`
     * form, case-insensitively. Blank ids and ids with extra path segments are rejected so
     * the data source and the identity checks cannot disagree about the same URI.
     */
    fun vaultItemId(rawUri: String): String? {
        val remainder = vaultSchemeRemainder(rawUri) ?: return null
        val segments = remainder.removePrefix("//").split('/').filter { it.isNotBlank() }
        if (segments.size != 1) return null
        val id = segments.single()
        if (id.length > MAX_VAULT_ID_LENGTH) return null
        if (!id.all { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }) return null
        return id
    }

    /** Builds the canonical playable URI for a vault item id. */
    fun vaultUri(id: String): String = "$VAULT_SCHEME://$id"

    private fun vaultSchemeRemainder(rawUri: String): String? {
        val trimmed = rawUri.trim()
        val schemeEnd = trimmed.indexOf(':')
        if (schemeEnd <= 0) return null
        if (!trimmed.substring(0, schemeEnd).equals(VAULT_SCHEME, ignoreCase = true)) return null
        return trimmed.substring(schemeEnd + 1).substringBefore('#')
    }
}
