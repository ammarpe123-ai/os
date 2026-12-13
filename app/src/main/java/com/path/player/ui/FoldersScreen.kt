package com.path.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.library.LibraryVideo
import com.path.player.ui.components.OsEmptyState
import com.path.player.ui.components.OsErrorCard
import com.path.player.ui.components.OsLoadingCard
import com.path.player.ui.components.OsMediaListRow
import com.path.player.ui.components.OsScreenHeader
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsStatusPill
import com.path.player.ui.components.progressFraction

@Composable
internal fun FoldersScreen(
    state: LibraryUiState,
    onScanDevice: () -> Unit,
    onChooseFolder: () -> Unit,
    onRescanFolder: () -> Unit,
    onClearFolder: () -> Unit,
    onPlay: (LibraryVideo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (LibraryVideo) -> Unit,
    modifier: Modifier = Modifier
) {
    val historyByUri = androidx.compose.runtime.remember(state.history) { state.history.associateBy { it.uri } }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding,
            end = OsDimens.screenPadding,
            top = 18.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OsScreenHeader(
                title = "پوشه‌ها و حافظه",
                subtitle = "دسترسی رسانه را شفاف و محدود نگه دار"
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = OsPalette.card),
                border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(CircleShape).background(OsPalette.accentContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Storage, contentDescription = null, tint = OsPalette.accent)
                        }
                        Spacer(Modifier.padding(start = 10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("کتابخانهٔ رسانهٔ دستگاه", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (state.deviceAccessGranted) "دسترسی رسانه فعال است" else "دسترسی رسانه داده نشده",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        OsStatusPill(
                            text = if (state.deviceAccessGranted) "فعال" else "نیازمند اجازه",
                            icon = if (state.deviceAccessGranted) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                            positive = state.deviceAccessGranted
                        )
                    }
                    Text(
                        if (state.deviceAccessGranted) {
                            "OS فقط ویدیوهای قابل‌دسترسی در MediaStore را می‌خواند. با Android 14 ممکن است فقط موارد انتخاب‌شده دیده شوند."
                        } else {
                            "برای پیدا کردن خودکار ویدیوها، اجازهٔ دسترسی به ویدیوها را بده. در غیر این صورت می‌توانی یک پوشه را دستی انتخاب کنی."
                        },
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = onScanDevice,
                        enabled = !state.isDeviceScanning,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.background)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.padding(start = 7.dp))
                        Text(
                            when {
                                state.isDeviceScanning -> "در حال اسکن ویدیوهای دستگاه…"
                                state.deviceAccessGranted -> "اسکن دوبارهٔ دستگاه"
                                else -> "اجازه و اسکن ویدیوهای دستگاه"
                            }
                        )
                    }
                    if (state.isDeviceIndexLoading) OsLoadingCard("در حال بازیابی فهرست ذخیره‌شده…")
                    if (state.deviceErrorMessage != null) {
                        OsErrorCard(state.deviceErrorMessage, actionLabel = "تلاش دوباره", onAction = onScanDevice)
                    }
                    if (state.storageStatus != null) {
                        Text(state.storageStatus, color = OsPalette.accent, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = OsPalette.card),
                border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(CircleShape).background(OsPalette.accentContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = OsPalette.accent)
                        }
                        Spacer(Modifier.padding(start = 10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("پوشهٔ انتخابی", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleMedium)
                            Text(
                                state.folderUri?.lastPathSegment?.substringAfterLast(':')?.takeIf { it.isNotBlank() }
                                    ?: "هنوز پوشه‌ای انتخاب نشده",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        "دسترسی Storage Access Framework فقط به همان پوشه و زیرپوشه‌هایی است که خودت انتخاب می‌کنی. این حالت برای فایل‌هایی است که MediaStore نشان نمی‌دهد.",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onChooseFolder,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = OsPalette.surfaceRaised, contentColor = OsPalette.accent)
                        ) { Text(if (state.folderSelected) "تغییر پوشه" else "انتخاب پوشه") }
                        if (state.folderSelected) {
                            OutlinedButton(
                                onClick = onRescanFolder,
                                enabled = !state.isFolderScanning,
                                shape = RoundedCornerShape(12.dp)
                            ) { Text(if (state.isFolderScanning) "در حال اسکن" else "بازخوانی") }
                        }
                    }
                    if (state.folderSelected) {
                        TextButton(onClick = onClearFolder) {
                            Text("حذف پوشه از OS", color = OsPalette.error)
                        }
                    }
                    if (state.folderErrorMessage != null) {
                        OsErrorCard(state.folderErrorMessage, actionLabel = "بازخوانی پوشه", onAction = onRescanFolder)
                    }
                    if (state.folderSelected && state.isFolderScanning) {
                        OsLoadingCard("در حال خواندن فایل‌های پوشه…")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OsSectionHeader(
                    title = "ویدیوهای پوشه",
                    eyebrow = "SAF",
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${state.folderVideos.size}",
                    color = OsPalette.accent,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        if (state.folderSelected && state.folderVideos.isEmpty() && !state.isFolderScanning) {
            item {
                OsEmptyState(
                    icon = Icons.Outlined.FolderOpen,
                    title = "ویدیویی در این پوشه پیدا نشد",
                    message = "پوشه را دوباره اسکن کن یا پوشهٔ دیگری انتخاب کن.",
                    actionLabel = "بازخوانی پوشه",
                    onAction = onRescanFolder
                )
            }
        } else if (!state.folderSelected) {
            item {
                OsEmptyState(
                    icon = Icons.Outlined.FolderOpen,
                    title = "پوشه‌ای انتخاب نشده",
                    message = "برای دسترسی مستقیم به فایل‌های یک پوشه، آن را از حافظهٔ گوشی انتخاب کن.",
                    actionLabel = "انتخاب پوشه",
                    onAction = onChooseFolder
                )
            }
        } else {
            items(state.folderVideos, key = { "folder-${it.uri}" }) { video ->
                val history = historyByUri[video.uri]
                OsMediaListRow(
                    video = video,
                    progressFraction = history?.let { progressFraction(it.lastPositionMs, it.durationMs) } ?: 0f,
                    isFavorite = video.uri in state.favorites,
                    onClick = { onPlay(video) },
                    onToggleFavorite = { onToggleFavorite(video.uri) },
                    onAddToPlaylist = { onAddToPlaylist(video) }
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = OsPalette.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = OsPalette.accent)
                    Text(
                        "پوشه‌های محافظت‌شده، حافظه‌های جداشده و فایل‌های خصوصی برنامه ممکن است قابل خواندن نباشند. OS محدودیت‌های سیستم را دور نمی‌زند.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
