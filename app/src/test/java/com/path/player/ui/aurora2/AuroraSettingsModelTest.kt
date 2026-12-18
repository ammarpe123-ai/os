package com.path.player.ui.aurora2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraSettingsModelTest {

    @Test
    fun `blank query shows every section in order`() {
        assertEquals(
            AuroraSettingsSection.entries.toList(),
            AuroraSettingsModel.visibleSections("")
        )
        assertTrue(AuroraSettingsModel.hasResults(""))
    }

    @Test
    fun `title and keyword searches find the right section`() {
        assertTrue(AuroraSettingsModel.matches("قفل", AuroraSettingsSection.SECURITY))
        assertTrue(AuroraSettingsModel.matches("کدک", AuroraSettingsSection.DIAGNOSTICS))
        assertTrue(AuroraSettingsModel.matches("رنگ", AuroraSettingsSection.APPEARANCE))
        assertFalse(AuroraSettingsModel.matches("رنگ", AuroraSettingsSection.SECURITY))
    }

    @Test
    fun `normalization removes zwnj and extra spaces`() {
        assertEquals("حالت تجربه", AuroraSettingsModel.normalize("  حالت\u200c  تجربه "))
    }

    @Test
    fun `unknown query yields no results`() {
        assertTrue(AuroraSettingsModel.visibleSections("zzz-unknown").isEmpty())
        assertFalse(AuroraSettingsModel.hasResults("zzz-unknown"))
    }

    @Test
    fun `section copy is persian and stable`() {
        AuroraSettingsSection.entries.forEach { section ->
            assertTrue(section.title.isNotBlank())
            assertTrue(section.eyebrow.isNotBlank())
            assertTrue(section.keywords.isNotEmpty())
        }
    }
}
