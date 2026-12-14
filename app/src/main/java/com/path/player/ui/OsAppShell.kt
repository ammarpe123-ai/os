package com.path.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.path.player.AudioStudioSettings
import com.path.player.SubtitleAppearance
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.designsystem.OsPalette
import com.path.player.feature.library.LocalPlaylist
import com.path.player.feature.player.PlayerOrientationMode
import com.path.player.feature.player.TrackOption
import com.path.player.library.LibraryVideo
import com.path.player.ui.studio.StudioActions
import com.path.player.ui.studio.StudioScreen

internal data class PlayerActions(
    val onBack: () -> Unit,
    val onTogglePlay: () -> Unit,
    val onSeek: (Long) -> Unit,
    val onSeekBy: (Long) -> Unit,
    val onSpeed: (Float) -> Unit,
    val onSelectAudio: (TrackOption) -> Unit,
    val onSelectSubtitle: (TrackOption) -> Unit,
    val onDisableSubtitles: () -> Unit,
    val onResetTracks: () -> Unit,
    val onPickSubtitle: () -> Unit,
    val onApplySubtitleOffset: () -> Unit,
    val onSubtitleOffsetChange: (Int) -> Unit,
    val onSubtitleAppearance: (SubtitleAppearance) -> Unit,
    val onAudioStudio: (AudioStudioSettings) -> Unit,
    val onToggleFullscreen: () -> Unit,
    val onToggleLock: () -> Unit,
    val onResize: (Int) -> Unit,
    val onOrientation: (PlayerOrientationMode) -> Unit,
    val onRetry: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onToggleFavorite: () -> Unit,
    val onAddToPlaylist: () -> Unit,
    val onSeekGesture: (String) -> Unit,
    val onPictureInPicture: () -> Unit
)

internal data class LibraryActions(
    val onChooseVideo: () -> Unit,
    val onPlay: (LibraryVideo) -> Unit,
    val onPlayQueue: (List<LibraryVideo>) -> Unit,
    val onResume: (MediaLibraryEntry) -> Unit,
    val onToggleFavorite: (String) -> Unit,
    val onAddToPlaylist: (LibraryVideo) -> Unit,
    val onAddVideosToPlaylist: (String, List<String>) -> Unit,
    val onRemoveHistory: (String) -> Unit,
    val onClearHistory: () -> Unit,
    val onScanDevice: () -> Unit,
    val onChooseFolder: () -> Unit,
    val onRescanFolder: () -> Unit,
    val onClearFolder: () -> Unit,
    val onOpenHistory: () -> Unit,
    val onCreatePlaylist: (String) -> Unit,
    val onSelectPlaylist: (String?) -> Unit,
    val onRenamePlaylist: (String, String) -> Unit,
    val onDeletePlaylist: (String) -> Unit,
    val onRemoveFromPlaylist: (String, String) -> Unit,
    val onMovePlaylist: (String, Int, Int) -> Unit,
    val onOpenPlayer: () -> Unit,
    val onClosePlayer: () -> Unit,
    val onCloseHistory: () -> Unit,
    val onDownloadSubtitle: (String, ByteArray) -> Unit,
    val onSaveTranslatedSubtitle: (String, ByteArray) -> Unit,
    val onSaveTranscript: (String, ByteArray) -> Unit
)

@Composable
internal fun OsAppShell(
    state: LibraryUiState,
    playerUi: PlayerUiState,
    player: Player?,
    isPlayerOpen: Boolean,
    showHistory: Boolean,
    selectedDestination: OsMainDestination,
    onSelectDestination: (OsMainDestination) -> Unit,
    libraryActions: LibraryActions,
    playerActions: PlayerActions,
    studioActions: StudioActions,
    isInPictureInPicture: Boolean = false,
    modifier: Modifier = Modifier
) {
    val showBottomBar = !playerUi.isFullscreen && !isPlayerOpen && !showHistory && !isInPictureInPicture
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        bottomBar = {
            if (showBottomBar) {
                OsBottomNavigationBar(
                    selected = selectedDestination,
                    onSelect = onSelectDestination
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(OsPalette.backgroundGlow, OsPalette.background, OsPalette.background)
                    )
                )
                .padding(innerPadding)
        ) {
            when {
                isPlayerOpen && player != null -> PlayerScreen(
                    player = player,
                    ui = playerUi,
                    isFavorite = playerUi.mediaUri?.toString()?.let { it in state.favorites } == true,
                    onBack = playerActions.onBack,
                    onTogglePlay = playerActions.onTogglePlay,
                    onSeek = playerActions.onSeek,
                    onSeekBy = playerActions.onSeekBy,
                    onSpeed = playerActions.onSpeed,
                    onSelectAudio = playerActions.onSelectAudio,
                    onSelectSubtitle = playerActions.onSelectSubtitle,
                    onDisableSubtitles = playerActions.onDisableSubtitles,
                    onResetTracks = playerActions.onResetTracks,
                    onPickSubtitle = playerActions.onPickSubtitle,
                    onApplySubtitleOffset = playerActions.onApplySubtitleOffset,
                    onSubtitleOffsetChange = playerActions.onSubtitleOffsetChange,
                    onSubtitleAppearance = playerActions.onSubtitleAppearance,
                    onAudioStudio = playerActions.onAudioStudio,
                    onToggleFullscreen = playerActions.onToggleFullscreen,
                    onToggleLock = playerActions.onToggleLock,
                    onResize = playerActions.onResize,
                    onOrientation = playerActions.onOrientation,
                    onRetry = playerActions.onRetry,
                    onNext = playerActions.onNext,
                    onPrevious = playerActions.onPrevious,
                    onToggleFavorite = playerActions.onToggleFavorite,
                    onAddToPlaylist = playerActions.onAddToPlaylist,
                    onSeekGesture = playerActions.onSeekGesture,
                    onPictureInPicture = playerActions.onPictureInPicture,
                    pipMode = isInPictureInPicture
                )

                showHistory -> HistoryScreen(
                    history = state.history,
                    videos = state.videos,
                    onResume = libraryActions.onResume,
                    onRemove = libraryActions.onRemoveHistory,
                    onClear = libraryActions.onClearHistory,
                    onBack = libraryActions.onCloseHistory
                )

                else -> when (selectedDestination) {
                    OsMainDestination.HOME -> HomeScreen(
                        state = state,
                        player = playerUi,
                        onOpenDestination = onSelectDestination,
                        onChooseVideo = libraryActions.onChooseVideo,
                        onOpenPlayer = libraryActions.onOpenPlayer,
                        onOpenHistory = libraryActions.onOpenHistory,
                        onTogglePlay = playerActions.onTogglePlay,
                        onResume = libraryActions.onResume,
                        onPlay = libraryActions.onPlay,
                        onScanDevice = libraryActions.onScanDevice,
                        onChooseFolder = libraryActions.onChooseFolder,
                        onToggleFavorite = libraryActions.onToggleFavorite,
                        onAddToPlaylist = libraryActions.onAddToPlaylist,
                        onRemoveHistory = libraryActions.onRemoveHistory,
                        onClearHistory = libraryActions.onClearHistory
                    )

                    OsMainDestination.STUDIO -> StudioScreen(
                        state = state,
                        playerUi = playerUi,
                        actions = studioActions
                    )

                    OsMainDestination.LIBRARY -> LibraryScreen(
                        state = state,
                        onPlay = libraryActions.onPlay,
                        onToggleFavorite = libraryActions.onToggleFavorite,
                        onAddToPlaylist = libraryActions.onAddToPlaylist,
                        onScanDevice = libraryActions.onScanDevice,
                        onChooseFolder = libraryActions.onChooseFolder,
                        onRescanFolder = libraryActions.onRescanFolder,
                        onClearFolder = libraryActions.onClearFolder,
                        onOpenFolders = { onSelectDestination(OsMainDestination.FOLDERS) }
                    )

                    OsMainDestination.FOLDERS -> FoldersScreen(
                        state = state,
                        onScanDevice = libraryActions.onScanDevice,
                        onChooseFolder = libraryActions.onChooseFolder,
                        onRescanFolder = libraryActions.onRescanFolder,
                        onClearFolder = libraryActions.onClearFolder,
                        onPlay = libraryActions.onPlay,
                        onToggleFavorite = libraryActions.onToggleFavorite,
                        onAddToPlaylist = libraryActions.onAddToPlaylist
                    )

                    OsMainDestination.PLAYLISTS -> PlaylistsScreen(
                        state = state,
                        onSelectPlaylist = libraryActions.onSelectPlaylist,
                        onCreatePlaylist = libraryActions.onCreatePlaylist,
                        onRenamePlaylist = libraryActions.onRenamePlaylist,
                        onDeletePlaylist = libraryActions.onDeletePlaylist,
                        onAddVideos = libraryActions.onAddVideosToPlaylist,
                        onRemoveVideo = libraryActions.onRemoveFromPlaylist,
                        onMoveVideo = libraryActions.onMovePlaylist,
                        onPlay = libraryActions.onPlay,
                        onPlayQueue = libraryActions.onPlayQueue
                    )

                    OsMainDestination.SETTINGS -> SettingsScreen(
                        state = state,
                        player = playerUi,
                        onSubtitleAppearance = playerActions.onSubtitleAppearance,
                        onOrientation = playerActions.onOrientation,
                        onScanDevice = libraryActions.onScanDevice,
                        onChooseFolder = libraryActions.onChooseFolder,
                        onRescanFolder = libraryActions.onRescanFolder,
                        onClearFolder = libraryActions.onClearFolder,
                        onOpenHistory = libraryActions.onOpenHistory,
                        onDownloadSubtitle = libraryActions.onDownloadSubtitle,
                        onSaveTranslatedSubtitle = libraryActions.onSaveTranslatedSubtitle,
                        onSaveTranscript = libraryActions.onSaveTranscript
                    )
                }
            }
        }
    }
}

@Composable
internal fun AddToPlaylistDialog(
    video: LibraryVideo,
    playlists: List<LocalPlaylist>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("افزودن به فهرست پخش") },
        text = {
            androidx.compose.foundation.layout.Column(
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    video.displayName,
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2
                )
                if (playlists.isEmpty()) {
                    Text(
                        "هنوز فهرستی نساخته‌ای. از بخش «فهرست‌ها» یکی بساز.",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    playlists.forEach { playlist ->
                        TextButton(
                            onClick = { onSelect(playlist.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "${playlist.name} (${playlist.videoUris.size})",
                                color = OsPalette.textPrimary,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}
