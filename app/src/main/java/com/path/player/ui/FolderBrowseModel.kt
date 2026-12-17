package com.path.player.ui

import com.path.player.designsystem.OsBidiText
import com.path.player.library.LibraryVideo

internal data class FolderEntry(
    val name: String,
    /** Full path relative to the volume root; distinct from [name] when two folders share a basename. */
    val path: String,
    /** Volume + path identity. Two same-named folders on different volumes keep separate keys. */
    val key: String,
    val videos: List<LibraryVideo>,
    /** Shown in the row when the same path also exists on another volume. */
    val volumeName: String? = null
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
    const val ALL_VIDEOS_KEY = "all|videos"

    /** Synthetic folder that exposes the flat, cross-folder video list. */
    fun allVideosEntry(videos: List<LibraryVideo>): FolderEntry = FolderEntry(
        name = "همهٔ ویدیوها",
        path = "",
        key = ALL_VIDEOS_KEY,
        videos = videos.sortedWith(
            compareByDescending<LibraryVideo> { it.lastModified }.thenBy { it.uri }
        )
    )

    fun folderPathOf(video: LibraryVideo): String =
        video.relativePath?.trim()?.trim('/')?.takeIf { it.isNotBlank() } ?: UNFILED_FOLDER

    fun folderNameOf(video: LibraryVideo): String =
        OsBidiText.folderLabel(folderPathOf(video)) ?: UNFILED_FOLDER

    /** Volume-aware identity so the same path on two volumes never merges. */
    fun folderKeyOf(video: LibraryVideo): String {
        val source = video.volumeName?.trim()?.takeIf { it.isNotBlank() }
            // SAF entries have no volume name. Their provider URI still separates them from
            // MediaStore paths that happen to use the same folder label.
            ?: video.uri.substringBeforeLast('/', missingDelimiterValue = "")
                .takeIf { it.isNotBlank() }
            ?: "local"
        return source + "|" + folderPathOf(video)
    }

    fun isHiddenFolder(name: String): Boolean = name.startsWith(".") || name.startsWith("_")

    fun isHiddenPath(path: String): Boolean =
        path.split('/').any { it.isNotBlank() && isHiddenFolder(it) }

    fun group(videos: List<LibraryVideo>, showHidden: Boolean): List<FolderEntry> =
        videos
            .groupBy(::folderKeyOf)
            .filter { (_, folderVideos) -> showHidden || !isHiddenPath(folderPathOf(folderVideos.first())) }
            .map { (key, folderVideos) ->
                FolderEntry(
                    name = folderNameOf(folderVideos.first()),
                    path = folderPathOf(folderVideos.first()),
                    key = key,
                    videos = folderVideos,
                    volumeName = folderVideos.first().volumeName
                )
            }

    fun sort(folders: List<FolderEntry>, sort: FolderSort): List<FolderEntry> = when (sort) {
        FolderSort.NAME -> folders.sortedWith(
            compareBy<FolderEntry> { it.name.lowercase(java.util.Locale.ROOT) }.thenBy { it.key }
        )
        FolderSort.COUNT -> folders.sortedWith(
            compareByDescending<FolderEntry> { it.videos.size }.thenBy { it.key }
        )
        FolderSort.SIZE -> folders.sortedWith(
            compareByDescending<FolderEntry> { it.sizeBytes }.thenBy { it.key }
        )
    }
}
