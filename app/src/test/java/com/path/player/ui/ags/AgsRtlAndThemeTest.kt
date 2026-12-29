package com.path.player.ui.ags

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RTL and theme safety for the AGS surface, plus a guard that the chosen profile is actually
 * applied to the theme (a profile that never reaches `OsTheme` would be a dead control).
 *
 * Source-level assertions, because the failure mode is a layout/colour decision that compiles
 * and looks correct in one direction only.
 */
class AgsRtlAndThemeTest {

    @Test
    fun `AGS layout uses direction-aware padding only`() {
        agsUiSources().forEach { file ->
            val text = file.readText()
            listOf("padding(left", "padding(right", "absolutePadding(").forEach { symbol ->
                assertTrue(
                    "${file.name} uses LTR-only padding ($symbol); use start/end",
                    !text.contains(symbol)
                )
            }
            assertTrue(
                "${file.name} must not force a layout direction",
                !text.contains("LayoutDirection.Ltr") && !text.contains("LayoutDirection.Rtl")
            )
        }
    }

    @Test
    fun `AGS colours come from the theme, not raw literals`() {
        agsUiSources().forEach { file ->
            assertTrue(
                "${file.name} hardcodes a colour; use OsPalette/LocalOsColors",
                !file.readText().contains("Color(0x")
            )
        }
    }

    @Test
    fun `technical values are bidi-isolated for the RTL layout`() {
        assertTrue(
            "AGS must isolate LTR technical values",
            agsScreenSource().readText().contains("OsBidiText.isolateLtr")
        )
    }

    @Test
    fun `the active profile reaches the theme`() {
        val activity = mainSourceRoot().resolve("MainActivity.kt")
        assertTrue(activity.isFile)
        assertTrue(
            "MainActivity must apply the active AGS config to OsTheme",
            activity.readText().contains("graphics = AgsTuning.toGraphicsTuning(agsState.active)")
        )
    }

    @Test
    fun `the AGS screen states that it does not change the video`() {
        assertTrue(
            "the overview must tell the user AGS is interface-only",
            agsScreenSource().readText().contains("AGS فقط ظاهر رابط را تغییر می\u200cدهد")
        )
    }

    private fun agsUiSources(): List<File> =
        mainSourceRoot().resolve("ui/ags")
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .toList()

    private fun agsScreenSource(): File = mainSourceRoot().resolve("ui/ags/AgsScreen.kt")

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
        throw AssertionError("could not locate $relative from " + System.getProperty("user.dir"))
    }
}
