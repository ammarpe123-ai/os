package com.path.player.library

/**
 * Describes the visibility boundary of a MediaStore query.
 * PARTIAL means Android 14 selected-photo/video access; absence from that
 * query is not evidence that a previously seen item was deleted.
 */
enum class MediaAccessScope {
    FULL,
    PARTIAL,
    UNAVAILABLE
}

/**
 * Reconciles a fresh MediaStore observation with the in-memory device index.
 *
 * Only a successful FULL observation is authoritative for removals. A PARTIAL
 * observation can add/update visible items but must retain all unseen entries.
 * UNAVAILABLE is non-authoritative and retains the prior snapshot unchanged.
 */
object MediaLibraryReconciler {
    fun resolveAccessScope(
        initialScope: MediaAccessScope,
        currentScope: MediaAccessScope,
        volumeTopologyChanged: Boolean
    ): MediaAccessScope {
        if (initialScope == MediaAccessScope.UNAVAILABLE || currentScope == MediaAccessScope.UNAVAILABLE) {
            return MediaAccessScope.UNAVAILABLE
        }
        return if (
            initialScope == MediaAccessScope.FULL &&
            currentScope == MediaAccessScope.FULL &&
            !volumeTopologyChanged
        ) MediaAccessScope.FULL else MediaAccessScope.PARTIAL
    }

    fun reconcile(
        previous: List<LibraryVideo>,
        discovered: List<LibraryVideo>,
        accessScope: MediaAccessScope
    ): List<LibraryVideo> {
        val discoveredByUri = discovered.associateBy { it.uri }
        val merged = when (accessScope) {
            MediaAccessScope.FULL -> discoveredByUri
            MediaAccessScope.PARTIAL -> buildMap {
                previous.forEach { put(it.uri, it) }
                discoveredByUri.forEach { (uri, video) -> put(uri, video) }
            }
            MediaAccessScope.UNAVAILABLE -> previous.associateBy { it.uri }
        }
        return merged.values.sortedWith(
            compareByDescending<LibraryVideo> { it.lastModified }
                .thenBy { it.displayName.lowercase(java.util.Locale.ROOT) }
                .thenBy { it.uri }
        )
    }
}
