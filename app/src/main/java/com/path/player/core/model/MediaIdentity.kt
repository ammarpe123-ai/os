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

    /** Vault items must never leak into unencrypted history, favorites or playlists. */
    fun isVault(rawUri: String): Boolean = normalize(rawUri).startsWith("osvault://")
}
