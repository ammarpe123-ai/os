package com.path.player.data.library

import com.path.player.library.LibraryVideo
import ir.masir.os.core.common.OsError
import ir.masir.os.core.common.OsResult
import ir.masir.os.core.library.MediaLibraryRepository
import ir.masir.os.core.media.MediaItem
import ir.masir.os.core.media.VideoId
import kotlinx.coroutines.CancellationException

/**
 * Bridges the existing Android media index to the platform-neutral library contract.
 * VideoId carries the content URI only as an opaque identifier; core never parses it.
 * The source must perform blocking I/O off the caller's main thread.
 */
class MediaStoreLibraryRepositoryAdapter(
    private val loadSnapshot: suspend () -> List<LibraryVideo>
) : MediaLibraryRepository {

    override suspend fun findById(id: VideoId): OsResult<MediaItem?> = safely {
        loadSnapshot().firstOrNull { it.uri == id.value }?.toCoreItem()
    }

    override suspend fun search(query: String, limit: Int): OsResult<List<MediaItem>> {
        if (limit !in MIN_LIMIT..MAX_LIMIT) {
            return OsResult.Failure(OsError.Validation("library_limit_out_of_range"))
        }
        return safely {
            val normalizedQuery = query.trim()
            loadSnapshot()
                .asSequence()
                .filter { normalizedQuery.isEmpty() || it.displayName.contains(normalizedQuery, ignoreCase = true) }
                .take(limit)
                .map { it.toCoreItem() }
                .toList()
        }
    }

    private suspend fun <T> safely(block: suspend () -> T): OsResult<T> = try {
        OsResult.Success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: SecurityException) {
        OsResult.Failure(OsError.PermissionDenied)
    } catch (_: Exception) {
        OsResult.Failure(OsError.IoFailure)
    }

    private fun LibraryVideo.toCoreItem() = MediaItem(
        id = VideoId(uri),
        displayName = displayName.ifBlank { "Video" },
        durationMs = null,
        sizeBytes = sizeBytes.coerceAtLeast(0L),
        mimeType = null,
        modifiedAtEpochMillis = lastModified.coerceAtLeast(0L),
    )

    private companion object {
        const val MIN_LIMIT = 1
        const val MAX_LIMIT = 10000
    }
}
