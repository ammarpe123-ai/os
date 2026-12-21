package com.path.player.library

enum class MediaScanDisposition {
    /** The observation may replace/merge the snapshot. */
    APPLY,
    /** A FULL query returned empty while a previous snapshot existed; wait for confirmation. */
    PRESERVE_UNCONFIRMED_EMPTY,
    /** Access was lost or is partial; the caller must not treat absence as deletion. */
    PRESERVE_NON_AUTHORITATIVE
}

/**
 * Separates a legitimate empty library from a transient empty MediaStore response.
 *
 * A provider that is still starting up, a permission transition, or a partially initialized
 * volume can return zero rows without meaning "the user deleted every video". A first empty
 * FULL result over a non-empty snapshot is therefore unconfirmed; a second consecutive empty
 * result is accepted so a genuinely emptied library eventually converges.
 */
object MediaScanCompletenessPolicy {
    const val REQUIRED_EMPTY_CONFIRMATIONS = 2

    fun evaluate(
        discoveredCount: Int,
        previousCount: Int,
        accessScope: MediaAccessScope,
        consecutiveEmptyFullScans: Int
    ): MediaScanDisposition {
        if (accessScope == MediaAccessScope.UNAVAILABLE) return MediaScanDisposition.PRESERVE_NON_AUTHORITATIVE
        if (accessScope != MediaAccessScope.FULL) return MediaScanDisposition.APPLY
        if (discoveredCount == 0 && previousCount > 0 &&
            consecutiveEmptyFullScans < REQUIRED_EMPTY_CONFIRMATIONS
        ) {
            return MediaScanDisposition.PRESERVE_UNCONFIRMED_EMPTY
        }
        return MediaScanDisposition.APPLY
    }
}
