package com.path.player.library

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore

/**
 * Reads the system media index. It does not walk arbitrary folders and only
 * returns items exposed by MediaStore under the app's current media permission.
 */
object MediaStoreVideoScanner {
    // Bound memory use for unusually large libraries. Never return a silently
    // truncated index: callers must treat an exceeded limit as an incomplete scan.
    private const val MAX_ITEMS = MediaStoreScanLimit.MAX_ITEMS

    fun scan(
        context: Context,
        shouldContinue: () -> Boolean = { true }
    ): List<LibraryVideo> {
        val resolver = context.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
                add(MediaStore.Video.Media.VOLUME_NAME)
            } else {
                // RELATIVE_PATH/VOLUME_NAME do not exist before Android 10. DATA is the only
                // way to recover a folder label and volume there.
                @Suppress("DEPRECATION")
                add(MediaStore.Video.Media.DATA)
            }
        }.toTypedArray()
        val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC, " +
            "${MediaStore.Video.Media.DISPLAY_NAME} COLLATE NOCASE ASC, " +
            "${MediaStore.Video.Media._ID} ASC"
        val selection = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                "${MediaStore.MediaColumns.IS_PENDING}=0 AND ${MediaStore.MediaColumns.IS_TRASHED}=0"
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                "${MediaStore.MediaColumns.IS_PENDING}=0"
            else -> null
        }
        val result = ArrayList<LibraryVideo>()
        resolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val modifiedColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
            val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
            val relativePathColumn = if (modern) cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH) else -1
            val volumeColumn = if (modern) cursor.getColumnIndex(MediaStore.Video.Media.VOLUME_NAME) else -1
            @Suppress("DEPRECATION")
            val dataColumn = if (modern) -1 else cursor.getColumnIndex(MediaStore.Video.Media.DATA)
            while (cursor.moveToNext()) {
                if (!shouldContinue()) {
                    throw java.util.concurrent.CancellationException("MediaStore scan was superseded.")
                }
                MediaStoreScanLimit.ensureCanAppend(result.size)
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn).orEmpty().ifBlank { "Video" }
                val data = dataColumn.takeIf { it >= 0 }?.let { cursor.getString(it) }
                val volumeName = if (modern) {
                    volumeColumn.takeIf { it >= 0 }?.let { cursor.getString(it) }
                } else {
                    deriveVolumeFromData(data)
                }
                // MediaStore ids are unique per volume. Use a concrete volume URI for removable
                // media; primary storage keeps the legacy aggregate URI for compatibility.
                val itemCollection = if (modern && !volumeName.isNullOrBlank() &&
                    volumeName != MediaStore.VOLUME_EXTERNAL_PRIMARY
                ) {
                    MediaStore.Video.Media.getContentUri(volumeName)
                } else {
                    // Keep the legacy aggregate URI for primary storage so existing history
                    // and index rows remain playable after this upgrade.
                    collection
                }
                result += LibraryVideo(
                    uri = ContentUris.withAppendedId(itemCollection, id).toString(),
                    displayName = name,
                    sizeBytes = cursor.getLong(sizeColumn).coerceAtLeast(0L),
                    lastModified = cursor.getLong(modifiedColumn).coerceAtLeast(0L) * 1000L,
                    relativePath = if (modern) {
                        relativePathColumn.takeIf { it >= 0 }?.let { cursor.getString(it) }
                    } else {
                        deriveRelativePathFromData(data)
                    },
                    volumeName = volumeName
                )
            }
        } ?: throw IllegalStateException("MediaStore did not return a readable cursor.")
        return result
    }

    /**
     * Derives a volume label from a pre-Android-10 `DATA` path. `external_primary` matches the
     * modern MediaStore name for the shared storage; removable volumes use their UUID.
     */
    internal fun deriveVolumeFromData(data: String?): String? {
        val normalized = data?.trim()?.replace('\\', '/').orEmpty()
        if (normalized.isEmpty()) return null
        return when {
            normalized == "/sdcard" || normalized.startsWith("/storage/emulated/") ||
                normalized == "/storage/self/primary" ||
                normalized.startsWith("/storage/self/primary/") ||
                normalized.startsWith("/sdcard/") -> "external_primary"
            normalized.startsWith("/storage/") ->
                normalized.removePrefix("/storage/").substringBefore('/').takeIf { it.isNotBlank() }
            else -> null
        }
    }

    /** Derives a folder label (relative to the volume root) from a pre-Android-10 `DATA` path. */
    internal fun deriveRelativePathFromData(data: String?): String? {
        val normalized = data?.trim()?.replace('\\', '/').orEmpty()
        if (normalized.isEmpty()) return null
        val parent = normalized.substringBeforeLast('/', "")
        if (parent.isBlank() || parent == "/") return null
        val volume = deriveVolumeFromData(normalized)
        val relative = when {
            parent.startsWith("/storage/emulated/") ->
                parent.removePrefix("/storage/emulated/").substringAfter('/', "")
            parent == "/storage/self/primary" -> ""
            parent.startsWith("/storage/self/primary/") ->
                parent.removePrefix("/storage/self/primary/")
            parent == "/sdcard" -> ""
            parent.startsWith("/sdcard/") -> parent.removePrefix("/sdcard/")
            volume != null && parent == "/storage/$volume" -> ""
            volume != null && parent.startsWith("/storage/$volume/") ->
                parent.removePrefix("/storage/$volume/")
            else -> parent
        }
        return relative.trim('/').takeIf { it.isNotBlank() }
    }
}

/** Pure guard shared with unit tests so scan limits cannot silently truncate results. */
internal object MediaStoreScanLimit {
    const val MAX_ITEMS = 20_000

    fun ensureCanAppend(currentCount: Int) {
        check(currentCount >= 0) { "MediaStore scan count cannot be negative." }
        check(currentCount < MAX_ITEMS) {
            "MediaStore video count exceeds the supported scan limit of $MAX_ITEMS."
        }
    }
}
