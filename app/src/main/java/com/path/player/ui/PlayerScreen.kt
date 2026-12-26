package com.path.player.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.path.player.designsystem.OsIconography
import com.path.player.designsystem.OsKeyboardShortcuts
import com.path.player.designsystem.OsSecureWindow
import com.path.player.designsystem.OsWindowPrivacy
import com.path.player.designsystem.OsShortcutContext
import com.path.player.designsystem.OsShortcutInput
import com.path.player.designsystem.OsShortcutIntent
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.compose.BackHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import com.path.player.AudioStudioSettings
import com.path.player.MediaPreflightPanel
import com.path.player.OsGesturePlayerView
import com.path.player.SubtitleAppearance
import com.path.player.applySubtitleAppearance
import com.path.player.designsystem.LocalOsMotion
import com.path.player.designsystem.OsA11y
import com.path.player.designsystem.OsActionId
import com.path.player.designsystem.OsSpacing
import com.path.player.designsystem.osPlayerChrome
import com.path.player.ui.components.Aurora3Menu
import com.path.player.ui.components.Aurora3MenuItem
import com.path.player.ui.components.Aurora3Sheet
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsGlassPanel
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsPalette
import com.path.player.feature.player.ScreenOnPolicy
import com.path.player.feature.player.DialogueSearch
import com.path.player.feature.player.PlaybackProgressPanel
import com.path.player.feature.player.PlaybackRecoveryPolicy
import com.path.player.feature.player.PlaybackSpeedPanel
import com.path.player.feature.player.PlayerQueuePolicy
import com.path.player.feature.player.PlayerControlsState
import com.path.player.feature.player.PlayerControlsVisibility
import com.path.player.feature.player.OsDpadContext
import com.path.player.feature.player.OsDpadIntent
import com.path.player.feature.player.OsDpadKey
import com.path.player.feature.player.PlayerDpadPolicy
import com.path.player.feature.player.PlayerOrientationMode
import com.path.player.feature.player.PlayerQuickAction
import com.path.player.feature.player.PlayerQuickControlPlan
import com.path.player.feature.player.PlayerQuickControls
import com.path.player.feature.player.PlayerQuickControlsInput
import com.path.player.feature.player.PlayerTouchTarget
import com.path.player.feature.player.OsPlayerControlScale
import com.path.player.feature.player.SleepTimerOption
import com.path.player.feature.player.TrackOption
import com.path.player.feature.player.TrackSelectionPanel
import com.path.player.library.LibraryVideo
import com.path.player.ui.studio.AutoSubtitlePanel
import com.path.player.subtitles.SubtitleDelayPolicy
import com.path.player.ui.components.MediaTechnicalInfoCard
import com.path.player.ui.aurora2.AuroraPlayerCapabilities
import com.path.player.ui.aurora2.AuroraPlayerChromeModel
import com.path.player.ui.aurora2.AuroraPlayerToolId
import com.path.player.ui.components.OsErrorCard
import com.path.player.ui.components.OsPrimaryButton
import com.path.player.ui.components.OsSecondaryButton
import com.path.player.ui.components.OsFilterChip
import com.path.player.ui.components.Os6PillTone
import com.path.player.ui.components.Os6StatusPill
import com.path.player.ui.components.OsPrismMark
import com.path.player.feature.player.AudioSurfaceModel

private enum class PlayerSheetKind { NONE, TOOLS, PLAYBACK, SPEED, TRACKS, SUBTITLES, AUDIO, DETAILS, SLEEP, DIALOGUE }

/**
 * Video-first player. The video owns the screen; Media3's transient controller handles
 * play/seek and gestures, and a compact Compose overlay mirrors its visibility so quick
 * tools disappear together with the controller. Long panels open in bottom sheets instead
 * of stacking under the video.
 */
@Composable
internal fun PlayerScreen(
    player: Player,
    ui: PlayerUiState,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSpeed: (Float) -> Unit,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectSubtitle: (TrackOption) -> Unit,
    onDisableSubtitles: () -> Unit,
    onResetTracks: () -> Unit,
    onPickSubtitle: () -> Unit,
    onApplySubtitleOffset: () -> Unit,
    onSubtitleOffsetChange: (Int) -> Unit,
    onSubtitleAppearance: (SubtitleAppearance) -> Unit,
    onAudioStudio: (AudioStudioSettings) -> Unit,
    onVolume: (Float) -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleLock: () -> Unit,
    onResize: (Int) -> Unit,
    onOrientation: (PlayerOrientationMode) -> Unit,
    onRetry: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onSeekGesture: (String) -> Unit,
    onPictureInPicture: () -> Unit,
    onSleepTimer: (com.path.player.feature.player.SleepTimerOption?) -> Unit,
    onProfile: (com.path.player.feature.player.PlaybackProfile) -> Unit,
    onRepeatMode: (Int) -> Unit,
    onShuffle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    pipMode: Boolean = false,
    /** True only for a decrypted private-vault item; blocks screenshot/recording/casting. */
    isVaultMedia: Boolean = false,
    onVideoSizeChanged: (VideoSize) -> Unit = {}
) {
    val chrome = osPlayerChrome()
    OsSecureWindow(
        enabled = OsWindowPrivacy.shouldSecure(
            vaultSurfaceVisible = false,
            pairingSecretVisible = false,
            vaultMediaActive = isVaultMedia
        )
    )
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                onVideoSizeChanged(videoSize)
            }
        }
        player.addListener(listener)
        onVideoSizeChanged(player.videoSize)
        onDispose { player.removeListener(listener) }
    }
    var sheet by remember { mutableStateOf(PlayerSheetKind.NONE) }
    var menuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(sheet) {
        if (sheet != PlayerSheetKind.NONE) menuOpen = false
    }
    // The portrait player paints a black video behind the status bar, so light icons are
    // required in both themes while this screen is visible.
    DisposableEffect(Unit) {
        com.path.player.designsystem.OsSystemBarsOverlay.enter()
        onDispose { com.path.player.designsystem.OsSystemBarsOverlay.exit() }
    }
    // Touch exploration and switch access need stable targets; do not auto-hide under them.
    val accessibilityEnabled = LocalContext.current
        .getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        ?.isEnabled == true
    var controls by remember { mutableStateOf(PlayerControlsState.INITIAL) }
    val controlsVisible = controls.visible
    fun markInteraction() {
        controls = PlayerControlsVisibility.onInteraction(controls)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    var lifecycleResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            lifecycleResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(ui.mediaUri, ui.isFullscreen, pipMode) {
        controls = PlayerControlsVisibility.reveal(controls)
    }
    LaunchedEffect(ui.playback.isPlaying) {
        if (!ui.playback.isPlaying) controls = PlayerControlsVisibility.reveal(controls)
    }
    LaunchedEffect(sheet) {
        if (sheet != PlayerSheetKind.NONE) controls = PlayerControlsVisibility.reveal(controls)
    }
    LaunchedEffect(
        controls, ui.playback.isPlaying, ui.autoHideControls, ui.autoHideDelayMs, sheet, menuOpen,
        ui.controlsLocked, accessibilityEnabled, lifecycleResumed
    ) {
        if (PlayerControlsVisibility.shouldAutoHide(
                controlsVisible = controls.visible,
                autoHideControls = ui.autoHideControls,
                controlsLocked = ui.controlsLocked,
                isPlaying = ui.playback.isPlaying,
                sheetOpen = sheet != PlayerSheetKind.NONE,
                menuOpen = menuOpen,
                accessibilityEnabled = accessibilityEnabled,
                lifecycleResumed = lifecycleResumed
            )
        ) {
            kotlinx.coroutines.delay(PlayerControlsVisibility.autoHideDelayMs(ui.autoHideDelayMs))
            controls = PlayerControlsVisibility.afterTimeout(controls)
        }
    }
    val showOverlay = PlayerControlsVisibility.showOverlay(
        state = controls,
        controlsLocked = ui.controlsLocked
    )
    val overlay = AuroraPlayerChromeModel.overlay(
        controlsVisible = controlsVisible,
        controlsLocked = ui.controlsLocked,
        isFullscreen = ui.isFullscreen,
        sheetOpen = sheet != PlayerSheetKind.NONE,
        menuOpen = menuOpen,
        hasSmartTimeline = !ui.smartTimeline.isEmpty
    )
    val effectiveControlScale =
        if (ui.oneHandMode) OsPlayerControlScale.LARGE else ui.controlScale
    val quickControls = quickControlsFor(ui)
    val playerStatuses = AuroraPlayerChromeModel.statuses(
        hasSubtitle = ui.subtitleUri != null || ui.subtitleTracks.any { it.selected },
        hasTranscript = ui.dialogueCues.isNotEmpty(),
        queueSize = ui.queueSize,
        audioRouteLabel = if (ui.audioRoute.hasExternal) {
            AudioSurfaceModel.routeLabel(ui.audioRoute.primary)
        } else {
            null
        }
    )

    if (pipMode) {
        Box(modifier = modifier.fillMaxSize().background(chrome.backdrop)) {
            VideoSurface(
                player = player,
                ui = ui,
                onSeekGesture = onSeekGesture,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }
    // Back must close the transient surface the user opened, not the whole player. PiP has
    // no surfaces, so the handlers stay below the PiP early return.
    BackHandler(enabled = sheet != PlayerSheetKind.NONE) { sheet = PlayerSheetKind.NONE }
    BackHandler(enabled = sheet == PlayerSheetKind.NONE && menuOpen) { menuOpen = false }

    val sheetHost: @Composable () -> Unit = {
        PlayerSheetHost(
            sheet = sheet,
            onSheetChange = { sheet = it },
            ui = ui,
            onSeek = onSeek,
            onTogglePlay = onTogglePlay,
            onSeekBy = onSeekBy,
            onNext = onNext,
            onPrevious = onPrevious,
            onSpeed = onSpeed,
            onProfile = onProfile,
            onSelectAudio = onSelectAudio,
            onSelectSubtitle = onSelectSubtitle,
            onDisableSubtitles = onDisableSubtitles,
            onResetTracks = onResetTracks,
            onPickSubtitle = onPickSubtitle,
            onSubtitleAppearance = onSubtitleAppearance,
            onSubtitleOffsetChange = onSubtitleOffsetChange,
            onApplySubtitleOffset = onApplySubtitleOffset,
            onAudioStudio = onAudioStudio,
            onVolume = onVolume,
            onSleepTimer = onSleepTimer,
            onRepeatMode = onRepeatMode,
            onShuffle = onShuffle
        )
    }

    // Hardware-keyboard and TV-remote support (tablet folio, remote, DeX). Escape closes the top
    // sheet and never exits the player; Space/F only act while no sheet covers the surface. The
    // D-pad policy keeps directional keys out of the event stream while the overlay is visible so
    // Compose focus can move between the visible buttons. Held keys are ignored so a repeat cannot
    // toggle play/pause repeatedly.
    // A key handler only receives events while something in its subtree owns focus, and a freshly
    // opened player focuses nothing. Making the player root focusable and focusing it once is what
    // makes Space/F/Esc and the D-pad policy reachable at all; later focus moves to a visible
    // button and the root keeps seeing the events as their ancestor.
    val keyFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { keyFocus.requestFocus() } }
    val keyModifier = modifier
        .focusRequester(keyFocus)
        .focusable()
        .onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown || event.nativeKeyEvent.repeatCount > 0) {
            return@onPreviewKeyEvent false
        }
        val dpadKey = when (event.key) {
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> OsDpadKey.CENTER
            Key.DirectionUp -> OsDpadKey.UP
            Key.DirectionDown -> OsDpadKey.DOWN
            Key.DirectionLeft -> OsDpadKey.LEFT
            Key.DirectionRight -> OsDpadKey.RIGHT
            Key.MediaPlayPause -> OsDpadKey.MEDIA_PLAY_PAUSE
            Key.MediaNext -> OsDpadKey.MEDIA_NEXT
            Key.MediaPrevious -> OsDpadKey.MEDIA_PREVIOUS
            else -> null
        }
        if (dpadKey != null) {
            val dpadIntent = PlayerDpadPolicy.intent(
                dpadKey,
                OsDpadContext(
                    overlayVisible = showOverlay,
                    controlsLocked = ui.controlsLocked,
                    sheetOpen = sheet != PlayerSheetKind.NONE,
                    hasMedia = true
                )
            ) ?: return@onPreviewKeyEvent false
            return@onPreviewKeyEvent when (dpadIntent) {
                OsDpadIntent.REVEAL_CONTROLS -> {
                    markInteraction()
                    true
                }

                OsDpadIntent.SEEK_BACKWARD -> {
                    markInteraction()
                    onSeekBy(-ui.seekStepMs)
                    true
                }

                OsDpadIntent.SEEK_FORWARD -> {
                    markInteraction()
                    onSeekBy(ui.seekStepMs)
                    true
                }

                OsDpadIntent.TOGGLE_PLAYBACK -> {
                    markInteraction()
                    onTogglePlay()
                    true
                }

                OsDpadIntent.NEXT -> {
                    markInteraction()
                    onNext()
                    true
                }

                OsDpadIntent.PREVIOUS -> {
                    markInteraction()
                    onPrevious()
                    true
                }
            }
        }
        val input = when (event.key) {
            Key.Spacebar -> OsShortcutInput.SPACE
            Key.Escape -> OsShortcutInput.ESCAPE
            Key.F -> OsShortcutInput.KEY_F
            else -> null
        } ?: return@onPreviewKeyEvent false
        val intent = OsKeyboardShortcuts.intent(
            input,
            OsShortcutContext(
                playerOpen = true,
                sheetOpen = sheet != PlayerSheetKind.NONE,
                hasMedia = true,
                playbackControlsLocked = ui.controlsLocked
            )
        )
        when (intent) {
            OsShortcutIntent.TOGGLE_PLAYBACK -> {
                markInteraction()
                onTogglePlay()
                true
            }

            OsShortcutIntent.CLOSE_SURFACE -> {
                sheet = PlayerSheetKind.NONE
                menuOpen = false
                true
            }

            OsShortcutIntent.TOGGLE_FULLSCREEN -> {
                markInteraction()
                onToggleFullscreen()
                true
            }

            else -> false
        }
    }

    if (ui.isFullscreen) {
        FullscreenPlayer(
            player = player,
            ui = ui,
            showOverlay = showOverlay,
            onSurfaceTap = {
                controls = PlayerControlsVisibility.onSurfaceTap(
                    state = controls,
                    controlsLocked = ui.controlsLocked,
                    sheetOpen = sheet != PlayerSheetKind.NONE
                )
            },
            onInteraction = ::markInteraction,
            onOpenTools = {
                markInteraction()
                sheet = PlayerSheetKind.TOOLS
            },
            onOpenSpeed = {
                markInteraction()
                sheet = PlayerSheetKind.SPEED
            },
            onOpenSubtitles = {
                markInteraction()
                sheet = PlayerSheetKind.SUBTITLES
            },
            onTogglePlay = onTogglePlay,
            onSeek = onSeek,
            onSeekBy = onSeekBy,
            onToggleLock = onToggleLock,
            onResize = onResize,
            onOrientation = onOrientation,
            onExitFullscreen = onToggleFullscreen,
            onSeekGesture = onSeekGesture,
            sheetHost = sheetHost,
            modifier = keyModifier
        )
        return
    }


    BoxWithConstraints(modifier = keyModifier.fillMaxSize().background(OsPalette.background)) {
        val landscape = maxWidth > maxHeight
        // Audio-only media has no 16:9 frame to protect, so the stage gets a taller canvas
        // while still leaving room for the info card and the bottom navigation area.
        val videoHeight = when {
            landscape -> maxHeight
            ui.isAudioOnly -> (maxWidth * 0.92f).coerceAtMost(maxHeight * 0.62f)
            else -> maxWidth * 9f / 16f
        }
        // Portrait keeps its controls clear of the gesture bar. Landscape video stays
        // full-bleed; its overlays apply their own insets.
        val contentModifier =
            if (landscape) Modifier.fillMaxSize() else Modifier.fillMaxSize().navigationBarsPadding()
        Column(contentModifier) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(videoHeight)
                    .background(chrome.backdrop)
            ) {
                VideoSurface(
                    player = player,
                    ui = ui,
                    onSeekGesture = onSeekGesture,
                    onSurfaceTap = {
                        controls = PlayerControlsVisibility.onSurfaceTap(
                            state = controls,
                            controlsLocked = ui.controlsLocked,
                            sheetOpen = sheet != PlayerSheetKind.NONE
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                )
                // Visual-only layer above the gesture host: it takes no pointer input, so
                // tap-to-reveal and seek gestures still reach the Media3 view underneath.
                if (ui.isAudioOnly) {
                    AudioStage(ui = ui, modifier = Modifier.fillMaxSize())
                }
                if (ui.seekFeedback != null) {
                    Box(
                        modifier = Modifier.align(Alignment.Center)
                            .clip(RoundedCornerShape(16.dp))
                            .background(OsPalette.scrim)
                            .padding(horizontal = OsSpacing.lg, vertical = 10.dp)
                    ) {
                        Text(ui.seekFeedback, color = chrome.content, fontWeight = FontWeight.Bold)
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = overlay.showTopBar,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    PlayerTopOverlay(
                        title = ui.displayName,
                        isFavorite = isFavorite,
                        onBack = { markInteraction(); onBack() },
                        onToggleFavorite = { markInteraction(); onToggleFavorite() },
                        menuOpen = menuOpen,
                        onMenuOpen = { markInteraction(); menuOpen = true },
                        onMenuDismiss = { menuOpen = false },
                        onPictureInPicture = { markInteraction(); onPictureInPicture() },
                        pipAvailable = ui.pipAvailable,
                        onToggleFullscreen = { markInteraction(); onToggleFullscreen() },
                        onAddToPlaylist = { markInteraction(); onAddToPlaylist() },
                        onOpenPlayback = { sheet = PlayerSheetKind.PLAYBACK },
                        sleepTimerLabel = ui.sleepTimerLabel,
                        onOpenSleepTimer = { sheet = PlayerSheetKind.SLEEP }
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = overlay.showTransport,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(chrome.scrimTop, chrome.scrimBottom)
                                )
                            )
                    ) {
                        PlaybackProgressPanel(
                            positionMs = ui.playback.positionMs,
                            durationMs = ui.playback.durationMs,
                            isPlaying = ui.playback.isPlaying,
                            isBuffering = ui.playback.isBuffering,
                            onSeek = { markInteraction(); onSeek(it) },
                            onTogglePlayback = { markInteraction(); onTogglePlay() },
                            modifier = Modifier.padding(horizontal = OsSpacing.sm),
                            showPlayPause = false
                        )
                        PlayerQuickControlRow(
                            controls = quickControls,
                            isPlaying = ui.playback.isPlaying,
                            controlScale = effectiveControlScale,
                            onPlayPause = { markInteraction(); onTogglePlay() },
                            onRewind = { markInteraction(); onSeekBy(-ui.seekStepMs) },
                            onForward = { markInteraction(); onSeekBy(ui.seekStepMs) },
                            onSpeedClick = {
                                markInteraction()
                                sheet = PlayerSheetKind.SPEED
                            },
                            onSubtitleClick = {
                                markInteraction()
                                sheet = PlayerSheetKind.SUBTITLES
                            }
                        )
                    }
                }
                if (overlay.showTools) {
                    PlayerToolsChevron(
                        onClick = {
                            markInteraction()
                            sheet = PlayerSheetKind.TOOLS
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(OsSpacing.md)
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(visible = overlay.showInfo) {
                Column {
                    if (overlay.showTimeline) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = OsSpacing.md, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(OsSpacing.xs)
                        ) {
                            if (ui.smartTimeline.hasChapters) {
                                SmartTimelineCaption(
                                    timeline = ui.smartTimeline,
                                    positionMs = ui.playback.positionMs
                                )
                            }
                            SmartTimelineBar(
                                timeline = ui.smartTimeline,
                                positionMs = ui.playback.positionMs,
                                onSeek = { markInteraction(); onSeek(it) }
                            )
                        }
                    }
                    // Audio-only media already shows title, source, clock and pills in AudioStage;
                    // skipping the card here keeps the taller stage from squeezing the controls.
                    if (!landscape && !ui.isAudioOnly) {
                        // Informational only: every tool lives in the single floating chevron,
                        // so this row cannot become a second, always-visible control surface.
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = OsSpacing.md, vertical = 8.dp)
                                .clip(RoundedCornerShape(18.dp)),
                            shape = RoundedCornerShape(18.dp),
                            color = OsPalette.surface
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(OsSpacing.sm)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OsPrismMark(size = 18.dp)
                                    Spacer(Modifier.width(OsSpacing.sm))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            ui.displayName,
                                            color = OsPalette.textPrimary,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            ui.sourceDescription,
                                            color = OsPalette.textMuted,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        OsBidiText.clockPair(
                                            ui.playback.positionMs,
                                            ui.playback.durationMs
                                        ),
                                        color = OsPalette.textSecondary,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                if (playerStatuses.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        playerStatuses.forEach { status ->
                                            Os6StatusPill(
                                                text = status.label,
                                                tone = Os6PillTone.ACCENT
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (ui.error != null) {
            val errorCode = ui.errorCode
            val canRetry = errorCode != null && PlaybackRecoveryPolicy.canRetry(errorCode, ui.recoveryAttempts)
            Box(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = OsSpacing.md, vertical = if (landscape) 76.dp else 12.dp)
            ) {
                OsErrorCard(
                    message = ui.error,
                    actionLabel = if (canRetry) "تلاش دوباره از همین موقعیت" else null,
                    onAction = if (canRetry) onRetry else null
                )
            }
        }

        sheetHost()
    }
}

/** One authoritative bottom-sheet host shared by portrait and fullscreen playback. */
@Composable
private fun PlayerSheetHost(
    sheet: PlayerSheetKind,
    onSheetChange: (PlayerSheetKind) -> Unit,
    ui: PlayerUiState,
    onSeek: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSpeed: (Float) -> Unit,
    onProfile: (com.path.player.feature.player.PlaybackProfile) -> Unit,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectSubtitle: (TrackOption) -> Unit,
    onDisableSubtitles: () -> Unit,
    onResetTracks: () -> Unit,
    onPickSubtitle: () -> Unit,
    onSubtitleAppearance: (SubtitleAppearance) -> Unit,
    onSubtitleOffsetChange: (Int) -> Unit,
    onApplySubtitleOffset: () -> Unit,
    onAudioStudio: (AudioStudioSettings) -> Unit,
    onVolume: (Float) -> Unit,
    onSleepTimer: (com.path.player.feature.player.SleepTimerOption?) -> Unit,
    onRepeatMode: (Int) -> Unit,
    onShuffle: (Boolean) -> Unit
) {
    var dialogueQuery by remember { mutableStateOf("") }
    when (sheet) {
        PlayerSheetKind.TOOLS -> PlayerSheet("ابزارهای پخش", { onSheetChange(PlayerSheetKind.NONE) }) {
            val tools = AuroraPlayerChromeModel.tools(
                AuroraPlayerCapabilities(
                    hasMedia = ui.hasMedia,
                    hasAudioTracks = ui.audioTracks.isNotEmpty(),
                    hasSubtitleTracks = ui.subtitleTracks.isNotEmpty(),
                    hasVideoFormat = ui.videoFormat != null,
                    hasSmartTimeline = !ui.smartTimeline.isEmpty,
                    queueSize = ui.queueSize,
                    audioStudioAvailable = ui.equalizerAvailable || ui.bassBoostAvailable || ui.loudnessAvailable,
                    sleepTimerAvailable = true,
                    pipAvailable = ui.pipAvailable
                )
            )
            fun tool(id: AuroraPlayerToolId) = tools.first { it.id == id }
            Text(
                "هر ابزار فقط وقتی فعال است که رسانه یا دستگاه واقعاً پشتیبانی کند.",
                color = OsPalette.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                PlayerToolTile(
                    icon = OsIconography.speed,
                    title = "سرعت پخش",
                    subtitle = tool(AuroraPlayerToolId.PLAYBACK).hint,
                    enabled = tool(AuroraPlayerToolId.PLAYBACK).enabled,
                    modifier = Modifier.weight(1f)
                ) { onSheetChange(PlayerSheetKind.SPEED) }
                PlayerToolTile(
                    icon = OsIconography.audioTrack,
                    title = "ترک‌ها",
                    subtitle = tool(AuroraPlayerToolId.AUDIO).hint,
                    enabled = tool(AuroraPlayerToolId.AUDIO).enabled,
                    modifier = Modifier.weight(1f)
                ) { onSheetChange(PlayerSheetKind.TRACKS) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                PlayerToolTile(
                    icon = OsIconography.subtitles,
                    title = "زیرنویس",
                    subtitle = tool(AuroraPlayerToolId.SUBTITLE).hint,
                    enabled = tool(AuroraPlayerToolId.SUBTITLE).enabled,
                    modifier = Modifier.weight(1f)
                ) { onSheetChange(PlayerSheetKind.SUBTITLES) }
                PlayerToolTile(
                    icon = OsIconography.volumeOn,
                    title = "صدا",
                    subtitle = tool(AuroraPlayerToolId.AUDIO_STUDIO).hint,
                    enabled = tool(AuroraPlayerToolId.AUDIO_STUDIO).enabled,
                    modifier = Modifier.weight(1f)
                ) { onSheetChange(PlayerSheetKind.AUDIO) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                PlayerToolTile(
                    icon = OsIconography.sleepTimer,
                    title = "تایمر خواب",
                    subtitle = tool(AuroraPlayerToolId.SLEEP).hint,
                    enabled = tool(AuroraPlayerToolId.SLEEP).enabled,
                    modifier = Modifier.weight(1f)
                ) { onSheetChange(PlayerSheetKind.SLEEP) }
                PlayerToolTile(
                    icon = OsIconography.info,
                    title = "جزئیات",
                    subtitle = tool(AuroraPlayerToolId.TECHNICAL).hint,
                    enabled = tool(AuroraPlayerToolId.TECHNICAL).enabled,
                    modifier = Modifier.weight(1f)
                ) { onSheetChange(PlayerSheetKind.DETAILS) }
            }
            PlayerToolTile(
                icon = OsIconography.search,
                title = "پرش به دیالوگ",
                subtitle = if (ui.dialogueCues.isEmpty()) {
                    "برای این ویدیو زیرنویس متنی موجود نیست."
                } else {
                    "جست‌وجو در ${ui.dialogueCues.size} دیالوگ و پرش به زمان"
                },
                enabled = ui.dialogueCues.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) { onSheetChange(PlayerSheetKind.DIALOGUE) }
        }
        PlayerSheetKind.PLAYBACK -> PlayerSheet("پخش", { onSheetChange(PlayerSheetKind.NONE) }) {
            PlaybackProgressPanel(
                positionMs = ui.playback.positionMs,
                durationMs = ui.playback.durationMs,
                isPlaying = ui.playback.isPlaying,
                isBuffering = ui.playback.isBuffering,
                onSeek = onSeek,
                onTogglePlayback = onTogglePlay
            )
            if (!ui.smartTimeline.isEmpty) {
                SmartTimelinePanel(
                    timeline = ui.smartTimeline,
                    positionMs = ui.playback.positionMs,
                    onSeek = onSeek,
                    modifier = Modifier.padding(top = OsSpacing.xs)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onSeekBy(-ui.seekStepMs) }, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
                    Icon(Icons.Outlined.FastRewind, contentDescription = "عقب", tint = OsPalette.textPrimary)
                }
                IconButton(onClick = { onSeekBy(-33) }, enabled = !ui.playback.isPlaying, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
                    Text("−۱", color = if (ui.playback.isPlaying) OsPalette.textMuted else OsPalette.textSecondary)
                }
                IconButton(onClick = { onSeekBy(33) }, enabled = !ui.playback.isPlaying, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
                    Text("+۱", color = if (ui.playback.isPlaying) OsPalette.textMuted else OsPalette.textSecondary)
                }
                IconButton(onClick = { onSeekBy(ui.seekStepMs) }, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
                    Icon(Icons.Outlined.FastForward, contentDescription = "جلو", tint = OsPalette.textPrimary)
                }
            }
            if (ui.queueSize > 1) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrevious, enabled = ui.queueIndex > 0) {
                        Icon(OsIconography.previous, contentDescription = "قبلی", tint = OsPalette.textMuted)
                    }
                    Text(
                        "صف پخش: ${OsNumbers.count(ui.queueIndex + 1)} از ${OsNumbers.count(ui.queueSize)}",
                        color = OsPalette.accent,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onNext, enabled = ui.queueIndex < ui.queueSize - 1) {
                        Icon(OsIconography.next, contentDescription = "بعدی", tint = OsPalette.textMuted)
                    }
                }
            }
            if (ui.hasMedia) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OsFilterChip(
                        text = "تکرار خاموش",
                        selected = ui.repeatMode == Player.REPEAT_MODE_OFF,
                        onClick = { onRepeatMode(Player.REPEAT_MODE_OFF) }
                    )
                    OsFilterChip(
                        text = "تکرار همه",
                        selected = ui.repeatMode == Player.REPEAT_MODE_ALL,
                        onClick = { onRepeatMode(Player.REPEAT_MODE_ALL) }
                    )
                    OsFilterChip(
                        text = "تکرار یکی",
                        selected = ui.repeatMode == Player.REPEAT_MODE_ONE,
                        onClick = { onRepeatMode(Player.REPEAT_MODE_ONE) }
                    )
                }
            }
            if (PlayerQueuePolicy.shuffleAvailable(ui.queueSize)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OsFilterChip(
                        text = "پخش تصادفی",
                        selected = ui.shuffleEnabled,
                        onClick = { onShuffle(!ui.shuffleEnabled) }
                    )
                    Text(
                        "تصادفی فقط ترتیب پخش صف را تغییر می‌دهد و رسانه‌ای به صف اضافه نمی‌کند.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (ui.queueLimitNotice) {
                Text(
                    "صف پخش برای حفظ عملکرد به ۱۰۰ ویدیو محدود شد.",
                    color = OsPalette.warning,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                "گام فریم تقریبی ۳۳ میلی‌ثانیه است؛ موتور Media3 گام فریم دقیق ارائه نمی‌دهد.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall
            )
        }
        PlayerSheetKind.SPEED -> PlayerSheet("سرعت پخش", { onSheetChange(PlayerSheetKind.NONE) }) {
            Text(
                "پروفایل پخش",
                color = OsPalette.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                com.path.player.feature.player.PlaybackProfile.entries.forEach { profile ->
                    OsFilterChip(
                        text = profile.label,
                        selected = profile == ui.playbackProfile,
                        onClick = { onProfile(profile) }
                    )
                }
            }
            Text(
                ui.playbackProfile.description,
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
            PlaybackSpeedPanel(selectedSpeed = ui.speed, onSpeedSelected = onSpeed)
        }
        PlayerSheetKind.TRACKS -> PlayerSheet("ترک‌های صدا و زیرنویس", { onSheetChange(PlayerSheetKind.NONE) }) {
            TrackSelectionPanel(
                audioTracks = ui.audioTracks,
                subtitleTracks = ui.subtitleTracks,
                onSelectAudio = onSelectAudio,
                onSelectSubtitle = onSelectSubtitle,
                onDisableSubtitles = onDisableSubtitles,
                onResetAutomatic = onResetTracks
            )
        }
        PlayerSheetKind.SUBTITLES -> PlayerSheet("زیرنویس", { onSheetChange(PlayerSheetKind.NONE) }) {
            SubtitleSheet(
                ui = ui,
                selectedVideo = ui.mediaUri?.let { uri ->
                    LibraryVideo(uri.toString(), ui.displayName, 0L, 0L)
                },
                onPickSubtitle = onPickSubtitle,
                onSubtitleAppearance = onSubtitleAppearance,
                onSubtitleOffsetChange = onSubtitleOffsetChange,
                onApplySubtitleOffset = onApplySubtitleOffset
            )
        }
        PlayerSheetKind.AUDIO -> PlayerSheet("صدا", { onSheetChange(PlayerSheetKind.NONE) }) {
            AudioSurfacePanel(
                ui = ui,
                onVolume = onVolume,
                onAudioStudio = onAudioStudio
            )
        }
        PlayerSheetKind.DETAILS -> PlayerSheet("جزئیات فنی", { onSheetChange(PlayerSheetKind.NONE) }) {
            MediaPreflightPanel(
                report = ui.preflightReport,
                loading = ui.preflightLoading,
                error = ui.preflightError
            )
            MediaTechnicalInfoCard(
                mediaName = ui.displayName,
                videoFormat = ui.videoFormat,
                audioFormat = ui.audioFormat,
                durationMs = ui.playback.durationMs.takeIf { it > 0L }
            )
            Text(
                "پخش از سرویس MediaSession اندروید استفاده می‌کند. با بسته‌شدن صفحه، پخش در پس‌زمینه ادامه می‌یابد مگر اینکه سیستم آن را متوقف کند.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
        PlayerSheetKind.SLEEP -> PlayerSheet("تایمر خواب", { onSheetChange(PlayerSheetKind.NONE) }) {
            SleepTimerPanel(
                activeOption = ui.sleepTimerOption,
                activeLabel = ui.sleepTimerLabel,
                onSelect = {
                    onSleepTimer(it)
                    onSheetChange(PlayerSheetKind.NONE)
                },
                onCancel = {
                    onSleepTimer(null)
                    onSheetChange(PlayerSheetKind.NONE)
                }
            )
        }
        PlayerSheetKind.DIALOGUE -> PlayerSheet("پرش به دیالوگ", { onSheetChange(PlayerSheetKind.NONE) }) {
            Text(
                "جست‌وجو فقط روی متن زیرنویس همین ویدیو انجام می‌شود؛ نتیجه، زمان پخش را جابه‌جا می‌کند.",
                color = OsPalette.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedTextField(
                value = dialogueQuery,
                onValueChange = { dialogueQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("جست‌وجو در دیالوگ‌ها") },
                placeholder = { Text("یک واژه یا عبارت…") }
            )
            val foldedQuery = DialogueSearch.fold(dialogueQuery.trim())
            val results = DialogueSearch.query(ui.dialogueCues, dialogueQuery)
            Text(
                if (foldedQuery.isEmpty()) {
                    "${ui.dialogueCues.size} دیالوگ • ۲۰ مورد نخست"
                } else {
                    "${results.size} نتیجه در ${ui.dialogueCues.size} دیالوگ"
                },
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall
            )
            if (results.isEmpty()) {
                Text(
                    "دیالوگی با این عبارت پیدا نشد.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            results.forEach { cue ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onSeek(cue.startMs)
                            onSheetChange(PlayerSheetKind.NONE)
                        }
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        OsBidiText.clock(cue.startMs),
                        color = OsPalette.accent,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.width(58.dp)
                    )
                    Text(
                        cue.text,
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        PlayerSheetKind.NONE -> Unit
    }
}

@Composable
private fun PlayerToolsChevron(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val chrome = osPlayerChrome()
    Surface(
        modifier = modifier
            .size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = OsPalette.scrim,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = OsPalette.accent.copy(alpha = 0.6f)
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                OsIconography.chevronForward,
                contentDescription = "باز کردن ابزارهای پخش",
                tint = chrome.content
            )
        }
    }
}

@Composable
private fun PlayerTopOverlay(
    title: String,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    menuOpen: Boolean,
    onMenuOpen: () -> Unit,
    onMenuDismiss: () -> Unit,
    onPictureInPicture: () -> Unit,
    pipAvailable: Boolean,
    onToggleFullscreen: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenPlayback: () -> Unit,
    sleepTimerLabel: String?,
    onOpenSleepTimer: () -> Unit
) {
    val chrome = osPlayerChrome()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(chrome.scrimBottom, chrome.scrimTop)))
            .padding(horizontal = OsSpacing.xs, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
            Icon(OsIconography.back, contentDescription = OsA11y.label(OsActionId.BACK), tint = chrome.content)
        }
        Column(Modifier.weight(1f).padding(horizontal = OsSpacing.xs)) {
            Text(
                title,
                color = chrome.content,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "پخش · ${OsBidiText.isolateLtr("OS PRISM")}",
                color = chrome.contentMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (sleepTimerLabel != null) {
            Text(
                "خواب",
                color = OsPalette.accent,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(chrome.pillContainer)
                    .clickable(role = Role.Button, onClick = onOpenSleepTimer)
                    .heightIn(min = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
                    .padding(horizontal = OsSpacing.sm, vertical = 5.dp)
                    .semantics {
                        contentDescription = "تایمر خواب فعال؛ $sleepTimerLabel. تغییر تایمر خواب"
                    }
            )
        }
        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
            Icon(
                if (isFavorite) OsIconography.favoriteOn else OsIconography.favoriteOff,
                contentDescription = if (isFavorite) "حذف از علاقه‌مندی‌ها" else "افزودن به علاقه‌مندی‌ها",
                tint = if (isFavorite) chrome.accentOnMedia else chrome.content
            )
        }
        IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
            Icon(
                OsIconography.fullscreenEnter,
                contentDescription = OsA11y.label(OsActionId.FULLSCREEN_ENTER),
                tint = chrome.content
            )
        }
        Box {
            IconButton(onClick = onMenuOpen, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
                Icon(OsIconography.moreVertical, contentDescription = OsA11y.label(OsActionId.MORE), tint = chrome.content)
            }
            Aurora3Menu(expanded = menuOpen, onDismissRequest = onMenuDismiss) {
                Aurora3MenuItem(
                    text = "پنل پخش",
                    icon = OsIconography.tools,
                    onClick = { onMenuDismiss(); onOpenPlayback() }
                )
                Aurora3MenuItem(
                    text = if (sleepTimerLabel != null) "تایمر خواب • $sleepTimerLabel" else "تایمر خواب",
                    icon = OsIconography.sleepTimer,
                    onClick = { onMenuDismiss(); onOpenSleepTimer() }
                )
                Aurora3MenuItem(
                    text = "افزودن به فهرست پخش",
                    icon = OsIconography.add,
                    onClick = { onMenuDismiss(); onAddToPlaylist() }
                )
                if (pipAvailable) {
                    Aurora3MenuItem(
                        text = "پنجرهٔ شناور",
                        icon = OsIconography.pictureInPicture,
                        onClick = { onMenuDismiss(); onPictureInPicture() }
                    )
                }
                Aurora3MenuItem(
                    text = "تمام صفحه",
                    icon = OsIconography.fullscreenEnter,
                    onClick = { onMenuDismiss(); onToggleFullscreen() }
                )
            }
        }
    }
}

/** Single source of the quick-control plan shared by portrait and fullscreen overlays. */
private fun quickControlsFor(ui: PlayerUiState): PlayerQuickControlPlan =
    PlayerQuickControls.plan(
        PlayerQuickControlsInput(
            hasMedia = ui.hasMedia,
            isPlaying = ui.playback.isPlaying,
            isSeekable = ui.playback.durationMs > 0L,
            speed = ui.speed,
            subtitleActive = ui.subtitleUri != null || ui.subtitleTracks.any { it.selected },
            seekStepMs = ui.seekStepMs
        )
    )

/**
 * The overlay's frequent actions: a centred rewind / play-pause / forward cluster flanked by a
 * speed chip and a subtitle chip. Play/pause is the largest target so it is reachable one-handed.
 */
@Composable
private fun PlayerQuickControlRow(
    controls: PlayerQuickControlPlan,
    isPlaying: Boolean,
    controlScale: OsPlayerControlScale,
    onPlayPause: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onSpeedClick: () -> Unit,
    onSubtitleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val controlSize = PlayerTouchTarget.controlHeightDp(controlScale).dp
    val primarySize = PlayerTouchTarget.primaryHeightDp(controlScale).dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = OsSpacing.sm, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayerQuickChip(
            text = controls.speed.label,
            description = controls.speed.contentDescription,
            active = controls.speed.active,
            enabled = controls.speed.enabled,
            minHeight = controlSize,
            onClick = onSpeedClick
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerTransportButton(
                action = controls.rewind,
                size = controlSize,
                icon = Icons.Outlined.FastRewind,
                primary = false,
                onClick = onRewind
            )
            PlayerTransportButton(
                action = controls.playPause,
                size = primarySize,
                icon = if (isPlaying) OsIconography.pauseFilled else OsIconography.playFilled,
                primary = true,
                onClick = onPlayPause
            )
            PlayerTransportButton(
                action = controls.forward,
                size = controlSize,
                icon = Icons.Outlined.FastForward,
                primary = false,
                onClick = onForward
            )
        }
        PlayerQuickChip(
            text = controls.subtitle.label,
            description = controls.subtitle.contentDescription,
            active = controls.subtitle.active,
            enabled = controls.subtitle.enabled,
            minHeight = controlSize,
            onClick = onSubtitleClick
        )
    }
}

@Composable
private fun PlayerTransportButton(
    action: PlayerQuickAction,
    size: Dp,
    icon: ImageVector,
    primary: Boolean,
    onClick: () -> Unit
) {
    val chrome = osPlayerChrome()
    Surface(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(enabled = action.enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                if (!action.enabled) disabled()
                contentDescription = action.contentDescription
            },
        shape = CircleShape,
        color = if (primary) OsPalette.accent.copy(alpha = 0.22f) else Color.Transparent
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (action.enabled) chrome.content else chrome.content.copy(alpha = 0.42f),
                modifier = Modifier.size(if (primary) 30.dp else 24.dp)
            )
        }
    }
}

@Composable
private fun PlayerQuickChip(
    text: String,
    description: String,
    active: Boolean,
    enabled: Boolean,
    minHeight: Dp,
    onClick: () -> Unit
) {
    val chrome = osPlayerChrome()
    Surface(
        modifier = Modifier
            .heightIn(min = minHeight)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                if (!enabled) disabled()
                contentDescription = description
            },
        shape = RoundedCornerShape(12.dp),
        color = if (active) OsPalette.accent.copy(alpha = 0.28f) else chrome.pillContainer,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (active) OsPalette.accent else OsPalette.accent.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text,
                color = if (enabled) chrome.content else chrome.content.copy(alpha = 0.42f),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlayerToolTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { if (!enabled) disabled() },
        shape = MaterialTheme.shapes.small,
        color = if (enabled) OsPalette.surface else OsPalette.disabledSurface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (enabled) OsPalette.border else OsPalette.divider
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
                .padding(horizontal = OsSpacing.md, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (enabled) OsPalette.accent else OsPalette.disabledContent
            )
            Spacer(Modifier.width(OsSpacing.sm))
            Column {
                Text(
                    title,
                    color = if (enabled) OsPalette.textPrimary else OsPalette.disabledContent,
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    subtitle,
                    color = if (enabled) OsPalette.textMuted else OsPalette.disabledContent,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PlayerSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Aurora3Sheet(
        visible = true,
        onDismiss = onDismiss,
        title = title,
        content = content
    )
}

@Composable
private fun SubtitleSheet(
    ui: PlayerUiState,
    selectedVideo: LibraryVideo?,
    onPickSubtitle: () -> Unit,
    onSubtitleAppearance: (SubtitleAppearance) -> Unit,
    onSubtitleOffsetChange: (Int) -> Unit,
    onApplySubtitleOffset: () -> Unit
) {
    AutoSubtitlePanel(
        selectedVideo = selectedVideo,
        onChanged = {},
        onTranscriptGenerated = {}
    )
    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Column(Modifier.padding(OsSpacing.md), verticalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(OsIconography.subtitles, contentDescription = null, tint = OsPalette.accent)
                Column(Modifier.weight(1f).padding(start = OsSpacing.sm)) {
                    Text("زیرنویس جداگانه", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Text(
                        ui.subtitleUri?.lastPathSegment?.substringAfterLast('/')?.take(80)
                            ?: "SRT، VTT، ASS/SSA یا TTML",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (ui.subtitleSource != null) {
                    Text(
                        ui.subtitleSource.extension.uppercase(),
                        color = OsPalette.accent,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            OsPrimaryButton(
                text = when {
                    ui.isValidatingSubtitle -> "در حال بررسی فایل…"
                    ui.subtitleUri == null -> "افزودن زیرنویس از گوشی"
                    else -> "تغییر فایل زیرنویس"
                },
                onClick = onPickSubtitle,
                enabled = !ui.isValidatingSubtitle,
                modifier = Modifier.fillMaxWidth(),
                icon = OsIconography.subtitles
            )
        }
    }
    SubtitleAppearanceSettings(
        appearance = ui.subtitleAppearance,
        onChange = onSubtitleAppearance,
        onReset = { onSubtitleAppearance(SubtitleAppearance.DEFAULT) }
    )
    if (ui.subtitleUri != null && ui.supportsTimingOffset) {
        SubtitleTimingCard(
            offsetMs = ui.subtitleOffsetMs,
            isApplying = ui.isApplyingSubtitleOffset,
            onChange = onSubtitleOffsetChange,
            onApply = onApplySubtitleOffset
        )
    } else if (ui.subtitleUri != null) {
        Text(
            "تنظیم زمان برای فایل‌های SRT و VTT فعال است. ASS/SSA و TTML توسط Media3 رندر می‌شوند و این کنترل برای آن‌ها در دسترس نیست.",
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun VideoSurface(
    player: Player,
    ui: PlayerUiState,
    onSeekGesture: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSurfaceTap: () -> Unit = {}
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            OsGesturePlayerView(
                context = context,
                targetPlayer = player,
                onSeekGesture = { message -> onSeekGesture(message) }
            ).apply {
                this.player = player
                // Compose owns every visible control; the native controller would duplicate
                // them and keep its own independent visibility state.
                useController = false
                resizeMode = ui.resizeMode
                isInteractionLocked = ui.controlsLocked
                allowSwipeSeek = ui.gestureMode.allowsSwipeSeek
                allowVerticalGestures = ui.gestureMode.allowsVerticalGestures
                allowDoubleTapSeek = ui.gestureMode.allowsDoubleTapSeek
                keepScreenOn = ScreenOnPolicy.shouldKeepScreenOn(
                    preferenceEnabled = ui.keepScreenOn,
                    isPlaying = ui.playback.isPlaying,
                    isBuffering = ui.playback.isBuffering,
                    hasEnded = ui.playback.hasEnded
                )
                applySubtitleAppearance(ui.subtitleAppearance)
                this.onSurfaceTap = onSurfaceTap
            }
        },
        update = { view ->
            view.player = player
            view.useController = false
            view.resizeMode = ui.resizeMode
            view.isInteractionLocked = ui.controlsLocked
            view.allowSwipeSeek = ui.gestureMode.allowsSwipeSeek
            view.allowVerticalGestures = ui.gestureMode.allowsVerticalGestures
            view.allowDoubleTapSeek = ui.gestureMode.allowsDoubleTapSeek
            view.keepScreenOn = ScreenOnPolicy.shouldKeepScreenOn(
                preferenceEnabled = ui.keepScreenOn,
                isPlaying = ui.playback.isPlaying,
                isBuffering = ui.playback.isBuffering,
                hasEnded = ui.playback.hasEnded
            )
            view.applySubtitleAppearance(ui.subtitleAppearance)
            view.onSurfaceTap = onSurfaceTap
        },
        // Detach the PlayerView from the long-lived MediaController when the surface leaves
        // composition (portrait↔fullscreen, PiP). Otherwise every switch leaves the old
        // PlayerView registered as a listener on the controller — a growing listener leak.
        onRelease = { view -> view.player = null }
    )
}

@Composable
private fun FullscreenPlayer(
    player: Player,
    ui: PlayerUiState,
    showOverlay: Boolean,
    onSurfaceTap: () -> Unit,
    onInteraction: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleLock: () -> Unit,
    onResize: (Int) -> Unit,
    onOrientation: (PlayerOrientationMode) -> Unit,
    onExitFullscreen: () -> Unit,
    onSeekGesture: (String) -> Unit,
    sheetHost: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val chrome = osPlayerChrome()
    Box(modifier = modifier.fillMaxSize().background(chrome.backdrop)) {
        VideoSurface(
            player = player,
            ui = ui,
            onSeekGesture = onSeekGesture,
            onSurfaceTap = onSurfaceTap,
            modifier = Modifier.fillMaxSize()
        )
        if (ui.isAudioOnly) {
            AudioStage(ui = ui, modifier = Modifier.fillMaxSize())
        }
        if (ui.seekFeedback != null) {
            Box(
                modifier = Modifier.align(Alignment.Center)
                    .clip(RoundedCornerShape(18.dp))
                    .background(OsPalette.scrim)
                    .padding(horizontal = 22.dp, vertical = 14.dp)
            ) {
                Text(ui.seekFeedback, color = chrome.content, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            Row(
                modifier = Modifier.padding(OsSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onExitFullscreen,
                    modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
                ) {
                    Icon(OsIconography.back, contentDescription = OsA11y.label(OsActionId.FULLSCREEN_EXIT), tint = chrome.content)
                }
                Text(
                    ui.displayName,
                    color = chrome.content,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            // Keep the lock/unlock control reachable even when the rest of the overlay is hidden.
            visible = showOverlay || ui.controlsLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            com.path.player.feature.player.PlaybackOverlayActions(
                mediaTitle = ui.displayName,
                controlsLocked = ui.controlsLocked,
                resizeMode = ui.resizeMode,
                orientationMode = ui.orientationMode,
                onResizeModeChange = { onInteraction(); onResize(it) },
                onOrientationModeChange = { onInteraction(); onOrientation(it) },
                onToggleLock = { onInteraction(); onToggleLock() },
                onExitFullscreen = onExitFullscreen,
                modifier = Modifier.padding(OsSpacing.sm)
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(chrome.scrimTop, chrome.scrimBottom)
                        )
                    )
            ) {
                PlaybackProgressPanel(
                    positionMs = ui.playback.positionMs,
                    durationMs = ui.playback.durationMs,
                    isPlaying = ui.playback.isPlaying,
                    isBuffering = ui.playback.isBuffering,
                    onSeek = { onInteraction(); onSeek(it) },
                    onTogglePlayback = { onInteraction(); onTogglePlay() },
                    modifier = Modifier.padding(horizontal = OsSpacing.sm),
                    showPlayPause = false
                )
                PlayerQuickControlRow(
                    controls = quickControlsFor(ui),
                    isPlaying = ui.playback.isPlaying,
                    controlScale = ui.controlScale,
                    onPlayPause = { onInteraction(); onTogglePlay() },
                    onRewind = { onInteraction(); onSeekBy(-ui.seekStepMs) },
                    onForward = { onInteraction(); onSeekBy(ui.seekStepMs) },
                    onSpeedClick = onOpenSpeed,
                    onSubtitleClick = onOpenSubtitles
                )
            }
        }
        if (showOverlay) {
            PlayerToolsChevron(
                onClick = onOpenTools,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(OsSpacing.md)
            )
        }
        sheetHost()
    }
}

@Composable
private fun SubtitleTimingCard(
    offsetMs: Int,
    isApplying: Boolean,
    onChange: (Int) -> Unit,
    onApply: () -> Unit
) {
    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "هماهنگی زمان زیرنویس",
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    OsBidiText.isolateLtr((if (offsetMs > 0) "+" else "") + "$offsetMs ms"),
                    color = OsPalette.accent,
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Slider(
                value = offsetMs.toFloat(),
                onValueChange = { onChange(it.toInt()) },
                valueRange = SubtitleDelayPolicy.MIN_OFFSET_MS.toFloat()..SubtitleDelayPolicy.MAX_OFFSET_MS.toFloat(),
                steps = 79
            )
            Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { onChange(SubtitleDelayPolicy.step(offsetMs, -250)) },
                    enabled = offsetMs > SubtitleDelayPolicy.MIN_OFFSET_MS
                ) { Text("− ۲۵۰") }
                OutlinedButton(
                    onClick = { onChange(SubtitleDelayPolicy.step(offsetMs, 250)) },
                    enabled = offsetMs < SubtitleDelayPolicy.MAX_OFFSET_MS
                ) { Text("+ ۲۵۰") }
                Spacer(Modifier.weight(1f))
                OsPrimaryButton(
                    text = if (isApplying) "در حال اعمال…" else "اعمال",
                    onClick = onApply,
                    enabled = !isApplying
                )
            }
            Text(
                "مثبت: نمایش دیرتر • منفی: نمایش زودتر • بازه: ±۱۰ ثانیه. یک نسخهٔ موقت با زمان اصلاح‌شده ساخته می‌شود و فایل اصلی دست‌نخورده می‌ماند.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}


@Composable
private fun SleepTimerPanel(
    activeOption: SleepTimerOption?,
    activeLabel: String?,
    onSelect: (SleepTimerOption) -> Unit,
    onCancel: () -> Unit
) {
    Text(
        "پخش بعد از زمان انتخاب‌شده به‌آرامی متوقف می‌شود تا باتری و خواب تو حفظ شود.",
        color = OsPalette.textMuted,
        style = MaterialTheme.typography.bodySmall
    )
    SleepTimerOption.entries.chunked(2).forEach { rowOptions ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)
        ) {
            rowOptions.forEach { option ->
                Box(Modifier.weight(1f)) {
                    OsFilterChip(
                        text = option.label,
                        selected = option == activeOption,
                        onClick = { onSelect(option) }
                    )
                }
            }
            if (rowOptions.size == 1) {
                Spacer(Modifier.weight(1f))
            }
        }
    }
    if (activeOption != null) {
        Text(
            activeLabel ?: "تایمر خواب فعال است",
            color = OsPalette.accent,
            style = MaterialTheme.typography.bodySmall
        )
        OsSecondaryButton(
            text = "لغو تایمر خواب",
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
