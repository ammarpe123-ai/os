package com.path.player.ui

import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.path.player.sync.RemoteCommandApplication
import com.path.player.sync.RemotePlaybackController
import com.path.player.sync.UnavailableRemoteController
import com.path.player.AudioStudioSettings
import com.path.player.SubtitleAppearance
import com.path.player.core.model.MediaIdentity
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.designsystem.OsAppearance
import com.path.player.designsystem.OsKeyboardShortcuts
import com.path.player.designsystem.OsShortcutContext
import com.path.player.designsystem.OsShortcutInput
import com.path.player.designsystem.OsShortcutIntent
import com.path.player.designsystem.OsAmbientBackground
import com.path.player.designsystem.OsContentFrame
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsNumbers
import com.path.player.feature.library.LocalPlaylist
import com.path.player.feature.player.PlayerOrientationMode
import com.path.player.feature.player.TrackOption
import com.path.player.library.LibraryVideo
import com.path.player.os4.OsExperienceMode
import com.path.player.security.lock.AppLockSettings
import com.path.player.ui.components.Aurora3Dialog
import com.path.player.ui.components.OsSelectableRow
import com.path.player.ui.studio.StudioActions
import com.path.player.ui.studio.StudioScreen
import com.path.player.ui.ags.AgsActions
import com.path.player.ui.ags.AgsScreen
import com.path.player.ui.ags.AgsUiState
import com.path.player.ui.aurora2.AuroraNavLayout
import com.path.player.ui.aurora2.AuroraNavigationModel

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
    val onVolume: (Float) -> Unit,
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
    val onPictureInPicture: () -> Unit,
    val onSleepTimer: (com.path.player.feature.player.SleepTimerOption?) -> Unit,
    val onProfile: (com.path.player.feature.player.PlaybackProfile) -> Unit,
    val onRepeatMode: (Int) -> Unit,
    val onShuffle: (Boolean) -> Unit
)

/** Persisted personalization that the Home and Settings screens read. */
internal data class OsPersonalizationState(
    val playerBehavior: com.path.player.feature.player.PlayerBehaviorPreferences,
    val playbackProfile: com.path.player.feature.player.PlaybackProfile,
    val onboardingCompleted: Boolean
)

internal data class OsPersonalizationActions(
    val onPlayerBehaviorChange: (com.path.player.feature.player.PlayerBehaviorPreferences) -> Unit,
    val onProfileChange: (com.path.player.feature.player.PlaybackProfile) -> Unit,
    val onDismissOnboarding: () -> Unit,
    val onResetOnboarding: () -> Unit
)

internal data class LibraryActions(
    val onChooseVideo: () -> Unit,
    val onPlay: (LibraryVideo) -> Unit,
    val onPlayQueue: (List<LibraryVideo>) -> Unit,
    val onResume: (MediaLibraryEntry) -> Unit,
    val onToggleFavorite: (String) -> Unit,
    val onSetFavorite: (Set<String>, Boolean) -> Unit,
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
    val onOpenIntelligence: () -> Unit,
    val onCloseIntelligence: () -> Unit,
    val onOpenAgs: () -> Unit,
    val onCloseAgs: () -> Unit,
    val onPlayAt: (String, Long) -> Unit,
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
    appearance: OsAppearance,
    onSelectDestination: (OsMainDestination) -> Unit,
    onAppearanceChange: (OsAppearance) -> Unit,
    libraryActions: LibraryActions,
    playerActions: PlayerActions,
    studioActions: StudioActions,
    personalization: OsPersonalizationState,
    personalizationActions: OsPersonalizationActions,
    modifier: Modifier = Modifier,
    isInPictureInPicture: Boolean = false,
    experienceMode: OsExperienceMode = OsExperienceMode.DEFAULT,
    appLock: AppLockSettings = AppLockSettings.DEFAULT,
    onAppLockChange: (AppLockSettings) -> Unit = {},
    onVideoSizeChanged: (androidx.media3.common.VideoSize) -> Unit = {},
    showIntelligence: Boolean = false,
    intelligenceTranscripts: Map<String, com.path.player.studio.VideoTranscript> = emptyMap(),
    intelligenceLoading: Boolean = false,
    showAgs: Boolean = false,
    agsUi: AgsUiState? = null,
    agsActions: AgsActions? = null
) {
    var moreOpen by remember { mutableStateOf(false) }
    val effectiveDestination = OsNavigationModel.effectiveDestination(selectedDestination, experienceMode)
    val showChrome = !playerUi.isFullscreen && !isPlayerOpen && !showHistory && !showIntelligence &&
        !showAgs && !isInPictureInPicture
    BackHandler(enabled = moreOpen) { moreOpen = false }

    // AGS is a first-class full-window area: it paints edge-to-edge like the player, consumes its
    // own insets, and replaces the whole chrome (nav bar included) while open.
    if (showAgs && agsUi != null && agsActions != null) {
        OsAmbientBackground(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            OsContentFrame {
                AgsScreen(state = agsUi, actions = agsActions, onBack = libraryActions.onCloseAgs)
            }
        }
        return
    }

    // Key events only reach a handler while something in its subtree owns focus, and the shell has
    // no focusable root of its own. Focusing the shell root once (and again whenever a full-screen
    // surface closes) is what makes "/" and Esc reachable; a focused text field still wins because
    // this listens in the bubble phase.
    val shellFocus = remember { FocusRequester() }
    LaunchedEffect(showChrome) {
        if (showChrome) runCatching { shellFocus.requestFocus() }
    }
    // Shell keyboard bindings. This listens in the *bubble* phase, so a focused text field
    // consumes a typed character first: "/" inside the Settings search box can never navigate.
    // The player owns its own preview handler and consumes Space/F/Esc before this point.
    val shellKeyModifier = modifier
        .focusRequester(shellFocus)
        .focusable()
        .onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown || event.nativeKeyEvent.repeatCount > 0) {
            return@onKeyEvent false
        }
        val input = when (event.key) {
            Key.Slash -> OsShortcutInput.SLASH
            Key.Escape -> OsShortcutInput.ESCAPE
            else -> null
        } ?: return@onKeyEvent false
        val context = OsShortcutContext(
            playerOpen = isPlayerOpen || isInPictureInPicture,
            inPictureInPicture = isInPictureInPicture,
            searchOpen = showIntelligence,
            historyOpen = showHistory,
            moreSheetOpen = moreOpen,
            hasMedia = playerUi.mediaUri != null
        )
        when (OsKeyboardShortcuts.intent(input, context)) {
            OsShortcutIntent.OPEN_SEARCH -> {
                libraryActions.onOpenIntelligence()
                true
            }

            OsShortcutIntent.CLOSE_SURFACE -> {
                when {
                    showIntelligence -> libraryActions.onCloseIntelligence()
                    showHistory -> libraryActions.onCloseHistory()
                    moreOpen -> moreOpen = false
                }
                true
            }

            else -> false
        }
    }

    BoxWithConstraints(modifier = shellKeyModifier.fillMaxSize()) {
        val expanded = AuroraNavigationModel.layoutFor(maxWidth.value.toInt()) == AuroraNavLayout.RAIL
        if (!showChrome) {
            // The player paints edge-to-edge and applies its own insets; every other
            // destination here (history) must stay clear of the system bars on API 35+,
            // where apps are edge-to-edge by default.
            val insetModifier =
                if (isPlayerOpen || isInPictureInPicture) Modifier
                else Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
            OsAmbientBackground(modifier = Modifier.fillMaxSize().then(insetModifier)) {
                OsDestinationContent(
                    state = state,
                    playerUi = playerUi,
                    player = player,
                    isPlayerOpen = isPlayerOpen,
                    showHistory = showHistory,
                    showIntelligence = showIntelligence,
                    intelligenceTranscripts = intelligenceTranscripts,
                    intelligenceLoading = intelligenceLoading,
                    selectedDestination = effectiveDestination,
                    appearance = appearance,
                    onSelectDestination = onSelectDestination,
                    onAppearanceChange = onAppearanceChange,
                    libraryActions = libraryActions,
                    playerActions = playerActions,
                    studioActions = studioActions,
                    personalization = personalization,
                    personalizationActions = personalizationActions,
                    isInPictureInPicture = isInPictureInPicture,
                    appLock = appLock,
                    onAppLockChange = onAppLockChange,
                    experienceMode = experienceMode,
                    onVideoSizeChanged = onVideoSizeChanged
                )
            }
            return@BoxWithConstraints
        }

        if (expanded) {
            Row(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                OsNavigationRail(
                    selected = effectiveDestination,
                    experienceMode = experienceMode,
                    onSelect = { destination ->
                        moreOpen = false
                        onSelectDestination(destination)
                    },
                    onOpenMore = { moreOpen = true }
                )
                OsAmbientBackground(modifier = Modifier.weight(1f)) {
                    OsContentFrame {
                        OsDestinationContent(
                            state = state,
                            playerUi = playerUi,
                            player = player,
                            isPlayerOpen = isPlayerOpen,
                            showHistory = showHistory,
                            showIntelligence = showIntelligence,
                            intelligenceTranscripts = intelligenceTranscripts,
                            intelligenceLoading = intelligenceLoading,
                            selectedDestination = effectiveDestination,
                            appearance = appearance,
                            onSelectDestination = onSelectDestination,
                            onAppearanceChange = onAppearanceChange,
                            libraryActions = libraryActions,
                            playerActions = playerActions,
                            studioActions = studioActions,
                            personalization = personalization,
                            personalizationActions = personalizationActions,
                            isInPictureInPicture = isInPictureInPicture,
                            appLock = appLock,
                            onAppLockChange = onAppLockChange,
                            experienceMode = experienceMode,
                            onVideoSizeChanged = onVideoSizeChanged
                        )
                    }
                }
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                bottomBar = {
                    OsBottomNavigationBar(
                        selected = effectiveDestination,
                        experienceMode = experienceMode,
                        onSelect = { destination ->
                            moreOpen = false
                            onSelectDestination(destination)
                        },
                        onOpenMore = { moreOpen = true }
                    )
                }
            ) { innerPadding ->
                OsAmbientBackground(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    OsContentFrame {
                        OsDestinationContent(
                            state = state,
                            playerUi = playerUi,
                            player = player,
                            isPlayerOpen = isPlayerOpen,
                            showHistory = showHistory,
                            showIntelligence = showIntelligence,
                            intelligenceTranscripts = intelligenceTranscripts,
                            intelligenceLoading = intelligenceLoading,
                            selectedDestination = effectiveDestination,
                            appearance = appearance,
                            onSelectDestination = onSelectDestination,
                            onAppearanceChange = onAppearanceChange,
                            libraryActions = libraryActions,
                            playerActions = playerActions,
                            studioActions = studioActions,
                            personalization = personalization,
                            personalizationActions = personalizationActions,
                            isInPictureInPicture = isInPictureInPicture,
                            appLock = appLock,
                            onAppLockChange = onAppLockChange,
                            experienceMode = experienceMode,
                            onVideoSizeChanged = onVideoSizeChanged
                        )
                    }
                }
            }
        }

        OsMoreSheet(
            visible = moreOpen,
            onDismiss = { moreOpen = false },
            onSelect = { destination ->
                moreOpen = false
                onSelectDestination(destination)
            },
            onOpenHistory = {
                moreOpen = false
                libraryActions.onOpenHistory()
            },
            experienceMode = experienceMode,
            historyAvailable = state.history.isNotEmpty()
        )
    }
}

@Composable
private fun OsDestinationContent(
    state: LibraryUiState,
    playerUi: PlayerUiState,
    player: Player?,
    isPlayerOpen: Boolean,
    showHistory: Boolean,
    showIntelligence: Boolean,
    intelligenceTranscripts: Map<String, com.path.player.studio.VideoTranscript>,
    intelligenceLoading: Boolean,
    selectedDestination: OsMainDestination,
    appearance: OsAppearance,
    onSelectDestination: (OsMainDestination) -> Unit,
    onAppearanceChange: (OsAppearance) -> Unit,
    libraryActions: LibraryActions,
    playerActions: PlayerActions,
    studioActions: StudioActions,
    personalization: OsPersonalizationState,
    personalizationActions: OsPersonalizationActions,
    isInPictureInPicture: Boolean,
    experienceMode: OsExperienceMode,
    appLock: AppLockSettings,
    onAppLockChange: (AppLockSettings) -> Unit,
    onVideoSizeChanged: (androidx.media3.common.VideoSize) -> Unit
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
            onVolume = playerActions.onVolume,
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
            onSleepTimer = playerActions.onSleepTimer,
            onProfile = playerActions.onProfile,
            onRepeatMode = playerActions.onRepeatMode,
            onShuffle = playerActions.onShuffle,
            pipMode = isInPictureInPicture,
            isVaultMedia = playerUi.mediaUri?.toString()?.let(MediaIdentity::isVault) == true,
            onVideoSizeChanged = onVideoSizeChanged
        )

        showIntelligence -> MediaIntelligenceScreen(
            videos = state.videos,
            transcripts = intelligenceTranscripts,
            history = state.history,
            onBack = libraryActions.onCloseIntelligence,
            onPlay = libraryActions.onPlay,
            onPlayAt = libraryActions.onPlayAt,
            loadingTranscripts = intelligenceLoading
        )

        showHistory -> HistoryScreen(
            history = state.history,
            videos = state.videos,
            onResume = libraryActions.onResume,
            onRemove = libraryActions.onRemoveHistory,
            onClear = libraryActions.onClearHistory,
            onBack = libraryActions.onCloseHistory
        )

        else -> OsContentFrame {
            when (selectedDestination) {
            OsMainDestination.HOME -> HomeScreen(
                state = state,
                player = playerUi,
                experienceMode = experienceMode,
                onOpenDestination = onSelectDestination,
                onChooseVideo = libraryActions.onChooseVideo,
                onOpenPlayer = libraryActions.onOpenPlayer,
                onOpenHistory = libraryActions.onOpenHistory,
                onResume = libraryActions.onResume,
                onPlay = libraryActions.onPlay,
                onScanDevice = libraryActions.onScanDevice,
                onChooseFolder = libraryActions.onChooseFolder,
                onToggleFavorite = libraryActions.onToggleFavorite,
                onAddToPlaylist = libraryActions.onAddToPlaylist,
                onRemoveHistory = libraryActions.onRemoveHistory,
                onboardingVisible = !personalization.onboardingCompleted,
                onDismissOnboarding = personalizationActions.onDismissOnboarding,
                onOpenIntelligence = libraryActions.onOpenIntelligence
            )

            OsMainDestination.STUDIO -> StudioScreen(
                state = state,
                playerUi = playerUi,
                actions = studioActions,
                experienceMode = experienceMode,
                appLock = appLock,
                onRemoteCommand = { command ->
                    val p = player
                    if (p == null) {
                        // No player to act on: let RemoteCommandApplication throw so the sync host
                        // replies with an ERROR frame instead of a false success ACK.
                        RemoteCommandApplication.apply(UnavailableRemoteController, command)
                    } else {
                        val controller = Media3RemoteController(p)
                        val failure = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
                        val latch = java.util.concurrent.CountDownLatch(1)
                        // The host only ACKs after this returns; capture any apply error so it can
                        // be rethrown on the host worker thread instead of being swallowed.
                        val apply = Runnable {
                            try {
                                RemoteCommandApplication.apply(controller, command)
                            } catch (error: Throwable) {
                                failure.set(error)
                            } finally {
                                latch.countDown()
                            }
                        }
                        if (Looper.myLooper() == p.applicationLooper) {
                            apply.run()
                        } else {
                            if (!Handler(p.applicationLooper).post(apply)) {
                                throw IllegalStateException("زمان‌بندی فرمان روی رشتهٔ پخش ممکن نشد.")
                            }
                            if (!latch.await(
                                    RemoteCommandApplication.APPLY_TIMEOUT_MS,
                                    java.util.concurrent.TimeUnit.MILLISECONDS
                                )
                            ) {
                                throw IllegalStateException("فرمان در زمان مجاز اعمال نشد.")
                            }
                        }
                        failure.get()?.let { throw it }
                    }
                }
            )

            OsMainDestination.LIBRARY -> LibraryHubScreen(
                state = state,
                appearance = appearance,
                onAppearanceChange = onAppearanceChange,
                onChooseVideo = libraryActions.onChooseVideo,
                onPlay = libraryActions.onPlay,
                onToggleFavorite = libraryActions.onToggleFavorite,
                onSetFavorite = libraryActions.onSetFavorite,
                onAddToPlaylist = libraryActions.onAddToPlaylist,
                onAddVideosToPlaylist = libraryActions.onAddVideosToPlaylist,
                onScanDevice = libraryActions.onScanDevice,
                onChooseFolder = libraryActions.onChooseFolder,
                onRescanFolder = libraryActions.onRescanFolder,
                onClearFolder = libraryActions.onClearFolder,
                onOpenIntelligence = libraryActions.onOpenIntelligence
            )

            OsMainDestination.FOLDERS -> FoldersScreen(
                state = state,
                appearance = appearance,
                onAppearanceChange = onAppearanceChange,
                onScanDevice = libraryActions.onScanDevice,
                onChooseFolder = libraryActions.onChooseFolder,
                onRescanFolder = libraryActions.onRescanFolder,
                onClearFolder = libraryActions.onClearFolder,
                onPlay = libraryActions.onPlay,
                onToggleFavorite = libraryActions.onToggleFavorite,
                onSetFavorite = libraryActions.onSetFavorite,
                onAddToPlaylist = libraryActions.onAddToPlaylist,
                onAddVideosToPlaylist = libraryActions.onAddVideosToPlaylist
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
                appearance = appearance,
                onAppearanceChange = onAppearanceChange,
                onSubtitleAppearance = playerActions.onSubtitleAppearance,
                onOrientation = playerActions.onOrientation,
                onResizeMode = playerActions.onResize,
                onPlaybackSpeed = playerActions.onSpeed,
                onScanDevice = libraryActions.onScanDevice,
                onChooseFolder = libraryActions.onChooseFolder,
                onRescanFolder = libraryActions.onRescanFolder,
                onClearFolder = libraryActions.onClearFolder,
                onOpenHistory = libraryActions.onOpenHistory,
                onDownloadSubtitle = libraryActions.onDownloadSubtitle,
                onSaveTranslatedSubtitle = libraryActions.onSaveTranslatedSubtitle,
                onSaveTranscript = libraryActions.onSaveTranscript,
                appLock = appLock,
                onAppLockChange = onAppLockChange,
                personalization = personalization,
                personalizationActions = personalizationActions,
                experienceMode = experienceMode,
                onOpenAgs = libraryActions.onOpenAgs
            )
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
    OsPlaylistPickerDialog(
        title = "افزودن به فهرست پخش",
        subtitle = video.displayName,
        playlists = playlists,
        onDismiss = onDismiss,
        onSelect = onSelect
    )
}

@Composable
internal fun OsPlaylistPickerDialog(
    title: String,
    subtitle: String?,
    playlists: List<LocalPlaylist>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    Aurora3Dialog(
        title = title,
        onDismiss = onDismiss,
        confirmLabel = null,
        dismissLabel = "بستن",
        content = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (subtitle != null) {
                    Text(
                        subtitle,
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2
                    )
                }
                if (playlists.isEmpty()) {
                    Text(
                        "هنوز فهرستی نساخته‌ای. از بخش «فهرست‌ها» یکی بساز.",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    playlists.forEach { playlist ->
                        OsSelectableRow(
                            title = playlist.name,
                            subtitle = null,
                            selected = false,
                            onClick = { onSelect(playlist.id) },
                            trailing = {
                                Text(
                                    OsNumbers.count(playlist.videoUris.size),
                                    color = OsPalette.textMuted,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }
            }
        }
    )
}

/** Thin adapter from a Media3 [Player] to the testable remote-command surface. */
private class Media3RemoteController(private val player: Player) : RemotePlaybackController {
    override val isAvailable: Boolean get() = true
    override fun play() = player.play()
    override fun pause() = player.pause()
    override fun stop() = player.stop()
    override fun seekTo(positionMs: Long) = player.seekTo(positionMs)
    override fun setVolume(volume: Float) { player.volume = volume }
    override fun setSpeed(speed: Float) = player.setPlaybackSpeed(speed)
    override fun skipToNext() { if (player.hasNextMediaItem()) player.seekToNextMediaItem() }
    override fun skipToPrevious() { if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() }
}
