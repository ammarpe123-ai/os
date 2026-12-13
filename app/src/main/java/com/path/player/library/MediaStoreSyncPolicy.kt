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

object MediaStoreSyncPolicy {
    fun capture(context: Context): List<MediaStoreVolumeToken>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val volumes = MediaStore.getExternalVolumeNames(context).sorted()
        if (volumes.isEmpty()) return null
        return volumes.map { volume ->
            val version = MediaStore.getVersion(context, volume) ?: return null
            val generation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                MediaStore.getGeneration(context, volume) else null
            MediaStoreVolumeToken(volume, version, generation)
        }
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
}
