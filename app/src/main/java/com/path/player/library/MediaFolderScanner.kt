package com.path.player.library

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile

data class LibraryVideo(
    val uri: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModified: Long
)

object MediaFolderScanner {
    private val videoExtensions = setOf(
        "mp4", "m4v", "mkv", "webm", "mov", "avi", "3gp",
        "ts", "mts", "m2ts", "mpg", "mpeg", "flv", "wmv", "ogv"
    )

    fun isSupportedVideo(displayName: String, mimeType: String?): Boolean {
        val extension = displayName.substringAfterLast('.', "").lowercase()
        return extension in videoExtensions || mimeType?.startsWith("video/", ignoreCase = true) == true
    }

    fun scan(
        context: Context,
        treeUri: Uri,
        maxDepth: Int = 8,
        maxItems: Int = 1000
    ): List<LibraryVideo> {
        require(maxDepth >= 0) { "Maximum folder depth cannot be negative" }
        require(maxItems in 1..10_000) { "Maximum item count is outside the safe range" }

        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
        if (!root.isDirectory) return emptyList()

        val visitedDirectories = HashSet<String>()
        val videos = ArrayList<LibraryVideo>()

        fun visit(directory: DocumentFile, depth: Int) {
            if (depth > maxDepth || videos.size >= maxItems) return
            if (!visitedDirectories.add(directory.uri.toString())) return

            val children = try {
                directory.listFiles()
            } catch (_: SecurityException) {
                if (depth == 0) throw IllegalStateException("دسترسی پوشه لغو شده است؛ پوشه را دوباره انتخاب کن.")
                return
            } catch (_: RuntimeException) {
                if (depth == 0) throw IllegalStateException("پوشه قابل خواندن نیست؛ دسترسی آن را دوباره بررسی کن.")
                return
            }

            for (child in children) {
                if (videos.size >= maxItems) break
                try {
                    when {
                        child.isDirectory && depth < maxDepth -> visit(child, depth + 1)
                        child.isFile -> {
                            val name = child.name.orEmpty()
                            if (isSupportedVideo(name, child.type)) {
                                videos += LibraryVideo(
                                    uri = child.uri.toString(),
                                    displayName = name.ifBlank { "Video" },
                                    sizeBytes = child.length().coerceAtLeast(0L),
                                    lastModified = child.lastModified().coerceAtLeast(0L)
                                )
                            }
                        }
                    }
                } catch (_: SecurityException) {
                    // A provider may revoke access to an individual child while scanning.
                } catch (_: RuntimeException) {
                    // Ignore a malformed/unavailable document and continue with siblings.
                }
            }
        }

        visit(root, 0)
        return videos.sortedWith(
            compareByDescending<LibraryVideo> { it.lastModified }
                .thenBy { it.displayName.lowercase() }
        )
    }
}
