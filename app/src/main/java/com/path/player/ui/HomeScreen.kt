package com.path.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.designsystem.LocalOsDensity
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpacing
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.feature.onboarding.OnboardingModel
import com.path.player.library.LibraryVideo
import com.path.player.os4.OsExperienceMode
import com.path.player.studio.asr.TranscriptionService
import com.path.player.studio.asr.TranscriptionUiState
import com.path.player.ui.aurora2.AuroraHeroMode
import com.path.player.ui.aurora2.EffortlessAction
import com.path.player.ui.aurora2.EffortlessActionId
import com.path.player.ui.aurora2.EffortlessHomeModel
import com.path.player.ui.aurora2.EffortlessHomeSnapshot
import com.path.player.ui.aurora2.EffortlessSectionId
import com.path.player.ui.components.AuroraActionTile
import com.path.player.ui.components.AuroraHeroCard
import com.path.player.ui.components.AuroraNotice
import com.path.player.ui.components.AuroraNoticeTone
import com.path.player.ui.components.AuroraSectionHeading
import com.path.player.ui.components.Os6CommandBar
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsIconAction
import com.path.player.ui.components.OsLoadingCard
import com.path.player.ui.components.OsMediaGridCard
import com.path.player.ui.components.OsPrimaryButton
import com.path.player.ui.components.OsProgressBar
import com.path.player.ui.components.OsSecondaryButton
import com.path.player.ui.components.OsThumbnail
import com.path.player.ui.components.progressFraction

/**
 * Player home, not a dashboard: one hero, one primary action, a quiet secondary row, and the
 * two shelves that carry real content. Everything rendered here comes from [EffortlessHomeModel].
 */
@Composable
internal fun HomeScreen(
    state: LibraryUiState,
    player: PlayerUiState,
    experienceMode: OsExperienceMode,
    onOpenDestination: (OsMainDestination) -> Unit,
    onChooseVideo: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenHistory: () -> Unit,
    onResume: (MediaLibraryEntry) -> Unit,
    onPlay: (LibraryVideo) -> Unit,
    onScanDevice: () -> Unit,
    onChooseFolder: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (LibraryVideo) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onboardingVisible: Boolean,
    onDismissOnboarding: () -> Unit,
    onOpenIntelligence: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalOsDensity.current
    val padding = OsDimens.screenPadding(density)
    val gap = OsDimens.cardGap(density)

    val latestHistory = remember(state.history) {
        state.history.firstOrNull { entry ->
            val fraction = progressFraction(entry.lastPositionMs, entry.durationMs)
            fraction in 0f..0.98f
        } ?: state.history.firstOrNull()
    }
    val resumeIsComplete = remember(latestHistory) {
        latestHistory?.let { entry ->
            progressFraction(entry.lastPositionMs, entry.durationMs) >= 0.98f
        } == true
    }
    val progressByUri = remember(state.history) { state.history.associateBy { it.uri } }
    val recentlyAdded = remember(state.videos) {
        state.videos.sortedByDescending { it.lastModified }.take(12)
    }
    val plan = remember(state.videos, state.history, state.isDeviceScanning, player, experienceMode, onboardingVisible, latestHistory, resumeIsComplete) {
        EffortlessHomeModel.plan(
            EffortlessHomeSnapshot(
                videoCount = state.videos.size,
                historyCount = state.history.size,
                isScanning = state.isDeviceScanning,
                hasActiveMedia = player.hasMedia,
                activeTitle = player.displayName,
                activeSubtitle = player.sourceDescription,
                activeProgress = progressFraction(player.playback.positionMs, player.playback.durationMs),
                resumeTitle = latestHistory?.displayName.orEmpty(),
                resumeSubtitle = latestHistory
                    ?.let { "ادامه از ${OsBidiText.clock(it.lastPositionMs)}" }
                    .orEmpty(),
                resumeProgress = latestHistory
                    ?.let { progressFraction(it.lastPositionMs, it.durationMs) }
                    ?: 0f,
                resumeIsComplete = resumeIsComplete,
                toolsVisible = OsNavigationModel.overflowFor(experienceMode)
                    .contains(OsMainDestination.STUDIO),
                onboardingCompleted = !onboardingVisible
            )
        )
    }
    val heroUri = when (plan.hero.mode) {
        AuroraHeroMode.NOW_PLAYING -> player.mediaUri?.toString()
        AuroraHeroMode.RESUME -> latestHistory?.uri
        AuroraHeroMode.EMPTY -> null
    }
    val continueUris = remember(state.history, heroUri) {
        EffortlessHomeModel.continueRow(state.history.map { it.uri }, heroUri)
    }

    val transcriptionState by TranscriptionService.state.collectAsState()
    val activeTranscription = transcriptionState as? TranscriptionUiState.Running

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = padding, end = padding, top = 14.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(OsDimens.sectionGap(density))
    ) {
        item {
            Os6PageHeader(
                eyebrow = OsIdentity.EYEBROW_HOME,
                title = "خانه",
                subtitle = if (state.videos.isEmpty()) {
                    "یک ویدیو باز کن؛ کتابخانه بعداً هم ساخته می‌شود."
                } else {
                    "ادامه بده یا یک ویدیوی تازه باز کن."
                },
                actions = {
                    OsIconAction(
                        icon = Icons.Outlined.Search,
                        contentDescription = "جست‌وجوی هوشمند رسانه",
                        onClick = onOpenIntelligence
                    )
                    OsIconAction(
                        icon = Icons.Outlined.Settings,
                        contentDescription = "تنظیمات",
                        onClick = { onOpenDestination(OsMainDestination.SETTINGS) }
                    )
                }
            )
        }

        item {
            Os6CommandBar(
                hint = "جست‌وجوی هوشمند",
                supporting = if (state.videos.isEmpty()) {
                    "نام فیلم و دیالوگ‌ها، همه روی دستگاه"
                } else {
                    "در نام ${OsNumbers.count(state.videos.size)} ویدیو و دیالوگ‌های ذخیره‌شده"
                },
                onClick = onOpenIntelligence
            )
        }

        if (plan.showOnboarding) {
            item {
                HomeOnboardingCard(
                    onOpenVideo = onChooseVideo,
                    onChooseFolder = onChooseFolder,
                    onDismiss = onDismissOnboarding
                )
            }
        }

        item {
            AuroraHeroCard(
                hero = plan.hero.copy(primaryLabel = plan.primary.label),
                onPrimary = {
                    when (plan.primary.id) {
                        EffortlessActionId.OPEN_PLAYER -> onOpenPlayer()
                        EffortlessActionId.RESUME -> latestHistory?.let(onResume)
                        else -> onChooseVideo()
                    }
                }
            )
        }

        // Empty library: the hero already offers "open video", so only the two other real
        // next steps are added. With content, the quiet row carries open video/library/tools.
        val quickActions = if (plan.emptyActions.isNotEmpty()) plan.emptyActions else plan.secondary
        if (quickActions.isNotEmpty()) {
            item {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val showHints = maxWidth >= 420.dp
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        quickActions.forEach { action ->
                            AuroraActionTile(
                                icon = action.icon(),
                                label = action.label,
                                hint = if (showHints) action.hint else null,
                                onClick = {
                                    when (action.id) {
                                        EffortlessActionId.OPEN_VIDEO -> onChooseVideo()
                                        EffortlessActionId.CHOOSE_FOLDER -> onChooseFolder()
                                        EffortlessActionId.SCAN_DEVICE -> onScanDevice()
                                        EffortlessActionId.LIBRARY ->
                                            onOpenDestination(OsMainDestination.LIBRARY)
                                        EffortlessActionId.TOOLS ->
                                            onOpenDestination(OsMainDestination.STUDIO)
                                        else -> Unit
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        if (plan.emptyActions.isEmpty() && state.isDeviceScanning) {
            item { OsLoadingCard("در حال اسکن ویدیوهای دستگاه…") }
        }

        if (state.deviceErrorMessage != null) {
            item {
                AuroraNotice(
                    title = "اسکن دستگاه کامل نشد",
                    message = state.deviceErrorMessage,
                    tone = AuroraNoticeTone.ERROR,
                    actionLabel = "تلاش دوباره",
                    onAction = onScanDevice
                )
            }
        }

        if (activeTranscription != null) {
            item {
                AuroraNotice(
                    title = "رونویسی آفلاین در حال اجراست",
                    message = OsNumbers.percent((activeTranscription.progress * 100f).toInt().coerceIn(0, 100)) +
                        " • ${OsNumbers.count(activeTranscription.words)} کلمه",
                    actionLabel = "باز کردن ابزارها",
                    onAction = { onOpenDestination(OsMainDestination.STUDIO) }
                )
            }
        }

        plan.sections.firstOrNull { it.id == EffortlessSectionId.CONTINUE }?.let { section ->
            item {
                AuroraSectionHeading(
                    title = section.title,
                    eyebrow = section.eyebrow,
                    count = section.count,
                    actionLabel = section.actionLabel,
                    onAction = onOpenHistory
                )
            }
            item {
                val entries = continueUris.mapNotNull { uri ->
                    state.history.firstOrNull { it.uri == uri }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    items(entries, key = { "home-history-${it.uri}" }) { entry ->
                        HistoryCard(
                            entry = entry,
                            video = state.videos.firstOrNull { video -> video.uri == entry.uri },
                            onResume = { onResume(entry) },
                            onRemove = { onRemoveHistory(entry.uri) }
                        )
                    }
                }
            }
        }

        plan.sections.firstOrNull { it.id == EffortlessSectionId.RECENT }?.let { section ->
            item {
                AuroraSectionHeading(
                    title = section.title,
                    eyebrow = section.eyebrow,
                    count = section.count,
                    actionLabel = section.actionLabel,
                    onAction = { onOpenDestination(OsMainDestination.LIBRARY) }
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    items(recentlyAdded, key = { "recent-${it.uri}" }) { video ->
                        val history = progressByUri[video.uri]
                        OsMediaGridCard(
                            video = video,
                            progressFraction = history?.let {
                                progressFraction(it.lastPositionMs, it.durationMs)
                            } ?: 0f,
                            isFavorite = video.uri in state.favorites,
                            onClick = { onPlay(video) },
                            onToggleFavorite = { onToggleFavorite(video.uri) },
                            onAddToPlaylist = { onAddToPlaylist(video) },
                            modifier = Modifier.width(196.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun EffortlessAction.icon(): ImageVector = when (id) {
    EffortlessActionId.OPEN_VIDEO -> Icons.Outlined.Movie
    EffortlessActionId.LIBRARY -> Icons.Outlined.VideoLibrary
    EffortlessActionId.TOOLS -> Icons.Outlined.AutoAwesome
    EffortlessActionId.CHOOSE_FOLDER -> Icons.Outlined.FolderOpen
    EffortlessActionId.SCAN_DEVICE -> Icons.Outlined.Refresh
    EffortlessActionId.OPEN_PLAYER, EffortlessActionId.RESUME -> Icons.Outlined.Movie
}

@Composable
private fun HomeOnboardingCard(
    onOpenVideo: () -> Unit,
    onChooseFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    val plan = remember { OnboardingModel.homePlan }
    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        depth = OsDepth.ELEVATED,
        color = OsPalette.card,
        borderColor = OsPalette.accent.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier.padding(OsSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = OsPalette.accent)
                Column(Modifier.weight(1f).padding(start = OsSpacing.sm)) {
                    Text(
                        plan.title,
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        plan.body,
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "بستن راهنمای شروع",
                        tint = OsPalette.textMuted
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                OsPrimaryButton(
                    text = plan.primaryLabel,
                    onClick = onOpenVideo,
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Movie
                )
                OsSecondaryButton(
                    text = plan.secondaryLabel,
                    onClick = onChooseFolder,
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.FolderOpen
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    plan.privacyNote,
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
                ) {
                    Text("بعداً", color = OsPalette.textMuted)
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(
    entry: MediaLibraryEntry,
    video: LibraryVideo?,
    onResume: () -> Unit,
    onRemove: () -> Unit
) {
    val fraction = progressFraction(entry.lastPositionMs, entry.durationMs)
    OsSpatialSurface(
        modifier = Modifier
            .width(214.dp)
            .clip(MaterialTheme.shapes.medium)
            .semantics { contentDescription = "ادامهٔ ${entry.displayName}" },
        shape = MaterialTheme.shapes.medium,
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Column {
            Box {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onResume)
                ) {
                    if (video != null) {
                        OsThumbnail(
                            video = video,
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 0.dp
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize().background(OsPalette.surfaceRaised),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Movie,
                                contentDescription = null,
                                tint = OsPalette.textMuted
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(OsSpacing.xs)
                        .size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
                        .clip(CircleShape)
                        .background(OsPalette.scrim)
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "حذف از تاریخچه",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onResume)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(OsSpacing.xs)
            ) {
                Text(
                    entry.displayName,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "ادامه از ${OsBidiText.clock(entry.lastPositionMs)}",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1
                )
                OsProgressBar(fraction)
            }
        }
    }
}
