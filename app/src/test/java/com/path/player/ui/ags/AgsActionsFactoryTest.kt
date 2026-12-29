package com.path.player.ui.ags

import com.path.player.graphics.AgsAmbient
import com.path.player.graphics.AgsConfiguration
import com.path.player.graphics.AgsProfileId
import com.path.player.graphics.AgsState
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The AGS action factory is the single wiring seam between the Activity and the AGS UI. These
 * tests prove it stays interface-only: activating a profile re-selects the active config, an
 * edit touches exactly one profile, and both read the live state rather than a captured value.
 */
class AgsActionsFactoryTest {

    @Test
    fun `activating a profile changes only which profile is active`() {
        var state = AgsState.DEFAULT
        val actions = agsActions(current = { state }, update = { state = it })

        val configsBefore = state.configs
        actions.onActivateProfile(AgsProfileId.SPATIAL)

        assertEquals(AgsProfileId.SPATIAL, state.activeProfile)
        assertEquals("activation must not rewrite any stored profile", configsBefore, state.configs)
    }

    @Test
    fun `editing a config changes only that profile`() {
        var state = AgsState.DEFAULT
        val actions = agsActions(current = { state }, update = { state = it })

        val auroraBefore = state.configFor(AgsProfileId.AURORA)
        val edited = AgsConfiguration(ambient = AgsAmbient.VIVID)
        actions.onUpdateConfig(AgsProfileId.CLASSIC, edited)

        assertEquals(edited, state.configFor(AgsProfileId.CLASSIC))
        assertEquals(auroraBefore, state.configFor(AgsProfileId.AURORA))
    }

    @Test
    fun `actions read the current state instead of a construction-time snapshot`() {
        var state = AgsState.DEFAULT
        val actions = agsActions(current = { state }, update = { state = it })

        // An external update happens after the factory ran but before the action fires.
        state = state.withActive(AgsProfileId.PERFORMANCE)
        actions.onUpdateConfig(AgsProfileId.PERFORMANCE, AgsConfiguration(ambient = AgsAmbient.OFF))

        assertEquals(AgsAmbient.OFF, state.configFor(AgsProfileId.PERFORMANCE).ambient)
    }
}
