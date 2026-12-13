package com.path.player.feature.library

/**
 * Deterministic queue rules for a playlist snapshot.
 *
 * Only currently resolvable media are eligible for playback. The original playlist
 * order is preserved and duplicate URIs are removed defensively.
 */
object PlaylistQueuePolicy {
    const val MAX_QUEUE_ITEMS = 100
    fun requiresLimitNotice(requestedItemCount: Int): Boolean =
        requestedItemCount > MAX_QUEUE_ITEMS

    fun playableUris(entries: List<Pair<String, Boolean>>): List<String> =
        entries.asSequence()
            .filter { (uri, available) -> available && uri.isNotBlank() }
            .map { it.first }
            .distinct()
            .toList()

    fun boundedQueue(queue: List<String>): List<String> = queue.take(MAX_QUEUE_ITEMS)

    fun buildQueue(primaryUri: String, queuedUris: List<String>): List<String> =
        boundedQueue((listOf(primaryUri) + queuedUris).filter { it.isNotBlank() }.distinct())

    fun initialIndex(queue: List<String>, requestedUri: String?): Int {
        require(queue.isNotEmpty()) { "صف پخش ویدیوی قابل پخش ندارد." }
        return requestedUri?.let(queue::indexOf)?.takeIf { it >= 0 } ?: 0
    }

    fun nextIndex(currentIndex: Int, itemCount: Int): Int? {
        if (itemCount <= 0 || currentIndex !in 0 until itemCount) return null
        return (currentIndex + 1).takeIf { it < itemCount }
    }

    fun previousIndex(currentIndex: Int, itemCount: Int): Int? {
        if (itemCount <= 0 || currentIndex !in 0 until itemCount) return null
        return (currentIndex - 1).takeIf { it >= 0 }
    }
}
