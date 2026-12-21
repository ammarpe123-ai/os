package com.path.player.ui.aurora2

import com.path.player.os4.OsExperienceMode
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

    @Test
    fun `advanced group is available but collapsed by default`() {
        val disclosure = AuroraSettingsModel.disclosure(OsExperienceMode.ADVANCED, "", advancedExpanded = false)

        assertTrue(disclosure.showAdvancedGroup)
        assertFalse(disclosure.advancedExpanded)
        assertFalse(disclosure.showSimpleRemedy)
    }

    @Test
    fun `an advanced search opens the advanced group`() {
        val disclosure = AuroraSettingsModel.disclosure(OsExperienceMode.ADVANCED, "کدک", advancedExpanded = false)

        assertTrue(disclosure.showAdvancedGroup)
        assertTrue(disclosure.advancedExpanded)
    }

    @Test
    fun `an everyday search keeps the advanced group closed`() {
        val disclosure = AuroraSettingsModel.disclosure(OsExperienceMode.ADVANCED, "رنگ", advancedExpanded = false)

        assertFalse(disclosure.advancedExpanded)
    }

    @Test
    fun `simple mode hides the group and explains the remedy`() {
        val disclosure = AuroraSettingsModel.disclosure(OsExperienceMode.SIMPLE, "", advancedExpanded = true)

        assertFalse(disclosure.showAdvancedGroup)
        assertFalse(disclosure.advancedExpanded)
        assertTrue(disclosure.showSimpleRemedy)
    }

    @Test
    fun `simple mode only explains the remedy when the search is about advanced content`() {
        assertTrue(
            AuroraSettingsModel.disclosure(OsExperienceMode.SIMPLE, "تشخیص", advancedExpanded = false).showSimpleRemedy
        )
        assertFalse(
            AuroraSettingsModel.disclosure(OsExperienceMode.SIMPLE, "رنگ", advancedExpanded = false).showSimpleRemedy
        )
    }

    @Test
    fun `professional mode exposes the advanced group`() {
        assertTrue(
            AuroraSettingsModel.disclosure(OsExperienceMode.PROFESSIONAL, "", advancedExpanded = false).showAdvancedGroup
        )
    }
}
