package com.path.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Subtitles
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import com.path.player.AudioStudioPanel
import com.path.player.AudioStudioSettings
import com.path.player.MediaPreflightPanel
import com.path.player.OsGesturePlayerView
import com.path.player.SubtitleAppearance
import com.path.player.applySubtitleAppearance
import com.path.player.designsystem.LocalOsDensity
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.feature.player.PlaybackOverlayActions
import com.path.player.feature.player.PlaybackProgressPanel
import com.path.player.feature.player.PlaybackRecoveryPolicy
import com.path.player.feature.player.PlaybackSpeedPanel
import com.path.player.feature.player.PlayerOrientationMode
import com.path.player.feature.player.TrackOption
import com.path.player.feature.player.TrackSelectionPanel
import com.path.player.feature.player.formatPlaybackTime
import com.path.player.subtitles.SubtitleDelayPolicy
import com.path.player.ui.components.MediaTechnicalInfoCard
import com.path.player.ui.components.OsErrorCard
import com.path.player.ui.components.OsFilterChip
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsTopBar

private enum class PlayerTab(val label: String) {
    PLAYBACK("پخش"),
    TRACKS("ترک‌ها"),
    SUBTITLES("زیرنویس"),
    AUDIO("صدا"),
    DETAILS("جزئیات")
}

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
    modifier: Modifier = Modifier,
    pipMode: Boolean = false
) {
    if (pipMode) {
        Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
            VideoSurface(
                player = player,
                ui = ui,
                onSeekGesture = onSeekGesture,
                modifier = Modifier.fillMaxSize()
            )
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
            modifier = modifier
        )
        return
    }

    var tab by remember { mutableIntStateOf(PlayerTab.PLAYBACK.ordinal) }
    var menuOpen by remember { mutableStateOf(false) }
    val density = LocalOsDensity.current

    Column(modifier = modifier.fillMaxSize()) {
        OsTopBar(
            title = ui.displayName,
            subtitle = ui.sourceDescription,
            onBack = onBack,
            actions = {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                    Icon(
                        if (isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (isFavorite) "حذف از علاقه‌مندی‌ها" else "افزودن به علاقه‌مندی‌ها",
                        tint = if (isFavorite) OsPalette.accent else OsPalette.textMuted
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "گزینه‌های بیشتر", tint = OsPalette.textMuted)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("افزودن به فهرست پخش") },
                            leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onAddToPlaylist()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("پنجرهٔ شناور") },
                            leadingIcon = { Icon(Icons.Outlined.PictureInPictureAlt, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onPictureInPicture()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("تمام صفحه") },
                            leadingIcon = { Icon(Icons.Filled.Fullscreen, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onToggleFullscreen()
                            }
                        )
                    }
                }
            }
        )

        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)
        ) {
            VideoSurface(
                player = player,
                ui = ui,
                onSeekGesture = onSeekGesture,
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
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            PlayerTab.entries.forEach { entry ->
                OsFilterChip(
                    text = when (entry) {
                        PlayerTab.PLAYBACK -> "${entry.label} • ${OsBidiText.isolateLtr("${ui.speed}×")}"
                        PlayerTab.SUBTITLES -> if (ui.subtitleUri != null) "${entry.label} • ✓" else entry.label
                        else -> entry.label
                    },
                    selected = tab == entry.ordinal,
                    onClick = { tab = entry.ordinal }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = OsDimens.screenPadding(density),
                end = OsDimens.screenPadding(density),
                top = 6.dp,
                bottom = 40.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (ui.error != null) {
                item {
                    val errorCode = ui.errorCode
                    val canRetry = errorCode != null &&
                        PlaybackRecoveryPolicy.canRetry(errorCode, ui.recoveryAttempts)
                    OsErrorCard(
                        message = ui.error,
                        actionLabel = if (canRetry) "تلاش دوباره از همین موقعیت" else null,
                        onAction = if (canRetry) onRetry else null
                    )
                }
            }
            when (PlayerTab.entries[tab]) {
                PlayerTab.PLAYBACK -> {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = OsPalette.card,
                            border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PlaybackProgressPanel(
                                    positionMs = ui.playback.positionMs,
                                    durationMs = ui.playback.durationMs,
                                    isPlaying = ui.playback.isPlaying,
                                    isBuffering = ui.playback.isBuffering,
                                    onSeek = onSeek,
                                    onTogglePlayback = onTogglePlay
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { onSeekBy(-10_000) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Outlined.FastRewind, contentDescription = "ده ثانیه عقب", tint = OsPalette.textPrimary)
                                    }
                                    IconButton(onClick = { onSeekBy(-33) }, enabled = !ui.playback.isPlaying, modifier = Modifier.size(48.dp)) {
                                        Text("−۱", color = if (ui.playback.isPlaying) OsPalette.textMuted else OsPalette.textSecondary)
                                    }
                                    Button(
                                        onClick = onTogglePlay,
                                        shape = MaterialTheme.shapes.small,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = OsPalette.accent,
                                            contentColor = OsPalette.onAccent
                                        )
                                    ) {
                                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(if (ui.playback.isPlaying) "توقف" else "پخش")
                                    }
                                    IconButton(onClick = { onSeekBy(33) }, enabled = !ui.playback.isPlaying, modifier = Modifier.size(48.dp)) {
                                        Text("+۱", color = if (ui.playback.isPlaying) OsPalette.textMuted else OsPalette.textSecondary)
                                    }
                                    IconButton(onClick = { onSeekBy(10_000) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Outlined.FastForward, contentDescription = "ده ثانیه جلو", tint = OsPalette.textPrimary)
                                    }
                                }
                                if (ui.queueSize > 1) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = onPrevious, enabled = ui.queueIndex > 0) {
                                            Icon(Icons.Outlined.SkipPrevious, contentDescription = "قبلی", tint = OsPalette.textMuted)
                                        }
                                        Text(
                                            "صف پخش: ${OsBidiText.isolateLtr("${ui.queueIndex + 1}")} از ${OsBidiText.isolateLtr("${ui.queueSize}")}",
                                            color = OsPalette.accent,
                                            style = MaterialTheme.typography.bodySmall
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
                        }
                    }
                    item {
                        PlaybackSpeedPanel(selectedSpeed = ui.speed, onSpeedSelected = onSpeed)
                    }
                }

                PlayerTab.TRACKS -> {
                    item {
                        TrackSelectionPanel(
                            audioTracks = ui.audioTracks,
                            subtitleTracks = ui.subtitleTracks,
                            onSelectAudio = onSelectAudio,
                            onSelectSubtitle = onSelectSubtitle,
                            onDisableSubtitles = onDisableSubtitles,
                            onResetAutomatic = onResetTracks
                        )
                    }
                }

                PlayerTab.SUBTITLES -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = OsPalette.card,
                            border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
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
                                Button(
                                    onClick = onPickSubtitle,
                                    enabled = !ui.isValidatingSubtitle,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = OsPalette.accent,
                                        contentColor = OsPalette.onAccent
                                    )
                                ) {
                                    Text(
                                        when {
                                            ui.isValidatingSubtitle -> "در حال بررسی فایل…"
                                            ui.subtitleUri == null -> "افزودن زیرنویس از گوشی"
                                            else -> "تغییر فایل زیرنویس"
                                        }
                                    )
                                }
                                Text(
                                    "فایل قبل از اتصال بررسی می‌شود. فرمت و محتوای فایل باید با هم بخوانند.",
                                    color = OsPalette.textMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    item {
                        SubtitleAppearanceSettings(
                            appearance = ui.subtitleAppearance,
                            onChange = onSubtitleAppearance,
                            onReset = { onSubtitleAppearance(SubtitleAppearance.DEFAULT) }
                        )
                    }
                    if (ui.subtitleUri != null && ui.supportsTimingOffset) {
                        item {
                            SubtitleTimingCard(
                                offsetMs = ui.subtitleOffsetMs,
                                isApplying = ui.isApplyingSubtitleOffset,
                                onChange = onSubtitleOffsetChange,
                                onApply = onApplySubtitleOffset
                            )
                        }
                    } else if (ui.subtitleUri != null) {
                        item {
                            Text(
                                "تنظیم زمان برای فایل‌های SRT و VTT فعال است. ASS/SSA و TTML توسط Media3 رندر می‌شوند و این کنترل برای آن‌ها در دسترس نیست.",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                PlayerTab.AUDIO -> {
                    item {
                        AudioStudioPanel(
                            settings = ui.audioStudioSettings,
                            bands = ui.audioStudioBands,
                            equalizerAvailable = ui.equalizerAvailable,
                            bassBoostAvailable = ui.bassBoostAvailable,
                            loudnessAvailable = ui.loudnessAvailable,
                            onSettingsChange = onAudioStudio
                        )
                    }
                }

                PlayerTab.DETAILS -> {
                    item {
                        MediaPreflightPanel(
                            report = ui.preflightReport,
                            loading = ui.preflightLoading,
                            error = ui.preflightError
                        )
                    }
                    item {
                        MediaTechnicalInfoCard(
                            mediaName = ui.displayName,
                            videoFormat = ui.videoFormat,
                            audioFormat = ui.audioFormat,
                            durationMs = ui.playback.durationMs.takeIf { it > 0L }
                        )
                    }
                    item {
                        Text(
                            "پخش از سرویس MediaSession اندروید استفاده می‌کند. با بسته‌شدن صفحه، پخش در پس‌زمینه ادامه می‌یابد مگر اینکه سیستم آن را متوقف کند.",
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoSurface(
    player: Player,
    ui: PlayerUiState,
    onSeekGesture: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            OsGesturePlayerView(context, player) { message -> onSeekGesture(message) }.apply {
                this.player = player
                useController = !ui.controlsLocked
                resizeMode = ui.resizeMode
                isInteractionLocked = ui.controlsLocked
                applySubtitleAppearance(ui.subtitleAppearance)
            }
        },
        update = { view ->
            view.player = player
            view.useController = !ui.controlsLocked
            view.resizeMode = ui.resizeMode
            view.isInteractionLocked = ui.controlsLocked
            view.applySubtitleAppearance(ui.subtitleAppearance)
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
    modifier: Modifier = Modifier
) {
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
        PlaybackOverlayActions(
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
    }
}

@Composable
private fun SubtitleTimingCard(
    offsetMs: Int,
    isApplying: Boolean,
    onChange: (Int) -> Unit,
    onApply: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = OsPalette.card,
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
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
                Button(
                    onClick = onApply,
                    enabled = !isApplying,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OsPalette.accent,
                        contentColor = OsPalette.onAccent
                    )
                ) {
                    Text(if (isApplying) "در حال اعمال…" else "اعمال")
                }
            }
            Text(
                "مثبت: نمایش دیرتر • منفی: نمایش زودتر • بازه: ±۱۰ ثانیه. یک نسخهٔ موقت با زمان اصلاح‌شده ساخته می‌شود و فایل اصلی دست‌نخورده می‌ماند.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
