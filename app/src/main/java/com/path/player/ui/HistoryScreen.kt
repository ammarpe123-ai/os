package com.path.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.feature.player.formatPlaybackTime
import com.path.player.library.LibraryVideo
import com.path.player.ui.components.OsEmptyState
import com.path.player.ui.components.OsHistoryRow
import com.path.player.ui.components.OsScreenHeader
import com.path.player.ui.components.progressFraction

@Composable
internal fun HistoryScreen(
    history: List<MediaLibraryEntry>,
    videos: List<LibraryVideo>,
    onResume: (MediaLibraryEntry) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val videoByUri = remember(videos) { videos.associateBy { it.uri } }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding,
            end = OsDimens.screenPadding,
            top = 12.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت", tint = OsPalette.textPrimary)
                }
                OsScreenHeader(
                    title = "تاریخچهٔ تماشا",
                    subtitle = if (history.isEmpty()) "هنوز چیزی تماشا نکرده‌ای" else "${history.size} ویدیوی اخیر",
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (history.isEmpty()) {
            item {
                OsEmptyState(
                    icon = Icons.Outlined.History,
                    title = "تاریخچه خالی است",
                    message = "وقتی ویدیویی را پخش کنی، آخرین جایگاه تماشا اینجا ذخیره می‌شود."
                )
            }
        } else {
            items(history, key = { it.uri }) { entry ->
                val video = videoByUri[entry.uri]
                androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OsHistoryRow(
                        title = entry.displayName,
                        subtitle = if (entry.durationMs > 0L) {
                            "ادامه از ${formatPlaybackTime(entry.lastPositionMs)} از ${formatPlaybackTime(entry.durationMs)}"
                        } else {
                            "ویدیوی اخیر"
                        },
                        progressFraction = progressFraction(entry.lastPositionMs, entry.durationMs),
                        onResume = { onResume(entry) },
                        onRemove = { onRemove(entry.uri) }
                    )
                    if (video == null) {
                        Text(
                            "این فایل در کتابخانهٔ فعلی پیدا نشد؛ ممکن است پوشه یا دسترسی تغییر کرده باشد.",
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }
            item {
                TextButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) {
                    Text("پاک‌کردن همهٔ تاریخچه", color = OsPalette.error)
                }
            }
        }
    }
}
