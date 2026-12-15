package com.path.player.os4

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OsExperienceModeTest {

    @Test
    fun `unknown storage value falls back to the default mode`() {
        assertEquals(OsExperienceMode.DEFAULT, OsExperienceMode.fromStorage(null))
        assertEquals(OsExperienceMode.DEFAULT, OsExperienceMode.fromStorage("nonsense"))
    }

    @Test
    fun `storage round-trips for every mode`() {
        OsExperienceMode.entries.forEach { mode ->
            assertEquals(mode, OsExperienceMode.fromStorage(mode.storageValue))
        }
    }

    @Test
    fun `simple mode hides advanced settings and studio tools`() {
        assertFalse(OsExperiencePolicy.showsAdvancedSettings(OsExperienceMode.SIMPLE))
        assertFalse(OsExperiencePolicy.showsStudioTools(OsExperienceMode.SIMPLE))
        assertFalse(OsExperiencePolicy.showsDiagnostics(OsExperienceMode.SIMPLE))
    }

    @Test
    fun `professional mode reveals diagnostics`() {
        assertTrue(OsExperiencePolicy.showsAdvancedSettings(OsExperienceMode.PROFESSIONAL))
        assertTrue(OsExperiencePolicy.showsStudioTools(OsExperienceMode.PROFESSIONAL))
        assertTrue(OsExperiencePolicy.showsDiagnostics(OsExperienceMode.PROFESSIONAL))
    }

    @Test
    fun `runnable features are always exposed but unavailable ones need professional`() {
        assertTrue(OsExperiencePolicy.exposesFeature(OsExperienceMode.SIMPLE, OsFeatureStatus.IMPLEMENTED))
        assertTrue(OsExperiencePolicy.exposesFeature(OsExperienceMode.SIMPLE, OsFeatureStatus.PARTIAL))
        assertFalse(OsExperiencePolicy.exposesFeature(OsExperienceMode.SIMPLE, OsFeatureStatus.UNAVAILABLE))
        assertTrue(OsExperiencePolicy.exposesFeature(OsExperienceMode.PROFESSIONAL, OsFeatureStatus.UNAVAILABLE))
    }
}
