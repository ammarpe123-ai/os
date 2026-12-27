package com.path.player.ui.ags

import com.path.player.graphics.AgsConfiguration
import com.path.player.graphics.AgsProfileId
import com.path.player.graphics.AgsState
import com.path.player.graphics.AgsVideoFit
import com.path.player.os4.OsExperienceMode

/**
 * Everything the AGS surface renders. [liveResizeMode] is the player's real current resize
 * mode, so the video-fit control reflects the truth even when the fit was changed elsewhere.
 */
internal data class AgsUiState(
    val ags: AgsState,
    val liveResizeMode: Int,
    val experienceMode: OsExperienceMode = OsExperienceMode.DEFAULT
) {
    val activeProfile: AgsProfileId get() = ags.activeProfile
    val activeConfig: AgsConfiguration get() = ags.active
    val liveVideoFit: AgsVideoFit get() = AgsVideoFit.fromResizeMode(liveResizeMode)
}

internal data class AgsActions(
    val onActivateProfile: (AgsProfileId) -> Unit,
    val onUpdateConfig: (AgsProfileId, AgsConfiguration) -> Unit,
    /** Applies a fit immediately to the live player and records it on the active profile. */
    val onApplyVideoFit: (AgsVideoFit) -> Unit
)
