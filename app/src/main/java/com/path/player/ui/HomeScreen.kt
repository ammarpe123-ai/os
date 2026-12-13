package com.path.player.ui

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.feature.player.formatPlaybackTime
import com.path.player.library.LibraryVideo
import com.path.player.ui.components.OsEmptyState
import com.path.player.ui.components.OsHistoryRow
import com.path.player.ui.components.OsMediaGridCard
import com.path.player.ui.components.OsProgressBar
import com.path.player.ui.components.OsSectionHeader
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
    modifier: Modifier = Modifier
) {
    val latestHistory = state.history.firstOrNull()
    val latestVideo = remember(latestHistory, state.videos) {
        latestHistory?.let { entry -> state.videos.firstOrNull { it.uri == entry.uri } }
    }
    val progressByUri = remember(state.history) { state.history.associateBy { it.uri } }
    val recentlyAdded = remember(state.videos) { state.videos.sortedByDescending { it.lastModified }.take(12) }
    val favoriteVideos = remember(state.favoriteVideos) { state.favoriteVideos.take(12) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding,
            end = OsDimens.screenPadding,
            top = 18.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            HomeHeader(
                videoCount = state.videos.size,
                playlistCount = state.playlists.size,
                onSearch = { onOpenDestination(OsMainDestination.LIBRARY) }
            )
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
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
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
                    icon = Icons.AutoMirrored.Outlined.PlaylistPlay,
                    label = "فهرست‌ها",
                    onClick = { onOpenDestination(OsMainDestination.PLAYLISTS) },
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

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard("${state.videos.size}", "ویدیو", Modifier.weight(1f))
                StatCard("${state.favorites.size}", "علاقه‌مندی", Modifier.weight(1f))
                StatCard("${state.playlists.size}", "فهرست", Modifier.weight(1f))
            }
        }

        if (state.deviceErrorMessage != null) {
            item {
                Text(
                    state.deviceErrorMessage,
                    color = OsPalette.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        item {
            OsSectionHeader(
                title = "به‌تازگی اضافه شده",
                eyebrow = "NEW",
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
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                    contentPadding = PaddingValues(horizontal = 1.dp)
                ) {
                    items(recentlyAdded, key = { it.uri }) { video ->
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

        if (favoriteVideos.isNotEmpty()) {
            item {
                OsSectionHeader(
                    title = "علاقه‌مندی‌ها",
                    eyebrow = "FAVORITES",
                    action = {
                        TextButton(onClick = { onOpenDestination(OsMainDestination.LIBRARY) }) {
                            Text("همه", color = OsPalette.accent)
                        }
                    }
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    items(favoriteVideos, key = { it.uri }) { video ->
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
                    eyebrow = "PLAYLISTS",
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
                        Surface(
                            modifier = Modifier.fillMaxWidth()
                                .clickable { onOpenDestination(OsMainDestination.PLAYLISTS) },
                            shape = RoundedCornerShape(14.dp),
                            color = OsPalette.surface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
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
                                    Text("${playlist.videoUris.size} ویدیو", color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
                                }
                                Icon(Icons.AutoMirrored.Outlined.PlaylistPlay, contentDescription = null, tint = OsPalette.textMuted)
                            }
                        }
                    }
                }
            }
        }

        if (state.history.isNotEmpty()) {
            item {
                OsSectionHeader(
                    title = "ادامهٔ تماشا",
                    eyebrow = "RECENT",
                    action = {
                        TextButton(onClick = onOpenHistory) {
                            Text("تاریخچه", color = OsPalette.accent)
                        }
                    }
                )
            }
            items(state.history.take(4), key = { "history-${it.uri}" }) { entry ->
                OsHistoryRow(
                    title = entry.displayName,
                    subtitle = if (entry.durationMs > 0L) {
                        "ادامه از ${formatPlaybackTime(entry.lastPositionMs)} از ${formatPlaybackTime(entry.durationMs)}"
                    } else {
                        "ویدیوی اخیر"
                    },
                    progressFraction = progressFraction(entry.lastPositionMs, entry.durationMs),
                    onResume = { onResume(entry) },
                    onRemove = { onRemoveHistory(entry.uri) }
                )
            }
            item {
                TextButton(onClick = onClearHistory, modifier = Modifier.fillMaxWidth()) {
                    Text("پاک‌کردن تاریخچه", color = OsPalette.textMuted)
                }
            }
        }

        item {
            Text(
                "OS PLAYER • OFFLINE FIRST • YOUR LIBRARY, YOUR RULES",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun HomeHeader(videoCount: Int, playlistCount: Int, onSearch: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(50.dp).clip(RoundedCornerShape(17.dp)).background(
                Brush.linearGradient(listOf(Color(0xFFE0D6FF), OsPalette.accentPressed))
            ),
            contentAlignment = Alignment.Center
        ) {
            Text("OS", color = Color(0xFF11101A), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("OS PLAYER", color = OsPalette.textPrimary, style = MaterialTheme.typography.headlineSmall)
            Text(
                if (videoCount == 0) "کتابخانه‌ات را آمادهٔ تماشا کن" else "$videoCount ویدیو • $playlistCount فهرست پخش",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Box(
            modifier = Modifier.clip(CircleShape).background(OsPalette.surface)
                .clickable(onClick = onSearch).padding(10.dp)
        ) {
            Icon(Icons.Outlined.Search, contentDescription = "جست‌وجو", tint = OsPalette.accent)
        }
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0D111A)),
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(
                Brush.linearGradient(
                    listOf(Color(0xFF2B2345), Color(0xFF111722), Color(0xFF080A10))
                )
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
                                "${formatPlaybackTime(player.playback.positionMs)} / ${formatPlaybackTime(player.playback.durationMs)}",
                                color = OsPalette.textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.weight(1f))
                            FilledTonalButton(onClick = onTogglePlay) {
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
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OsPalette.accent,
                                    contentColor = OsPalette.background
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
                        com.path.player.ui.components.OsThumbnail(
                            video = latestVideo,
                            modifier = Modifier.width(132.dp).height(76.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier.width(132.dp).height(76.dp).clip(RoundedCornerShape(12.dp))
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
                            "تا ${formatPlaybackTime(latestHistory.lastPositionMs)} تماشا شده",
                            color = OsPalette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OsProgressBar(progressFraction(latestHistory.lastPositionMs, latestHistory.durationMs))
                        Button(
                            onClick = { onResume(latestHistory) },
                            colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.background)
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
                    Text("YOUR SCREEN. YOUR STORY.", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "یک ویدیو انتخاب کن یا کتابخانه را اسکن کن",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onChooseVideo) { Text("انتخاب ویدیو") }
                }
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
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = OsPalette.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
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
private fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = OsPalette.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, color = OsPalette.accent, style = MaterialTheme.typography.titleLarge)
            Text(label, color = OsPalette.textMuted, style = MaterialTheme.typography.labelMedium)
        }
    }
}
