package com.path.player.studio

import com.path.player.library.LibraryVideo

data class FolderUsage(
    val label: String,
    val videoCount: Int,
    val totalBytes: Long
) {
    init {
        require(label.isNotBlank()) { "Folder label cannot be blank." }
        require(videoCount >= 0 && totalBytes >= 0L) { "Folder usage values cannot be negative." }
    }
}

data class DuplicateCandidateGroup(
    val sizeBytes: Long,
    val videos: List<LibraryVideo>
) {
    init {
        require(sizeBytes > 0L) { "Duplicate candidate size must be positive." }
        require(videos.size >= 2) { "A duplicate candidate group needs at least two files." }
    }
}

data class StorageOverview(
    val totalVideos: Int,
    val totalBytes: Long,
    val folders: List<FolderUsage>,
    val duplicateCandidates: List<DuplicateCandidateGroup>,
    val largeVideos: List<LibraryVideo>
)

object StorageAnalyzer {
    const val DEFAULT_LARGE_FILE_THRESHOLD_BYTES = 1L * 1024L * 1024L * 1024L

    fun overview(
        videos: List<LibraryVideo>,
        largeFileThresholdBytes: Long = DEFAULT_LARGE_FILE_THRESHOLD_BYTES,
        maxDuplicateGroups: Int = 100
    ): StorageOverview {
        require(largeFileThresholdBytes >= 0L) { "Large-file threshold cannot be negative." }
        require(maxDuplicateGroups in 1..1_000) { "Duplicate group limit is outside the supported range." }
        val folders = videos.groupBy { folderLabel(it) }
            .map { (label, items) ->
                FolderUsage(label, items.size, items.sumOf { it.sizeBytes.coerceAtLeast(0L) })
            }
            .sortedByDescending { it.totalBytes }
        val duplicateCandidates = videos
            .filter { it.sizeBytes > 0L }
            .groupBy { it.sizeBytes }
            .filterValues { it.size >= 2 }
            .map { (size, items) -> DuplicateCandidateGroup(size, items) }
            .sortedByDescending { it.sizeBytes }
            .take(maxDuplicateGroups)
        return StorageOverview(
            totalVideos = videos.size,
            totalBytes = videos.sumOf { it.sizeBytes.coerceAtLeast(0L) },
            folders = folders,
            duplicateCandidates = duplicateCandidates,
            largeVideos = videos.filter { it.sizeBytes >= largeFileThresholdBytes }
                .sortedByDescending { it.sizeBytes }
        )
    }

    fun folderLabel(video: LibraryVideo): String {
        val path = video.relativePath?.trim()?.trimEnd('/')?.takeIf { it.isNotBlank() }
            ?: return "بدون پوشه"
        return path.substringAfterLast('/').ifBlank { path }
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        if (safe < 1_024L) return "$safe B"
        val units = listOf("KB", "MB", "GB", "TB")
        var value = safe.toDouble()
        var unitIndex = -1
        while (value >= 1_024.0 && unitIndex < units.lastIndex) {
            value /= 1_024.0
            unitIndex++
        }
        return if (value >= 100.0) {
            "%.0f %s".format(value, units[unitIndex])
        } else {
            "%.1f %s".format(value, units[unitIndex])
        }
    }
}

enum class MediaIntegrityStatus { READABLE, UNREADABLE, NO_TRACKS, UNKNOWN }

data class MediaIntegrityResult(
    val mediaUri: String,
    val status: MediaIntegrityStatus,
    val trackCount: Int = 0,
    val durationMs: Long? = null,
    val detail: String? = null
)

data class DuplicateVerification(
    val sizeBytes: Long,
    val fingerprint: String,
    val videos: List<LibraryVideo>
)

/**
 * Groups size-based candidates by a content fingerprint. Only groups whose
 * fingerprints match are reported as duplicates; no file is deleted or moved.
 */
object DuplicateVerifier {
    fun verify(
        candidates: List<DuplicateCandidateGroup>,
        fingerprint: (LibraryVideo) -> String?
    ): List<DuplicateVerification> = candidates.mapNotNull { group ->
        val byFingerprint = group.videos.mapNotNull { video ->
            fingerprint(video)?.takeIf { it.isNotBlank() }?.let { it to video }
        }.groupBy({ it.first }, { it.second })
        byFingerprint.entries
            .filter { it.value.size >= 2 }
            .map { (hash, videos) -> DuplicateVerification(group.sizeBytes, hash, videos) }
            .takeIf { it.isNotEmpty() }
    }.flatten()
}
