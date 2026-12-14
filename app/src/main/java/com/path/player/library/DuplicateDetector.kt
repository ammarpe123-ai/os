package com.path.player.library

/**
 * A set of library entries that look like the same file stored more than once. Groups are
 * intentionally conservative: entries must share a normalized base name *and* the exact
 * byte size, so two different videos that happen to share a title are never merged.
 */
data class DuplicateGroup(
    val key: String,
    val videos: List<LibraryVideo>
) {
    /** Bytes that could be reclaimed by keeping one copy. Approximate, display only. */
    val reclaimableBytes: Long
        get() = videos.drop(1).sumOf { it.sizeBytes.coerceAtLeast(0L) }
}

object DuplicateDetector {
    /** Very small files are ignored so placeholder/zero-byte entries do not create noise. */
    const val MIN_SIZE_BYTES = 64L * 1024L

    private val extension = Regex("""(?i)\.[a-z0-9]{1,5}$""")

    /** Base file name without extension, normalized for matching (not for display). */
    fun normalizedName(displayName: String): String =
        normalizeLibrarySearchText(extension.replace(displayName.trim(), ""))

    fun signature(video: LibraryVideo): String? {
        if (video.sizeBytes < MIN_SIZE_BYTES) return null
        val name = normalizedName(video.displayName)
        if (name.isBlank()) return null
        return "$name|${video.sizeBytes}"
    }

    fun findGroups(videos: List<LibraryVideo>, minGroupSize: Int = 2): List<DuplicateGroup> {
        require(minGroupSize >= 2) { "A duplicate group needs at least two entries" }
        return videos
            .mapNotNull { video -> signature(video)?.let { it to video } }
            .groupBy({ it.first }, { it.second })
            .filterValues { it.size >= minGroupSize }
            .map { (key, group) -> DuplicateGroup(key, group.sortedBy { it.displayName }) }
            .sortedByDescending { it.reclaimableBytes }
    }

    /** Every URI that appears in at least one duplicate group, for filtering the library. */
    fun duplicateUris(videos: List<LibraryVideo>): Set<String> =
        findGroups(videos).flatMap { group -> group.videos.map { it.uri } }.toSet()
}
