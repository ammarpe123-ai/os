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
