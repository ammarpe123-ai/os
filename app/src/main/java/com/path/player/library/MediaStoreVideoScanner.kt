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

    fun scan(context: Context): List<LibraryVideo> {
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
            }
        }.toTypedArray()
        val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC, ${MediaStore.Video.Media.DISPLAY_NAME} COLLATE NOCASE ASC"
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
            val relativePathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
            } else -1
            while (cursor.moveToNext()) {
                MediaStoreScanLimit.ensureCanAppend(result.size)
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn).orEmpty().ifBlank { "Video" }
                val uri = ContentUris.withAppendedId(collection, id)
                result += LibraryVideo(
                    uri = uri.toString(),
                    displayName = name,
                    sizeBytes = cursor.getLong(sizeColumn).coerceAtLeast(0L),
                    lastModified = cursor.getLong(modifiedColumn).coerceAtLeast(0L) * 1000L,
                    relativePath = relativePathColumn.takeIf { it >= 0 }?.let { cursor.getString(it) }
                )
            }
        } ?: throw IllegalStateException("MediaStore did not return a readable cursor.")
        return result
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
