package com.path.player.ui

import com.path.player.library.LibraryVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private fun folderVideo(uri: String, path: String?, size: Long = 100L) =
    LibraryVideo(uri = uri, displayName = uri, sizeBytes = size, lastModified = 0L, relativePath = path)

class FolderBrowseModelTest {
    @Test
    fun `videos group by their real relative path label`() {
        val folders = FolderBrowseModel.group(
            listOf(
                folderVideo("a", "/Movies/Action/"),
                folderVideo("b", "/Movies/Action/"),
                folderVideo("c", "Shows/Season 1")
            ),
            showHidden = false
        )

        assertEquals(2, folders.size)
        assertEquals(2, folders.first { it.name == "Action" }.videos.size)
        assertEquals(1, folders.first { it.name == "Season 1" }.videos.size)
    }

    @Test
    fun `distinct folders with the same basename stay separate`() {
        val folders = FolderBrowseModel.group(
            listOf(
                folderVideo("a", "Movies/Action"),
                folderVideo("b", "Series/Action")
            ),
            showHidden = false
        )

        assertEquals(2, folders.size)
        assertEquals(listOf("Movies/Action", "Series/Action"), folders.map { it.path }.sorted())
        assertEquals(setOf("Action"), folders.map { it.name }.toSet())
    }

    @Test
    fun `a hidden segment hides the whole nested path`() {
        val folders = FolderBrowseModel.group(
            listOf(
                folderVideo("a", ".cache/Movies"),
                folderVideo("b", "Movies")
            ),
            showHidden = false
        )

        assertEquals(listOf("Movies"), folders.map { it.path })
    }

    @Test
    fun `videos without a provider path land in the unfiled folder`() {
        val folders = FolderBrowseModel.group(listOf(folderVideo("a", null)), showHidden = false)

        assertEquals(1, folders.size)
        assertEquals(FolderBrowseModel.UNFILED_FOLDER, folders.single().name)
    }

    @Test
    fun `hidden folders are filtered unless explicitly enabled`() {
        val videos = listOf(
            folderVideo("a", ".thumbnails"),
            folderVideo("b", "_private"),
            folderVideo("c", "Movies")
        )

        val hidden = FolderBrowseModel.group(videos, showHidden = false)
        val visible = FolderBrowseModel.group(videos, showHidden = true)

        assertEquals(listOf("Movies"), hidden.map { it.name })
        assertEquals(3, visible.size)
    }

    @Test
    fun `hidden folder detection covers dot and underscore prefixes`() {
        assertTrue(FolderBrowseModel.isHiddenFolder(".cache"))
        assertTrue(FolderBrowseModel.isHiddenFolder("_backup"))
        assertFalse(FolderBrowseModel.isHiddenFolder("Movies"))
        assertFalse(FolderBrowseModel.isHiddenFolder(""))
    }

    @Test
    fun `sorting by name, count and size is deterministic`() {
        val folders = FolderBrowseModel.group(
            listOf(
                folderVideo("a1", "Alpha", 10),
                folderVideo("a2", "Alpha", 10),
                folderVideo("b", "Beta", 100),
                folderVideo("c", "Gamma", 50)
            ),
            showHidden = false
        )

        assertEquals(listOf("Alpha", "Beta", "Gamma"), FolderBrowseModel.sort(folders, FolderSort.NAME).map { it.name })
        assertEquals(listOf("Alpha", "Beta", "Gamma"), FolderBrowseModel.sort(folders, FolderSort.COUNT).map { it.name })
        assertEquals(listOf("Beta", "Gamma", "Alpha"), FolderBrowseModel.sort(folders, FolderSort.SIZE).map { it.name })
        assertEquals(20L, folders.first { it.name == "Alpha" }.sizeBytes)
    }
}
