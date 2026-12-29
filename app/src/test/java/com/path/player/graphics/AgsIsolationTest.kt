package com.path.player.graphics

import com.path.player.designsystem.OsGraphicsTuning
import com.path.player.ui.ags.AgsActions
import com.path.player.ui.ags.AgsUiState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The architectural guard between AGS and video.
 *
 * AGS is the interface graphics/profile system. Switching a profile must be unable to change
 * Media3 resize mode, crop/zoom, aspect ratio, decoder, Surface, HDR or colour — not "should
 * not", but *cannot*: the model has no video field, the effect surface has no video member, the
 * AGS sources reference no player API, and the player's own preference is a separate store.
 */
class AgsIsolationTest {

    @Test
    fun `an AGS configuration has interface fields only`() {
        val names = instanceFieldNames(AgsConfiguration::class.java)
        assertEquals(
            setOf("motion", "ambient", "glass", "depth", "vignette"),
            names
        )
    }

    @Test
    fun `the AGS effect mapping exposes no video operation`() {
        val methods = AgsTuning::class.java.declaredMethods
            .filter { it.declaringClass == AgsTuning::class.java }
        assertTrue(methods.isNotEmpty())
        methods.forEach { method ->
            val name = method.name.lowercase()
            assertFalse("AgsTuning.${method.name} looks like a video operation", name.contains("resize"))
            assertFalse("AgsTuning.${method.name} looks like a video operation", name.contains("video"))
            assertFalse("AgsTuning.${method.name} looks like a video operation", name.contains("fit"))
            assertTrue(
                "AgsTuning.${method.name} must return interface tuning or a boolean",
                method.returnType == OsGraphicsTuning::class.java || method.returnType == Boolean::class.javaPrimitiveType
            )
        }
    }

    @Test
    fun `the AGS UI state and actions carry no player surface`() {
        assertEquals(setOf("ags", "experienceMode"), instanceFieldNames(AgsUiState::class.java))
        val actionNames = instanceFieldNames(AgsActions::class.java)
        assertEquals(setOf("onActivateProfile", "onUpdateConfig"), actionNames)
        actionNames.forEach { name ->
            assertFalse(name.contains("fit"))
            assertFalse(name.contains("resize"))
        }
    }

    @Test
    fun `activating a profile only changes which configuration is active`() {
        val before = AgsState.DEFAULT
        AgsProfiles.all.forEach { profile ->
            val after = before.withActive(profile)
            assertEquals(profile, after.activeProfile)
            assertEquals("activation must not rewrite any stored profile", before.configs, after.configs)
        }
    }

    @Test
    fun `no AGS source references a player or video-fit API`() {
        val forbidden = listOf(
            "AspectRatioFrameLayout",
            "resizeMode",
            "videoFit",
            "PlayerView",
            "PlayerVideoFit",
            "setVideoSurface",
            "MediaItem",
            "media3"
        )
        agsSources().forEach { file ->
            val text = file.readText()
            forbidden.forEach { symbol ->
                assertFalse(
                    "${file.path} must not reference $symbol; AGS is interface-only",
                    text.contains(symbol)
                )
            }
        }
    }

    @Test
    fun `the player still owns the video-fit setting`() {
        val playerFit = mainSourceFile("feature/player/PlayerVideoFit.kt")
        val text = playerFit.readText()
        assertTrue(text.contains("resize_mode"))
        assertTrue(text.contains("os_player_settings"))
        assertTrue(text.contains("RESIZE_MODE_FIT"))
    }

    @Test
    fun `the AGS action wiring goes through the scanned factory, not inline in the activity`() {
        // The isolation scan only sees graphics/ and ui/ags/. If the Activity built AgsActions
        // inline, its lambda bodies could write player state while the scan stayed green. The
        // wiring therefore goes through the scanned `agsActions(...)` factory.
        val activity = mainSourceFile("MainActivity.kt").readText()
        assertFalse(
            "MainActivity must not construct AgsActions(...) inline; use the scanned agsActions(...) factory",
            activity.contains("AgsActions(")
        )
        assertTrue(
            "MainActivity must build the AGS action surface through the scanned agsActions(...) factory",
            activity.contains("agsActions(")
        )
    }

    private fun instanceFieldNames(type: Class<*>): Set<String> = type.declaredFields
        .filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) && !it.isSynthetic }
        .map { it.name }
        .toSet()

    private fun agsSources(): List<File> =
        listOf(
            mainSourceDir("graphics"),
            mainSourceDir("ui/ags")
        ).flatMap { dir -> dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() }

    private fun mainSourceDir(relative: String): File {
        val dir = mainSourceRoot().resolve(relative)
        assertTrue("missing source directory: ${dir.absolutePath}", dir.isDirectory)
        return dir
    }

    private fun mainSourceFile(relative: String): File {
        val file = mainSourceRoot().resolve(relative)
        assertTrue("missing source file: ${file.absolutePath}", file.isFile)
        return file
    }

    /** Locates `app/src/main/java/com/path/player` regardless of the test working directory. */
    private fun mainSourceRoot(): File {
        val relative = "app/src/main/java/com/path/player"
        var candidate: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (candidate != null) {
            val direct = File(candidate, relative)
            if (direct.isDirectory) return direct
            val local = File(candidate, "src/main/java/com/path/player")
            if (local.isDirectory) return local
            candidate = candidate.parentFile
        }
        throw AssertionError("could not locate $relative from ${System.getProperty("user.dir")}")
    }
}
