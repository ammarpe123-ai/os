package com.path.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.designsystem.LocalOsDensity
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.designsystem.osAccentBrush
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.library.LibraryVideo
import com.path.player.studio.asr.TranscriptionService
import com.path.player.studio.asr.TranscriptionUiState
import com.path.player.ui.components.OsEmptyState
import com.path.player.ui.components.OsMediaGridCard
import com.path.player.ui.components.OsProgressBar
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsThumbnail
import com.path.player.ui.components.formatFileSize
import com.path.player.ui.components.progressFraction

@Composable
internal fun HomeScreen(
    state: LibraryUiState,
    player: PlayerUiState,
    onOpenDestination: (OsMainDestination) -> Unit,
    onChooseVideo: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenHistory: () -> Unit,
    onTogglePlay: () -> Unit,
    onResume: (MediaLibraryEntry) -> Unit,
    onPlay: (LibraryVideo) -> Unit,
    onScanDevice: () -> Unit,
    onChooseFolder: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (LibraryVideo) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onboardingVisible: Boolean,
    onDismissOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalOsDensity.current
    val context = LocalContext.current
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
    val latestVideo = remember(latestHistory, state.videos) {
        latestHistory?.let { entry -> state.videos.firstOrNull { it.uri == entry.uri } }
    }
    val progressByUri = remember(state.history) { state.history.associateBy { it.uri } }
    val recentlyAdded = remember(state.videos) {
        state.videos.sortedByDescending { it.lastModified }.take(12)
    }
    val favoriteVideos = remember(state.favoriteVideos) { state.favoriteVideos.take(12) }
    val folders = remember(state.videos) {
        FolderBrowseModel.group(state.videos, showHidden = false)
            .sortedByDescending { it.videos.size }
            .take(4)
    }

    val transcriptionState by TranscriptionService.state.collectAsState()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = padding, end = padding, top = 14.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(OsDimens.sectionGap(density))
    ) {
        item {
            HomeHeader(
                videoCount = state.videos.size,
                playlistCount = state.playlists.size,
                onSearch = { onOpenDestination(OsMainDestination.LIBRARY) },
                onSettings = { onOpenDestination(OsMainDestination.SETTINGS) }
            )
        }

        if (onboardingVisible) {
            item {
                OnboardingCard(
                    onDismiss = onDismissOnboarding,
                    onStart = {
                        onDismissOnboarding()
                        onOpenDestination(OsMainDestination.LIBRARY)
                    }
                )
            }
        }

        item {
            HeroCard(
                player = player,
                latestHistory = latestHistory,
                latestVideo = latestVideo,
                onOpenPlayer = onOpenPlayer,
                onTogglePlay = onTogglePlay,
                onResume = onResume,
                onChooseVideo = onChooseVideo
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxWidth()) {
                QuickAction(
                    icon = Icons.Outlined.Refresh,
                    label = if (state.isDeviceScanning) "در حال اسکن" else "اسکن دستگاه",
                    onClick = onScanDevice,
                    modifier = Modifier.weight(1f)
                )
                QuickAction(
                    icon = Icons.Outlined.FolderOpen,
                    label = "پوشه",
                    onClick = onChooseFolder,
                    modifier = Modifier.weight(1f)
                )
                QuickAction(
                    icon = Icons.Outlined.AutoAwesome,
                    label = "استودیو",
                    onClick = { onOpenDestination(OsMainDestination.STUDIO) },
                    modifier = Modifier.weight(1f)
                )
                QuickAction(
                    icon = Icons.Outlined.History,
                    label = "اخیر",
                    onClick = onOpenHistory,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val activeTranscription = transcriptionState as? TranscriptionUiState.Running
        if (activeTranscription != null) {
            item {
                ActiveProcessingCard(
                    percent = (activeTranscription.progress * 100f).toInt().coerceIn(0, 100),
                    words = activeTranscription.words,
                    onOpenStudio = { onOpenDestination(OsMainDestination.STUDIO) }
                )
            }
        }

        if (state.deviceErrorMessage != null) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = OsPalette.error.copy(alpha = if (OsPalette.isDark) 0.14f else 0.08f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.error.copy(alpha = 0.35f))
                ) {
                    Text(
                        state.deviceErrorMessage,
                        color = OsPalette.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (state.history.isNotEmpty()) {
            item {
                OsSectionHeader(
                    title = "ادامهٔ تماشا",
                    eyebrow = "ادامه",
                    action = {
                        TextButton(onClick = onOpenHistory) {
                            Text("تاریخچه", color = OsPalette.accent)
                        }
                    }
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    items(state.history.take(10), key = { "home-history-${it.uri}" }) { entry ->
                        HistoryCard(
                            entry = entry,
                            video = progressByUri[entry.uri]?.let { state.videos.firstOrNull { v -> v.uri == entry.uri } },
                            onResume = { onResume(entry) },
                            onRemove = { onRemoveHistory(entry.uri) }
                        )
                    }
                }
            }
        }

        item {
            OsSectionHeader(
                title = "به‌تازگی اضافه شده",
                eyebrow = "تازه",
                action = {
                    TextButton(onClick = { onOpenDestination(OsMainDestination.LIBRARY) }) {
                        Text("همه", color = OsPalette.accent)
                    }
                }
            )
        }
        if (recentlyAdded.isEmpty()) {
            item {
                OsEmptyState(
                    icon = Icons.Outlined.VideoLibrary,
                    title = "هنوز ویدیویی در کتابخانه نیست",
                    message = "ویدیوهای گوشی را اسکن کن یا یک پوشه انتخاب کن. OS فقط فایل‌هایی را می‌بیند که به آن‌ها دسترسی بدهی.",
                    actionLabel = "اسکن کتابخانه",
                    onAction = onScanDevice
                )
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    items(recentlyAdded, key = { "recent-${it.uri}" }) { video ->
                        val history = progressByUri[video.uri]
                        OsMediaGridCard(
                            video = video,
                            progressFraction = history?.let { progressFraction(it.lastPositionMs, it.durationMs) } ?: 0f,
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

        if (folders.isNotEmpty()) {
            item {
                OsSectionHeader(
                    title = "پوشه‌ها",
                    eyebrow = "پوشه‌ها",
                    action = {
                        TextButton(onClick = { onOpenDestination(OsMainDestination.FOLDERS) }) {
                            Text("مدیریت", color = OsPalette.accent)
                        }
                    }
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    folders.forEach { folder ->
                        FolderPreviewRow(
                            name = folder.name,
                            count = folder.videos.size,
                            sizeBytes = folder.sizeBytes,
                            onClick = { onOpenDestination(OsMainDestination.FOLDERS) }
                        )
                    }
                }
            }
        }

        if (favoriteVideos.isNotEmpty()) {
            item {
                OsSectionHeader(
                    title = "علاقه‌مندی‌ها",
                    eyebrow = "علاقه‌مندی‌ها",
                    action = {
                        TextButton(onClick = { onOpenDestination(OsMainDestination.LIBRARY) }) {
                            Text("همه", color = OsPalette.accent)
                        }
                    }
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    items(favoriteVideos, key = { "fav-${it.uri}" }) { video ->
                        OsMediaGridCard(
                            video = video,
                            progressFraction = 0f,
                            isFavorite = true,
                            onClick = { onPlay(video) },
                            onToggleFavorite = { onToggleFavorite(video.uri) },
                            onAddToPlaylist = { onAddToPlaylist(video) },
                            modifier = Modifier.width(196.dp)
                        )
                    }
                }
            }
        }

        if (state.playlists.isNotEmpty()) {
            item {
                OsSectionHeader(
                    title = "فهرست‌های پخش",
                    eyebrow = "فهرست‌ها",
                    action = {
                        TextButton(onClick = { onOpenDestination(OsMainDestination.PLAYLISTS) }) {
                            Text("مدیریت", color = OsPalette.accent)
                        }
                    }
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.playlists.take(3).forEach { playlist ->
                        OsSpatialSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onOpenDestination(OsMainDestination.PLAYLISTS) },
                            shape = MaterialTheme.shapes.medium,
                            depth = OsDepth.BASE,
                            color = OsPalette.card
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(38.dp).clip(CircleShape).background(OsPalette.accentContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.PlaylistPlay, contentDescription = null, tint = OsPalette.accent)
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(playlist.name, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${OsNumbers.count(playlist.videoUris.size)} ویدیو",
                                        color = OsPalette.textMuted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "OS پلیر • آفلاین‌محور • کتابخانهٔ تو، قواعد تو",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun HomeHeader(
    videoCount: Int,
    playlistCount: Int,
    onSearch: () -> Unit,
    onSettings: () -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    val gradient = if (OsPalette.isDark) {
        Brush.linearGradient(listOf(OsPalette.accentContainer, OsPalette.surfaceRaised, OsPalette.surfaceSunken))
    } else {
        Brush.linearGradient(listOf(OsPalette.accentContainer, OsPalette.surface, OsPalette.surfaceRaised))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(gradient, shape)
            .border(1.dp, OsPalette.glassBorder, shape)
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(osAccentBrush()),
                    contentAlignment = Alignment.Center
                ) {
                    Text("OS", color = OsPalette.onAccent, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "AURORA • OS 4.1",
                        color = OsPalette.accent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("پلیر OS", color = OsPalette.textPrimary, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                HeaderActionButton(Icons.Outlined.Search, "جست‌وجو در کتابخانه", onSearch)
                Spacer(Modifier.width(6.dp))
                HeaderActionButton(Icons.Outlined.Settings, "تنظیمات", onSettings)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroStatPill(Icons.Outlined.Movie, "${OsNumbers.count(videoCount)} ویدیو")
                HeroStatPill(Icons.AutoMirrored.Outlined.PlaylistPlay, "${OsNumbers.count(playlistCount)} فهرست")
                if (videoCount == 0) {
                    HeroStatPill(Icons.Outlined.AutoAwesome, "آمادهٔ شروع")
                }
            }
            Text(
                if (videoCount == 0) {
                    "کتابخانه‌ات را آمادهٔ تماشا کن؛ همه‌چیز روی همین گوشی می‌ماند."
                } else {
                    "کتابخانه‌ات، داستان‌هایت و ابزارهای هوشمند، یک‌جا و آفلاین."
                },
                color = OsPalette.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun HeaderActionButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(44.dp).clip(CircleShape)
            .background(OsPalette.surface.copy(alpha = 0.55f))
            .border(1.dp, OsPalette.glassBorder, CircleShape)
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
            Icon(icon, contentDescription = description, tint = OsPalette.accent, modifier = Modifier.size(21.dp))
        }
    }
}

@Composable
private fun HeroStatPill(icon: ImageVector, label: String) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(OsPalette.surface.copy(alpha = 0.5f))
            .border(1.dp, OsPalette.glassBorder, CircleShape)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = OsPalette.accent, modifier = Modifier.size(15.dp))
        Text(label, color = OsPalette.textPrimary, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun HeroCard(
    player: PlayerUiState,
    latestHistory: MediaLibraryEntry?,
    latestVideo: LibraryVideo?,
    onOpenPlayer: () -> Unit,
    onTogglePlay: () -> Unit,
    onResume: (MediaLibraryEntry) -> Unit,
    onChooseVideo: () -> Unit
) {
    val hasActive = player.hasMedia
    val fraction = progressFraction(player.playback.positionMs, player.playback.durationMs)
    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        depth = OsDepth.FLOATING,
        color = OsPalette.card
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(158.dp).background(
                if (OsPalette.isDark) {
                    Brush.linearGradient(
                        listOf(OsPalette.accentContainer, OsPalette.surfaceRaised, OsPalette.surfaceSunken)
                    )
                } else {
                    Brush.linearGradient(listOf(OsPalette.accentContainer, OsPalette.surface, OsPalette.surfaceRaised))
                }
            )
        ) {
            if (hasActive) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("در حال پخش", color = OsPalette.accent, style = MaterialTheme.typography.labelSmall)
                        Text(
                            player.displayName,
                            color = OsPalette.textPrimary,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(player.sourceDescription, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        OsProgressBar(fraction, height = 4)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                OsBidiText.clockPair(player.playback.positionMs, player.playback.durationMs),
                                color = OsPalette.textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.weight(1f))
                            Button(
                                onClick = onTogglePlay,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OsPalette.accentContainer,
                                    contentColor = OsPalette.accent
                                )
                            ) {
                                Icon(
                                    if (player.playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(if (player.playback.isPlaying) "توقف" else "پخش")
                            }
                            Spacer(Modifier.width(7.dp))
                            Button(
                                onClick = onOpenPlayer,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OsPalette.accent,
                                    contentColor = OsPalette.onAccent
                                )
                            ) { Text("بازکردن") }
                        }
                    }
                }
            } else if (latestHistory != null) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (latestVideo != null) {
                        OsThumbnail(video = latestVideo, modifier = Modifier.width(132.dp).height(76.dp))
                    } else {
                        Box(
                            modifier = Modifier.width(132.dp).height(76.dp).clip(MaterialTheme.shapes.small)
                                .background(OsPalette.surfaceRaised),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Movie, contentDescription = null, tint = OsPalette.accent)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("ادامهٔ تماشا", color = OsPalette.accent, style = MaterialTheme.typography.labelSmall)
                        Text(
                            latestHistory.displayName,
                            color = OsPalette.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "تا ${OsBidiText.clock(latestHistory.lastPositionMs)} تماشا شده",
                            color = OsPalette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OsProgressBar(progressFraction(latestHistory.lastPositionMs, latestHistory.durationMs))
                        Button(
                            onClick = { onResume(latestHistory) },
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OsPalette.accent,
                                contentColor = OsPalette.onAccent
                            )
                        ) { Text("ادامه") }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier.size(56.dp).clip(CircleShape).background(OsPalette.accentContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Movie, contentDescription = null, tint = OsPalette.accent, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("صفحهٔ تو، داستان تو", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "یک ویدیو انتخاب کن یا کتابخانه را اسکن کن",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onChooseVideo,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OsPalette.accent,
                            contentColor = OsPalette.onAccent
                        )
                    ) { Text("انتخاب ویدیو") }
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
        modifier = Modifier.width(214.dp).clip(MaterialTheme.shapes.medium).clickable(onClick = onResume),
        shape = MaterialTheme.shapes.medium,
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Column {
            Box {
                if (video != null) {
                    OsThumbnail(video = video, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f), cornerRadius = 0.dp)
                } else {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(150.dp).background(OsPalette.surfaceRaised),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Movie, contentDescription = null, tint = OsPalette.textMuted)
                    }
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(40.dp)
                        .clip(CircleShape).background(OsPalette.scrim)
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "حذف از تاریخچه",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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

@Composable
private fun FolderPreviewRow(
    name: String,
    count: Int,
    sizeBytes: Long,
    onClick: () -> Unit
) {
    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        depth = OsDepth.BASE,
        color = OsPalette.card
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(OsPalette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = OsPalette.accent, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(name, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "$count ویدیو • ${formatFileSize(sizeBytes)}",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun QuickAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OsSpatialSurface(
        modifier = modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = OsPalette.accent, modifier = Modifier.size(20.dp))
            Text(label, color = OsPalette.textSecondary, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun ActiveProcessingCard(
    percent: Int,
    words: Int,
    onOpenStudio: () -> Unit
) {
    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onOpenStudio),
        shape = MaterialTheme.shapes.medium,
        depth = OsDepth.ELEVATED,
        color = OsPalette.accentContainer,
        borderColor = OsPalette.accent.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = OsPalette.accent)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("رونویسی آفلاین در حال اجرا", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text("${OsNumbers.percent(percent)} • ${OsNumbers.count(words)} کلمه", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                OsProgressBar(fraction = percent / 100f, height = 4)
            }
            Text("استودیو", color = OsPalette.accent, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun OnboardingCard(
    onDismiss: () -> Unit,
    onStart: () -> Unit
) {
    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        depth = OsDepth.ELEVATED,
        color = OsPalette.card,
        borderColor = OsPalette.accent.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = OsPalette.accent
                )
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(
                        "شروع سریع OS 3.0",
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "سه نکته برای تجربهٔ بی‌اصطکاک",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "بستن راهنمای شروع", tint = OsPalette.textMuted)
                }
            }
            com.path.player.feature.onboarding.OnboardingModel.steps.take(3).forEach { step ->
                Row(verticalAlignment = Alignment.Top) {
                    Text("•", color = OsPalette.accent, style = MaterialTheme.typography.titleSmall)
                    Column(Modifier.padding(start = 8.dp)) {
                        Text(step.title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                        Text(
                            step.body,
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) {
                    Text("بعداً", color = OsPalette.textMuted)
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onStart,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OsPalette.accent,
                        contentColor = OsPalette.onAccent
                    )
                ) {
                    Text("شروع")
                }
            }
        }
    }
}
