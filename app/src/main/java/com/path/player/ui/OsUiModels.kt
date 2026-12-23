package com.path.player.ui

import android.net.Uri
import com.path.player.AudioStudioBand
import com.path.player.AudioStudioSettings
import com.path.player.MediaPreflightReport
import com.path.player.PlaybackRecoveryEvent
import com.path.player.SubtitleAppearance
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.feature.library.LocalPlaylist
import com.path.player.feature.player.PlaybackUiState
import com.path.player.feature.player.PlayerOrientationMode
import com.path.player.feature.player.TrackOption
import com.path.player.library.LibraryVideo
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.SubtitleSourceDescriptor

/** Everything the library surfaces need to render a truthful state. */
internal data class LibraryUiState(
    val videos: List<LibraryVideo>,
    val history: List<MediaLibraryEntry>,
    val favorites: Set<String>,
    val playlists: List<LocalPlaylist>,
    val selectedPlaylistId: String?,
    val playlistError: String?,
    val deviceAccessGranted: Boolean,
    val deviceScanCompleted: Boolean,
    val isDeviceScanning: Boolean,
    val isDeviceIndexLoading: Boolean,
    val deviceErrorMessage: String?,
    val folderSelected: Boolean,
    val folderUri: Uri?,
    val folderVideos: List<LibraryVideo>,
    val isFolderScanning: Boolean,
    val folderErrorMessage: String?,
    val storageStatus: String?,
    /** True when a corrupt history payload was quarantined and can be recovered manually. */
    val historyRecoveryAvailable: Boolean = false
) {
    val favoriteVideos: List<LibraryVideo>
        get() = videos.filter { it.uri in favorites }
}

/** Everything the player surface needs. Playback itself stays in the MediaSessionService. */
internal data class PlayerUiState(
    val mediaUri: Uri?,
    val displayName: String,
    val playback: PlaybackUiState,
    val speed: Float,
    val error: String?,
    val errorCode: Int?,
    val recoveryAttempts: Int,
    val recoveryEvents: List<PlaybackRecoveryEvent>,
    val subtitleUri: Uri?,
    val subtitleSource: SubtitleSourceDescriptor?,
    val subtitleAppearance: SubtitleAppearance,
    val subtitleOffsetMs: Int,
    val isApplyingSubtitleOffset: Boolean,
    val isValidatingSubtitle: Boolean,
    val isFullscreen: Boolean,
    val controlsLocked: Boolean,
    val resizeMode: Int,
    val orientationMode: PlayerOrientationMode,
    val audioTracks: List<TrackOption>,
    val subtitleTracks: List<TrackOption>,
    val videoFormat: androidx.media3.common.Format?,
    val audioFormat: androidx.media3.common.Format?,
    val preflightReport: MediaPreflightReport?,
    val preflightLoading: Boolean,
    val preflightError: String?,
    val audioStudioSettings: AudioStudioSettings,
    val audioStudioBands: List<AudioStudioBand>,
    val equalizerAvailable: Boolean,
    val bassBoostAvailable: Boolean,
    val loudnessAvailable: Boolean,
    val sourceDescription: String,
    val seekFeedback: String?,
    val queueSize: Int,
    val queueIndex: Int,
    val repeatMode: Int = androidx.media3.common.Player.REPEAT_MODE_OFF,
    val shuffleEnabled: Boolean = false,
    val queueLimitNotice: Boolean = false,
    val playbackProfile: com.path.player.feature.player.PlaybackProfile =
        com.path.player.feature.player.PlaybackProfile.MOVIE,
    val seekStepMs: Long = 10_000L,
    val sleepTimerLabel: String? = null,
    val sleepTimerOption: com.path.player.feature.player.SleepTimerOption? = null,
    val controlScale: com.path.player.feature.player.OsPlayerControlScale =
        com.path.player.feature.player.OsPlayerControlScale.STANDARD,
    val gestureMode: com.path.player.feature.player.OsGestureMode =
        com.path.player.feature.player.OsGestureMode.ALL,
    val oneHandMode: Boolean = false,
    val autoHideControls: Boolean = true,
    val autoHideDelayMs: Long =
        com.path.player.feature.player.PlayerControlsVisibility.DEFAULT_AUTO_HIDE_DELAY_MS,
    val keepScreenOn: Boolean = true,
    /** Vault playback is never eligible for PiP because the window bypasses the lock gate. */
    val pipAvailable: Boolean = true,
    val smartTimeline: com.path.player.feature.player.SmartTimeline =
        com.path.player.feature.player.SmartTimeline(0L),
    val dialogueCues: List<SubtitleCue> = emptyList(),
    /** Connected output routes reported by AudioManager; read-only by platform design. */
    val audioRoute: com.path.player.feature.player.AudioRouteSnapshot =
        com.path.player.feature.player.AudioRouteSnapshot.UNKNOWN
) {
    val hasMedia: Boolean get() = mediaUri != null
    val supportsTimingOffset: Boolean get() = subtitleSource?.supportsTimingOffset == true

    /**
     * True only when the player reported an audio track and no video track. Both being null
     * (still loading) is never treated as audio-only, so the video surface never flashes into
     * an audio stage during a normal video start.
     */
    val isAudioOnly: Boolean get() = hasMedia && audioFormat != null && videoFormat == null
}
