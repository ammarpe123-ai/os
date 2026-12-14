package com.path.player.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakePreferenceStore : OsPreferenceStore {
    val strings = mutableMapOf<String, String>()
    val booleans = mutableMapOf<String, Boolean>()

    override fun getString(key: String, defaultValue: String?): String? = strings[key] ?: defaultValue
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = booleans[key] ?: defaultValue
    override fun putString(key: String, value: String) {
        strings[key] = value
    }

    override fun putBoolean(key: String, value: Boolean) {
        booleans[key] = value
    }
}

class OsAppearanceTest {
    @Test
    fun `defaults are system theme, violet accent and comfortable density`() {
        val appearance = OsAppearanceStore(FakePreferenceStore()).load()

        assertEquals(OsAppearance.DEFAULT, appearance)
        assertEquals(OsThemeMode.SYSTEM, appearance.themeMode)
        assertEquals(OsAccent.VIOLET, appearance.accent)
        assertEquals(OsDensity.COMFORTABLE, appearance.density)
        assertEquals(OsLibraryView.GRID, appearance.libraryView)
        assertFalse(appearance.reducedMotion)
        assertFalse(appearance.showHiddenFolders)
    }

    @Test
    fun `save and load round-trips every preference`() {
        val store = FakePreferenceStore()
        val appearanceStore = OsAppearanceStore(store)
        val appearance = OsAppearance(
            themeMode = OsThemeMode.LIGHT,
            accent = OsAccent.MINT,
            density = OsDensity.SPACIOUS,
            libraryView = OsLibraryView.LIST,
            reducedMotion = true,
            showHiddenFolders = true
        )

        appearanceStore.save(appearance)

        assertEquals(appearance, appearanceStore.load())
        assertEquals("light", store.strings[OsAppearanceStore.KEY_THEME_MODE])
        assertEquals("mint", store.strings[OsAppearanceStore.KEY_ACCENT])
        assertEquals("spacious", store.strings[OsAppearanceStore.KEY_DENSITY])
        assertEquals("list", store.strings[OsAppearanceStore.KEY_LIBRARY_VIEW])
        assertEquals(true, store.booleans[OsAppearanceStore.KEY_REDUCED_MOTION])
        assertEquals(true, store.booleans[OsAppearanceStore.KEY_HIDDEN_FOLDERS])
    }

    @Test
    fun `unknown stored values fall back to defaults`() {
        val store = FakePreferenceStore()
        store.strings[OsAppearanceStore.KEY_THEME_MODE] = "neon"
        store.strings[OsAppearanceStore.KEY_ACCENT] = "magenta"
        store.strings[OsAppearanceStore.KEY_DENSITY] = "dense"
        store.strings[OsAppearanceStore.KEY_LIBRARY_VIEW] = "carousel"

        val appearance = OsAppearanceStore(store).load()

        assertEquals(OsThemeMode.SYSTEM, appearance.themeMode)
        assertEquals(OsAccent.VIOLET, appearance.accent)
        assertEquals(OsDensity.COMFORTABLE, appearance.density)
        assertEquals(OsLibraryView.GRID, appearance.libraryView)
    }

    @Test
    fun `null stored values fall back to defaults`() {
        assertEquals(OsThemeMode.SYSTEM, OsThemeMode.fromStorage(null))
        assertEquals(OsAccent.VIOLET, OsAccent.fromStorage(null))
        assertEquals(OsDensity.COMFORTABLE, OsDensity.fromStorage(null))
        assertEquals(OsLibraryView.GRID, OsLibraryView.fromStorage(null))
    }

    @Test
    fun `light and dark palettes expose distinct surface roles`() {
        val dark = osColors(isDark = true, accent = OsAccent.VIOLET)
        val light = osColors(isDark = false, accent = OsAccent.VIOLET)

        assertTrue(dark.isDark)
        assertFalse(light.isDark)
        assertFalse(dark.background == light.background)
        assertFalse(dark.textPrimary == light.textPrimary)
    }

    @Test
    fun `every accent produces a different primary role in both modes`() {
        val darkAccents = OsAccent.entries.map { osColors(isDark = true, accent = it).accent }
        val lightAccents = OsAccent.entries.map { osColors(isDark = false, accent = it).accent }

        assertEquals(OsAccent.entries.size, darkAccents.toSet().size)
        assertEquals(OsAccent.entries.size, lightAccents.toSet().size)
    }
}
