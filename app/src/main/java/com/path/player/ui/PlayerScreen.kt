package com.path.player.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import com.path.player.AudioStudioPanel
import com.path.player.AudioStudioSettings
import com.path.player.MediaPreflightPanel
import com.path.player.OsGesturePlayerView
import com.path.player.SubtitleAppearance
import com.path.player.applySubtitleAppearance
import com.path.player.designsystem.LocalOsMotion
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsGlassPanel
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsPalette
import com.path.player.feature.player.PlaybackProgressPanel
import com.path.player.feature.player.PlaybackRecoveryPolicy
import com.path.player.feature.player.PlaybackSpeedPanel
import com.path.player.feature.player.PlayerOrientationMode
import com.path.player.feature.player.SleepTimerOption
import com.path.player.feature.player.TrackOption
import com.path.player.feature.player.TrackSelectionPanel
import com.path.player.library.LibraryVideo
import com.path.player.ui.studio.AutoSubtitlePanel
import com.path.player.subtitles.SubtitleDelayPolicy
import com.path.player.ui.components.MediaTechnicalInfoCard
import com.path.player.ui.components.OsErrorCard
import com.path.player.ui.components.OsPrimaryButton
import com.path.player.ui.components.OsSecondaryButton
import com.path.player.ui.components.OsFilterChip

private enum class PlayerSheetKind { NONE, TOOLS, PLAYBACK, SPEED, TRACKS, SUBTITLES, AUDIO, DETAILS, SLEEP }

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
    onCreateSubtitles: () -> Unit,
    onSleepTimer: (com.path.player.feature.player.SleepTimerOption?) -> Unit,
    onProfile: (com.path.player.feature.player.PlaybackProfile) -> Unit,
    modifier: Modifier = Modifier,
    pipMode: Boolean = false
) {
    if (pipMode) {
        Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
            VideoSurface(player = player, ui = ui, onSeekGesture = onSeekGesture, modifier = Modifier.fillMaxSize())
        }
        return
    }
    if (ui.isFullscreen) {
        FullscreenPlayer(
            player = player,
            ui = ui,
            onToggleLock = onToggleLock,
            onResize = onResize,
            onOrientation = onOrientation,
            onExitFullscreen = onToggleFullscreen,
            onSeekGesture = onSeekGesture,
            onSleepTimer = onSleepTimer,
            modifier = modifier
        )
        return
    }

    var sheet by remember { mutableStateOf(PlayerSheetKind.NONE) }
    var menuOpen by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }

    LaunchedEffect(ui.mediaUri) { controlsVisible = true }
    val showOverlay = controlsVisible && !ui.controlsLocked

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(OsPalette.background)) {
        val landscape = maxWidth > maxHeight
        val videoHeight = if (landscape) maxHeight else maxWidth * 9f / 16f
        Column(Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(videoHeight)
                    .background(Color.Black)
            ) {
                VideoSurface(
                    player = player,
                    ui = ui,
                    onSeekGesture = onSeekGesture,
                    onControllerVisibilityChanged = { controlsVisible = it },
                    modifier = Modifier.fillMaxSize()
                )
                if (ui.seekFeedback != null) {
                    Box(
                        modifier = Modifier.align(Alignment.Center)
                            .clip(RoundedCornerShape(16.dp))
                            .background(OsPalette.scrim)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(ui.seekFeedback, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = showOverlay,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    PlayerTopOverlay(
                        title = ui.displayName,
                        isFavorite = isFavorite,
                        onBack = onBack,
                        onToggleFavorite = onToggleFavorite,
                        menuOpen = menuOpen,
                        onMenuOpen = { menuOpen = true },
                        onMenuDismiss = { menuOpen = false },
                        onPictureInPicture = onPictureInPicture,
                        onToggleFullscreen = onToggleFullscreen,
                        onAddToPlaylist = onAddToPlaylist,
                        onOpenPlayback = { sheet = PlayerSheetKind.PLAYBACK },
                        sleepTimerLabel = ui.sleepTimerLabel,
                        onOpenSleepTimer = { sheet = PlayerSheetKind.SLEEP }
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = showOverlay,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    PlayerControlRow(
                        isPlaying = ui.playback.isPlaying,
                        speed = ui.speed,
                        seekStepMs = ui.seekStepMs,
                        controlScale = if (ui.oneHandMode) {
                            com.path.player.feature.player.OsPlayerControlScale.LARGE
                        } else {
                            ui.controlScale
                        },
                        onTogglePlay = onTogglePlay,
                        onRewind = { onSeekBy(-ui.seekStepMs) },
                        onForward = { onSeekBy(ui.seekStepMs) },
                        onOpenSpeed = { sheet = PlayerSheetKind.SPEED },
                        onOpenTracks = { sheet = PlayerSheetKind.TRACKS },
                        onOpenSubtitles = { sheet = PlayerSheetKind.SUBTITLES },
                        onCreateSubtitles = onCreateSubtitles
                    )
                }
            }

            if (!ui.smartTimeline.isEmpty) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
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
                        onSeek = onSeek
                    )
                }
            }
            if (!landscape) {
                CompactNowPlaying(
                    ui = ui,
                    onOpenSheet = { sheet = it },
                    onCreateSubtitles = onCreateSubtitles
                )
            }
        }

        if (ui.error != null) {
            val errorCode = ui.errorCode
            val canRetry = errorCode != null && PlaybackRecoveryPolicy.canRetry(errorCode, ui.recoveryAttempts)
            Box(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = if (landscape) 76.dp else 12.dp)
            ) {
                OsErrorCard(
                    message = ui.error,
                    actionLabel = if (canRetry) "تلاش دوباره از همین موقعیت" else null,
                    onAction = if (canRetry) onRetry else null
                )
            }
        }

        when (sheet) {
            PlayerSheetKind.TOOLS -> PlayerSheet("ابزارهای پخش", { sheet = PlayerSheetKind.NONE }) {
                Text(
                    "تنظیمات لازم را انتخاب کن؛ هر بخش در همان صفحه باز می‌شود.",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerToolTile(
                        icon = Icons.Outlined.Speed,
                        title = "سرعت پخش",
                        subtitle = "پروفایل و ضریب",
                        modifier = Modifier.weight(1f)
                    ) { sheet = PlayerSheetKind.SPEED }
                    PlayerToolTile(
                        icon = Icons.Outlined.Audiotrack,
                        title = "ترک‌ها",
                        subtitle = "صدا و زیرنویس",
                        modifier = Modifier.weight(1f)
                    ) { sheet = PlayerSheetKind.TRACKS }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerToolTile(
                        icon = Icons.Outlined.Subtitles,
                        title = "زیرنویس",
                        subtitle = "ظاهر و هماهنگی",
                        modifier = Modifier.weight(1f)
                    ) { sheet = PlayerSheetKind.SUBTITLES }
                    PlayerToolTile(
                        icon = Icons.AutoMirrored.Outlined.VolumeUp,
                        title = "صدا",
                        subtitle = "اکولایزر و تقویت",
                        modifier = Modifier.weight(1f)
                    ) { sheet = PlayerSheetKind.AUDIO }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerToolTile(
                        icon = Icons.Outlined.Bedtime,
                        title = "تایمر خواب",
                        subtitle = "توقف خودکار",
                        modifier = Modifier.weight(1f)
                    ) { sheet = PlayerSheetKind.SLEEP }
                    PlayerToolTile(
                        icon = Icons.Outlined.Info,
                        title = "جزئیات",
                        subtitle = "فرمت و پیش‌بررسی",
                        modifier = Modifier.weight(1f)
                    ) { sheet = PlayerSheetKind.DETAILS }
                }
            }
            PlayerSheetKind.PLAYBACK -> PlayerSheet("پخش", { sheet = PlayerSheetKind.NONE }) {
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
                        modifier = Modifier.padding(top = 4.dp)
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
                            Icon(Icons.Outlined.SkipPrevious, contentDescription = "قبلی", tint = OsPalette.textMuted)
                        }
                        Text(
                            "صف پخش: ${OsNumbers.count(ui.queueIndex + 1)} از ${OsNumbers.count(ui.queueSize)}",
                            color = OsPalette.accent,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onNext, enabled = ui.queueIndex < ui.queueSize - 1) {
                            Icon(Icons.Outlined.SkipNext, contentDescription = "بعدی", tint = OsPalette.textMuted)
                        }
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
            PlayerSheetKind.SPEED -> PlayerSheet("سرعت پخش", { sheet = PlayerSheetKind.NONE }) {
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
            PlayerSheetKind.TRACKS -> PlayerSheet("ترک‌های صدا و زیرنویس", { sheet = PlayerSheetKind.NONE }) {
                TrackSelectionPanel(
                    audioTracks = ui.audioTracks,
                    subtitleTracks = ui.subtitleTracks,
                    onSelectAudio = onSelectAudio,
                    onSelectSubtitle = onSelectSubtitle,
                    onDisableSubtitles = onDisableSubtitles,
                    onResetAutomatic = onResetTracks
                )
            }
            PlayerSheetKind.SUBTITLES -> PlayerSheet("زیرنویس", { sheet = PlayerSheetKind.NONE }) {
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
            PlayerSheetKind.AUDIO -> PlayerSheet("صدا", { sheet = PlayerSheetKind.NONE }) {
                AudioStudioPanel(
                    settings = ui.audioStudioSettings,
                    bands = ui.audioStudioBands,
                    equalizerAvailable = ui.equalizerAvailable,
                    bassBoostAvailable = ui.bassBoostAvailable,
                    loudnessAvailable = ui.loudnessAvailable,
                    onSettingsChange = onAudioStudio
                )
            }
            PlayerSheetKind.DETAILS -> PlayerSheet("جزئیات فنی", { sheet = PlayerSheetKind.NONE }) {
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
            PlayerSheetKind.SLEEP -> PlayerSheet("تایمر خواب", { sheet = PlayerSheetKind.NONE }) {
                SleepTimerPanel(
                    activeOption = ui.sleepTimerOption,
                    activeLabel = ui.sleepTimerLabel,
                    onSelect = {
                        onSleepTimer(it)
                        sheet = PlayerSheetKind.NONE
                    },
                    onCancel = {
                        onSleepTimer(null)
                        sheet = PlayerSheetKind.NONE
                    }
                )
            }
            PlayerSheetKind.NONE -> Unit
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
    onToggleFullscreen: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenPlayback: () -> Unit,
    sleepTimerLabel: String?,
    onOpenSleepTimer: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color(0x00000000))))
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت", tint = Color.White)
        }
        Text(
            title,
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
        )
        if (sleepTimerLabel != null) {
            Text(
                "خواب",
                color = OsPalette.accent,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xAA11111A))
                    .clickable(onClick = onOpenSleepTimer)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            )
        }
        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
            Icon(
                if (isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = if (isFavorite) "حذف از علاقه‌مندی‌ها" else "افزودن به علاقه‌مندی‌ها",
                tint = if (isFavorite) OsPalette.accent else Color.White
            )
        }
        Box {
            IconButton(onClick = onMenuOpen, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
                Icon(Icons.Outlined.MoreVert, contentDescription = "گزینه‌های بیشتر", tint = Color.White)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = onMenuDismiss) {
                DropdownMenuItem(
                    text = { Text("پنل پخش") },
                    leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                    onClick = { onMenuDismiss(); onOpenPlayback() }
                )
                DropdownMenuItem(
                    text = { Text(if (sleepTimerLabel != null) "تایمر خواب • $sleepTimerLabel" else "تایمر خواب") },
                    leadingIcon = { Icon(Icons.Outlined.Bedtime, contentDescription = null) },
                    onClick = { onMenuDismiss(); onOpenSleepTimer() }
                )
                DropdownMenuItem(
                    text = { Text("افزودن به فهرست پخش") },
                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    onClick = { onMenuDismiss(); onAddToPlaylist() }
                )
                DropdownMenuItem(
                    text = { Text("پنجرهٔ شناور") },
                    leadingIcon = { Icon(Icons.Outlined.PictureInPictureAlt, contentDescription = null) },
                    onClick = { onMenuDismiss(); onPictureInPicture() }
                )
                DropdownMenuItem(
                    text = { Text("تمام صفحه") },
                    leadingIcon = { Icon(Icons.Filled.Fullscreen, contentDescription = null) },
                    onClick = { onMenuDismiss(); onToggleFullscreen() }
                )
            }
        }
    }
}

@Composable
private fun PlayerControlRow(
    isPlaying: Boolean,
    speed: Float,
    seekStepMs: Long,
    controlScale: com.path.player.feature.player.OsPlayerControlScale,
    onTogglePlay: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenTracks: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onCreateSubtitles: () -> Unit
) {
    val targetSize = (OsLayoutMetrics.MIN_TOUCH_TARGET_DP * controlScale.factor).dp
    val seekLabel = OsBidiText.isolateLtr((seekStepMs / 1000L).toString())
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0x00000000), Color(0xCC000000))))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onTogglePlay, modifier = Modifier.weight(1f).height(targetSize)) {
            Icon(
                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "توقف" else "پخش",
                tint = Color.White
            )
        }
        IconButton(onClick = onRewind, modifier = Modifier.weight(1f).height(targetSize)) {
            Icon(Icons.Outlined.FastRewind, contentDescription = "عقب رفتن $seekLabel ثانیه", tint = Color.White)
        }
        IconButton(onClick = onForward, modifier = Modifier.weight(1f).height(targetSize)) {
            Icon(Icons.Outlined.FastForward, contentDescription = "جلو رفتن $seekLabel ثانیه", tint = Color.White)
        }
        IconButton(onClick = onOpenSpeed, modifier = Modifier.weight(1f).height(targetSize)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Speed, contentDescription = "سرعت پخش", tint = Color.White)
                Spacer(Modifier.width(2.dp))
                Text(OsBidiText.isolateLtr("${speed}×"), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
        IconButton(onClick = onOpenTracks, modifier = Modifier.weight(1f).height(targetSize)) {
            Icon(Icons.Outlined.Audiotrack, contentDescription = "ترک‌ها", tint = Color.White)
        }
        IconButton(onClick = onOpenSubtitles, modifier = Modifier.weight(1f).height(targetSize)) {
            Icon(Icons.Outlined.Subtitles, contentDescription = "زیرنویس", tint = Color.White)
        }
        IconButton(onClick = onCreateSubtitles, modifier = Modifier.weight(1f).height(targetSize)) {
            Icon(Icons.Outlined.Mic, contentDescription = "ساخت زیرنویس خودکار", tint = Color.White)
        }
    }
}

@Composable
private fun CompactNowPlaying(
    ui: PlayerUiState,
    onOpenSheet: (PlayerSheetKind) -> Unit,
    onCreateSubtitles: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.horizontalGradient(listOf(OsPalette.accentContainer, OsPalette.card))
                )
                .padding(horizontal = 14.dp, vertical = 11.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "AURORA PLAYBACK",
                        color = OsPalette.accent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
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
                    OsBidiText.clockPair(ui.playback.positionMs, ui.playback.durationMs),
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
        OutlinedButton(
            onClick = onCreateSubtitles,
            enabled = ui.mediaUri != null,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small
        ) {
            Icon(Icons.Outlined.Mic, contentDescription = null, tint = OsPalette.accent)
            Spacer(Modifier.width(6.dp))
            Text("ساخت زیرنویس خودکار برای همین ویدیو", color = OsPalette.textPrimary)
        }
        if (ui.sleepTimerLabel != null) {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                    .clickable { onOpenSheet(PlayerSheetKind.SLEEP) },
                shape = MaterialTheme.shapes.small,
                color = OsPalette.accentContainer
            ) {
                Text(
                    ui.sleepTimerLabel,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable { onOpenSheet(PlayerSheetKind.TOOLS) },
            shape = MaterialTheme.shapes.small,
            color = OsPalette.surface
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Tune, contentDescription = null, tint = OsPalette.accent)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("ابزارهای پخش", color = OsPalette.textPrimary, style = MaterialTheme.typography.labelLarge)
                    Text(
                        buildString {
                            append("سرعت ")
                            append(OsBidiText.isolateLtr("${ui.speed}×"))
                            append(if (ui.subtitleUri != null) " • زیرنویس روشن" else " • زیرنویس خاموش")
                            ui.sleepTimerLabel?.let { append(" • ").append(it) }
                        },
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(Icons.Outlined.MoreVert, contentDescription = "باز کردن ابزارهای پخش", tint = OsPalette.textSecondary)
            }
        }
    }
}

@Composable
private fun PlayerToolTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clip(MaterialTheme.shapes.small).clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = OsPalette.surface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = OsPalette.accent)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.labelLarge)
                Text(
                    subtitle,
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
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
    val motion = LocalOsMotion.current
    Box(
        modifier = Modifier.fillMaxSize().background(OsPalette.scrim).clickable(onClick = onDismiss)
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visible = true,
            enter = if (motion.animated) slideInVertically(initialOffsetY = { it }) + fadeIn() else fadeIn(),
            exit = if (motion.animated) slideOutVertically(targetOffsetY = { it }) + fadeOut() else fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            OsGlassPanel(
                modifier = Modifier.fillMaxWidth().clickable(onClick = {}),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(38.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(OsPalette.glassBorder)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            title,
                            color = OsPalette.textPrimary,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Text("بستن", color = OsPalette.accent, style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp))
                    }
                    content()
                }
            }
        }
    }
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
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Subtitles, contentDescription = null, tint = OsPalette.accent)
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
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
                icon = Icons.Outlined.Subtitles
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
    onControllerVisibilityChanged: (Boolean) -> Unit = {}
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
                useController = !ui.controlsLocked
                resizeMode = ui.resizeMode
                isInteractionLocked = ui.controlsLocked
                allowSwipeSeek = ui.gestureMode.allowsSwipeSeek
                allowVerticalGestures = ui.gestureMode.allowsVerticalGestures
                allowDoubleTapSeek = ui.gestureMode.allowsDoubleTapSeek
                keepScreenOn = ui.keepScreenOn
                controllerShowTimeoutMs = if (ui.autoHideControls) 4_000 else 0
                applySubtitleAppearance(ui.subtitleAppearance)
                this.onControllerVisibilityChanged = onControllerVisibilityChanged
            }
        },
        update = { view ->
            view.player = player
            view.useController = !ui.controlsLocked
            view.resizeMode = ui.resizeMode
            view.isInteractionLocked = ui.controlsLocked
            view.allowSwipeSeek = ui.gestureMode.allowsSwipeSeek
            view.allowVerticalGestures = ui.gestureMode.allowsVerticalGestures
            view.allowDoubleTapSeek = ui.gestureMode.allowsDoubleTapSeek
            view.keepScreenOn = ui.keepScreenOn
            view.controllerShowTimeoutMs = if (ui.autoHideControls) 4_000 else 0
            view.applySubtitleAppearance(ui.subtitleAppearance)
            view.onControllerVisibilityChanged = onControllerVisibilityChanged
        }
    )
}

@Composable
private fun FullscreenPlayer(
    player: Player,
    ui: PlayerUiState,
    onToggleLock: () -> Unit,
    onResize: (Int) -> Unit,
    onOrientation: (PlayerOrientationMode) -> Unit,
    onExitFullscreen: () -> Unit,
    onSeekGesture: (String) -> Unit,
    onSleepTimer: (com.path.player.feature.player.SleepTimerOption?) -> Unit,
    modifier: Modifier = Modifier
) {
    var sleepOpen by remember { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        VideoSurface(
            player = player,
            ui = ui,
            onSeekGesture = onSeekGesture,
            modifier = Modifier.fillMaxSize()
        )
        if (ui.seekFeedback != null) {
            Box(
                modifier = Modifier.align(Alignment.Center)
                    .clip(RoundedCornerShape(18.dp))
                    .background(OsPalette.scrim)
                    .padding(horizontal = 22.dp, vertical = 14.dp)
            ) {
                Text(ui.seekFeedback, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        }
        com.path.player.feature.player.PlaybackOverlayActions(
            mediaTitle = ui.displayName,
            controlsLocked = ui.controlsLocked,
            resizeMode = ui.resizeMode,
            orientationMode = ui.orientationMode,
            onResizeModeChange = onResize,
            onOrientationModeChange = onOrientation,
            onToggleLock = onToggleLock,
            onExitFullscreen = onExitFullscreen,
            modifier = Modifier.align(Alignment.TopEnd)
        )
        if (!ui.controlsLocked) {
            Row(
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { sleepOpen = true },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Outlined.Bedtime, contentDescription = "تایمر خواب", tint = Color.White)
                }
                if (ui.sleepTimerLabel != null) {
                    Text(
                        ui.sleepTimerLabel,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xAA11111A))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        if (sleepOpen) {
            PlayerSheet("تایمر خواب", { sleepOpen = false }) {
                SleepTimerPanel(
                    activeOption = ui.sleepTimerOption,
                    activeLabel = ui.sleepTimerLabel,
                    onSelect = {
                        onSleepTimer(it)
                        sleepOpen = false
                    },
                    onCancel = {
                        onSleepTimer(null)
                        sleepOpen = false
                    }
                )
            }
        }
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
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { onChange(offsetMs - 250) },
                    enabled = offsetMs > SubtitleDelayPolicy.MIN_OFFSET_MS
                ) { Text("− ۲۵۰") }
                OutlinedButton(
                    onClick = { onChange(offsetMs + 250) },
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
            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
