package com.path.player.ui.aurora2

import org.junit.Assert.assertTrue
import org.junit.Test

class AgsSettingsModelTest {

    @Test
    fun `the graphics section is discoverable in settings search`() {
        assertTrue(AuroraSettingsModel.matches("گرافیک", AuroraSettingsSection.GRAPHICS))
        assertTrue(AuroraSettingsModel.matches("ags", AuroraSettingsSection.GRAPHICS))
        assertTrue(AuroraSettingsModel.matches("vulkan", AuroraSettingsSection.GRAPHICS))
        assertTrue(AuroraSettingsModel.matches("پروفایل", AuroraSettingsSection.GRAPHICS))
    }

    @Test
    fun `the graphics section is visible with an empty query`() {
        assertTrue(AuroraSettingsSection.GRAPHICS in AuroraSettingsModel.visibleSections(""))
    }
}
