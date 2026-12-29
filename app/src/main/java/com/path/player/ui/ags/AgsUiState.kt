package com.path.player.ui.ags

import com.path.player.graphics.AgsConfiguration
import com.path.player.graphics.AgsProfileId
import com.path.player.graphics.AgsState
import com.path.player.os4.OsExperienceMode

/**
 * Everything the AGS surface renders. It carries interface configuration only: there is no
 * player state here, so no AGS screen can read or write video fit.
 */
internal data class AgsUiState(
    val ags: AgsState,
    val experienceMode: OsExperienceMode = OsExperienceMode.DEFAULT
) {
    val activeProfile: AgsProfileId get() = ags.activeProfile
    val activeConfig: AgsConfiguration get() = ags.active
}

internal data class AgsActions(
    val onActivateProfile: (AgsProfileId) -> Unit,
    val onUpdateConfig: (AgsProfileId, AgsConfiguration) -> Unit
)

/**
 * Builds the AGS action surface from a current-state reader and a state writer.
 *
 * Kept inside the AGS module (which `AgsIsolationTest` scans for player/video symbols) so the
 * one wiring seam cannot reference a player or video API: activating a profile only changes
 * which stored configuration is active, and editing one configuration only changes that
 * profile. Neither path writes a player preference.
 */
internal fun agsActions(
    current: () -> AgsState,
    update: (AgsState) -> Unit
): AgsActions = AgsActions(
    onActivateProfile = { profile -> update(current().withActive(profile)) },
    onUpdateConfig = { profile, config -> update(current().withConfig(profile, config)) }
)
