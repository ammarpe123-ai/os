package com.path.player.ui

import com.path.player.designsystem.OsBidiText
import com.path.player.library.LibraryVideo

internal data class FolderEntry(
    val name: String,
    /** Full path relative to the scanned root; distinct from [name] when two folders share a basename. */
    val path: String,
    val videos: List<LibraryVideo>
) {
    val sizeBytes: Long get() = videos.sumOf { it.sizeBytes }
}

internal enum class FolderSort(val label: String) {
    NAME("نام"),
    COUNT("تعداد"),
    SIZE("حجم")
}

/** Pure folder grouping used by the folder browser and the home preview. */
internal object FolderBrowseModel {
    const val UNFILED_FOLDER = "بدون پوشه"

    fun folderPathOf(video: LibraryVideo): String =
        video.relativePath?.trim()?.trim('/')?.takeIf { it.isNotBlank() } ?: UNFILED_FOLDER

    fun folderNameOf(video: LibraryVideo): String =
        OsBidiText.folderLabel(folderPathOf(video)) ?: UNFILED_FOLDER

    fun isHiddenFolder(name: String): Boolean = name.startsWith(".") || name.startsWith("_")

    fun isHiddenPath(path: String): Boolean =
        path.split('/').any { it.isNotBlank() && isHiddenFolder(it) }

    fun group(videos: List<LibraryVideo>, showHidden: Boolean): List<FolderEntry> =
        videos
            .groupBy(::folderPathOf)
            .filterKeys { showHidden || !isHiddenPath(it) }
            .map { (path, folderVideos) ->
                FolderEntry(folderNameOf(folderVideos.first()), path, folderVideos)
            }

    fun sort(folders: List<FolderEntry>, sort: FolderSort): List<FolderEntry> = when (sort) {
        FolderSort.NAME -> folders.sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
        FolderSort.COUNT -> folders.sortedByDescending { it.videos.size }
        FolderSort.SIZE -> folders.sortedByDescending { it.sizeBytes }
    }
}
