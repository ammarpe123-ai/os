package com.path.player.library

import android.content.Context
import android.os.Build
import android.provider.MediaStore

data class MediaStoreVolumeToken(val volumeName: String, val version: String, val generation: Long?)

data class MediaStoreSyncPlan(
    val tokens: List<MediaStoreVolumeToken>,
    val canSkipQuery: Boolean,
    val volumeTopologyChanged: Boolean
)

/**
 * Baseline update for a completed scan.
 *
 * A topology change must advance the persisted baseline so later scans can
 * verify it again. It is not authoritative, so the next scan must still run a
 * full query before it may skip.
 */
data class MediaStoreSyncCommit(
    val tokens: List<MediaStoreVolumeToken>,
    val fullSnapshotAuthoritative: Boolean
)

object MediaStoreSyncPolicy {
    fun supportsVolumeTokens(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    fun capture(context: Context): List<MediaStoreVolumeToken>? {
        if (!supportsVolumeTokens()) return null
        val volumes = MediaStore.getExternalVolumeNames(context).sorted()
        if (volumes.isEmpty()) return null
        return volumes.map { volume ->
            val version = MediaStore.getVersion(context, volume) ?: return null
            val generation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                MediaStore.getGeneration(context, volume) else null
            MediaStoreVolumeToken(volume, version, generation)
        }
    }

    /** True only when two captures describe the same baseline, including generations. */
    fun sameBaseline(first: List<MediaStoreVolumeToken>?, second: List<MediaStoreVolumeToken>?): Boolean {
        if (first == null || second == null) return false
        return first.sortedBy { it.volumeName } == second.sortedBy { it.volumeName }
    }

    fun plan(
        current: List<MediaStoreVolumeToken>?,
        previous: List<MediaStoreVolumeToken>,
        hasSuccessfulFullSnapshot: Boolean,
        accessScope: MediaAccessScope
    ): MediaStoreSyncPlan {
        val now = current?.sortedBy { it.volumeName }
        val old = previous.sortedBy { it.volumeName }
        val topologyChanged = now != null && old.isNotEmpty() && now.map { it.volumeName } != old.map { it.volumeName }
        val comparable = now != null && now.isNotEmpty() &&
            now.all { it.generation != null } && old.isNotEmpty() && old.all { it.generation != null }
        val unchanged = comparable && now == old
        val skip = accessScope == MediaAccessScope.FULL && hasSuccessfulFullSnapshot &&
            !topologyChanged && unchanged
        return MediaStoreSyncPlan(now.orEmpty(), skip, topologyChanged)
    }

    /**
     * Decides how to persist the volume baseline after a scan.
     *
     * Tokens are saved whenever capture succeeded, even for a non-authoritative
     * scan, so a topology change cannot pin the catalog to a stale baseline.
     * Only a full-access scan may mark the snapshot authoritative and allow a
     * later scan to skip the query. A failed capture must not erase an existing
     * baseline. Legacy platforms expose no tokens; their successful full scan is
     * still remembered with an empty token list.
     */
    fun commit(
        capturedTokens: List<MediaStoreVolumeToken>?,
        tokenCaptureSupported: Boolean,
        currentAccessScope: MediaAccessScope,
        effectiveAccessScope: MediaAccessScope
    ): MediaStoreSyncCommit? {
        if (currentAccessScope != MediaAccessScope.FULL) return null
        val tokens = capturedTokens ?: when {
            tokenCaptureSupported -> return null
            effectiveAccessScope == MediaAccessScope.FULL -> emptyList()
            else -> return null
        }
        return MediaStoreSyncCommit(
            tokens = tokens,
            fullSnapshotAuthoritative = effectiveAccessScope == MediaAccessScope.FULL
        )
    }
}
