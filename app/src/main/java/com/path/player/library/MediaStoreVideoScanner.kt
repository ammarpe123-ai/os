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
    fun scan(context: Context): List<LibraryVideo> {
        val resolver = context.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED
        )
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
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn).orEmpty().ifBlank { "Video" }
                val uri = ContentUris.withAppendedId(collection, id)
                result += LibraryVideo(
                    uri = uri.toString(),
                    displayName = name,
                    sizeBytes = cursor.getLong(sizeColumn).coerceAtLeast(0L),
                    lastModified = cursor.getLong(modifiedColumn).coerceAtLeast(0L) * 1000L
                )
            }
        } ?: throw IllegalStateException("MediaStore did not return a readable cursor.")
        return result
    }
}
