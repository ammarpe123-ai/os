package ir.masir.os.core.library

import ir.masir.os.core.common.OpaqueId
import ir.masir.os.core.common.OsResult
import ir.masir.os.core.media.MediaItem
import ir.masir.os.core.media.VideoId

/** Storage discovery is implemented by platform adapters; consumers only see domain results. */
interface MediaLibraryRepository {
    suspend fun findById(id: VideoId): OsResult<MediaItem?>
    suspend fun search(query: String, limit: Int): OsResult<List<MediaItem>>
}

enum class ScanStatus { IDLE, RUNNING, PAUSED, COMPLETED, CANCELLED, FAILED }

data class ScanSnapshot(
    val operationId: OpaqueId?,
    val status: ScanStatus,
    val discoveredCount: Int,
    val issueCount: Int,
) {
    init {
        require(discoveredCount >= 0)
        require(issueCount >= 0)
        require(status == ScanStatus.IDLE || operationId != null) {
            "An active or completed scan must retain its operation identifier"
        }
    }
}

/** Expected operational failures are returned as OsResult.Failure, not hidden in exceptions. */
interface MediaScanController {
    suspend fun start(): OsResult<OpaqueId>
    suspend fun pause(): OsResult<Unit>
    suspend fun resume(): OsResult<Unit>
    suspend fun cancel(): OsResult<Unit>
    suspend fun snapshot(): OsResult<ScanSnapshot>
}
