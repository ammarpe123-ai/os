package com.path.player.designsystem

import androidx.compose.ui.graphics.vector.ImageVector
import com.path.player.ui.OsMainDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the icon vocabulary: one glyph per concept, distinct glyphs for state pairs, and the
 * navigation destinations reading from the same map. Authored for Phase 7; not executed in the
 * authoring pass.
 */
class OsIconographyTest {

    private fun concepts(): List<Pair<String, ImageVector>> = listOf(
        "home" to OsIconography.home,
        "library" to OsIconography.library,
        "folder" to OsIconography.folder,
        "studio" to OsIconography.studio,
        "playlist" to OsIconography.playlist,
        "settings" to OsIconography.settings,
        "history" to OsIconography.history,
        "movie" to OsIconography.movie,
        "series" to OsIconography.series,
        "search" to OsIconography.search,
        "back" to OsIconography.back,
        "chevronForward" to OsIconography.chevronForward,
        "expandMore" to OsIconography.expandMore,
        "close" to OsIconography.close,
        "add" to OsIconography.add,
        "check" to OsIconography.check,
        "moreVertical" to OsIconography.moreVertical,
        "moreHorizontal" to OsIconography.moreHorizontal,
        "favoriteOn" to OsIconography.favoriteOn,
        "favoriteOff" to OsIconography.favoriteOff,
        "volumeOn" to OsIconography.volumeOn,
        "volumeOff" to OsIconography.volumeOff,
        "locked" to OsIconography.locked,
        "unlocked" to OsIconography.unlocked,
        "info" to OsIconography.info,
        "success" to OsIconography.success,
        "warning" to OsIconography.warning,
        "error" to OsIconography.error,
        "help" to OsIconography.help,
        "delete" to OsIconography.delete,
        "playFilled" to OsIconography.playFilled,
        "pauseFilled" to OsIconography.pauseFilled,
        "fullscreenEnter" to OsIconography.fullscreenEnter,
        "fullscreenExit" to OsIconography.fullscreenExit,
        "next" to OsIconography.next,
        "previous" to OsIconography.previous,
        "subtitles" to OsIconography.subtitles,
        "audioTrack" to OsIconography.audioTrack,
        "speed" to OsIconography.speed,
        "tools" to OsIconography.tools,
        "sleepTimer" to OsIconography.sleepTimer,
        "pictureInPicture" to OsIconography.pictureInPicture,
        "aspectRatio" to OsIconography.aspectRatio,
        "orientation" to OsIconography.orientation
    )

    @Test
    fun `every concept owns a distinct glyph`() {
        val byName = mutableMapOf<String, String>()
        concepts().forEach { (concept, icon) ->
            val previous = byName[icon.name]
            assertNull("$concept and ${previous ?: "?"} must not share the glyph ${icon.name}", previous)
            byName[icon.name] = concept
        }
        assertTrue("the vocabulary must cover the shared surface", concepts().size >= 40)
        assertEquals("no duplicate glyph keys", concepts().size, byName.size)
    }

    @Test
    fun `state is never carried by colour alone`() {
        assertNotEquals(OsIconography.favoriteOn.name, OsIconography.favoriteOff.name)
        assertNotEquals(OsIconography.volumeOn.name, OsIconography.volumeOff.name)
        assertNotEquals(OsIconography.locked.name, OsIconography.unlocked.name)
        assertNotEquals(OsIconography.playFilled.name, OsIconography.pauseFilled.name)
        assertNotEquals(OsIconography.fullscreenEnter.name, OsIconography.fullscreenExit.name)
        assertNotEquals(OsIconography.moreVertical.name, OsIconography.moreHorizontal.name)
    }

    @Test
    fun `transport glyphs are filled and navigation glyphs are outlined`() {
        listOf(
            OsIconography.playFilled,
            OsIconography.pauseFilled,
            OsIconography.fullscreenEnter
        ).forEach { assertTrue("${it.name} must be a filled glyph", it.name.startsWith("Filled.")) }

        OsMainDestination.entries.forEach { destination ->
            assertTrue(
                "${destination.name} must use an outlined glyph",
                destination.icon.name.contains("Outlined")
            )
        }
    }

    @Test
    fun `navigation reads the shared vocabulary`() {
        assertEquals(OsIconography.home.name, OsMainDestination.HOME.icon.name)
        assertEquals(OsIconography.library.name, OsMainDestination.LIBRARY.icon.name)
        assertEquals(OsIconography.folder.name, OsMainDestination.FOLDERS.icon.name)
        assertEquals(OsIconography.studio.name, OsMainDestination.STUDIO.icon.name)
        assertEquals(OsIconography.playlist.name, OsMainDestination.PLAYLISTS.icon.name)
        assertEquals(OsIconography.settings.name, OsMainDestination.SETTINGS.icon.name)
    }
}
