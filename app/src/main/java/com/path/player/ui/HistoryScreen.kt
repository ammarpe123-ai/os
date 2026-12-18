package com.path.player.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.designsystem.LocalOsDensity
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.library.LibraryVideo
import com.path.player.ui.components.OsEmptyState
import com.path.player.ui.components.OsProgressBar
import com.path.player.ui.components.AuroraPageHeader
import com.path.player.ui.components.OsThumbnail
import com.path.player.ui.components.progressFraction
import java.util.Calendar

private enum class HistoryBucket(val label: String) {
    TODAY("امروز"),
    YESTERDAY("دیروز"),
    EARLIER("پیش‌تر")
}

private fun bucketOf(lastPlayedAt: Long, now: Long): HistoryBucket {
    val startOfToday = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val startOfYesterday = startOfToday - 24L * 60L * 60L * 1_000L
    return when {
        lastPlayedAt >= startOfToday -> HistoryBucket.TODAY
        lastPlayedAt >= startOfYesterday -> HistoryBucket.YESTERDAY
        else -> HistoryBucket.EARLIER
    }
}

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
    val density = LocalOsDensity.current
    var confirmClear by remember { mutableStateOf(false) }
    val videoByUri = remember(videos) { videos.associateBy { it.uri } }
    val grouped = remember(history) {
        val now = System.currentTimeMillis()
        history.groupBy { bucketOf(it.lastPlayedAt, now) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding(density),
            end = OsDimens.screenPadding(density),
            top = 14.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            AuroraPageHeader(
                eyebrow = "AURORA HISTORY",
                title = "تاریخچهٔ تماشا",
                subtitle = if (history.isEmpty()) "هنوز چیزی تماشا نکرده‌ای" else "${OsNumbers.count(history.size)} ویدیوی اخیر",
                onBack = onBack
            )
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
            HistoryBucket.entries.forEach { bucket ->
                val entries = grouped[bucket].orEmpty()
                if (entries.isNotEmpty()) {
                    item(key = "bucket-${bucket.name}") {
                        Text(
                            bucket.label,
                            color = OsPalette.accent,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(entries, key = { "history-${it.uri}" }) { entry ->
                        HistoryEntryRow(
                            entry = entry,
                            video = videoByUri[entry.uri],
                            onResume = { onResume(entry) },
                            onRemove = { onRemove(entry.uri) }
                        )
                    }
                }
            }
            item {
                TextButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("پاک‌کردن همهٔ تاریخچه", color = OsPalette.error)
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("پاک‌کردن همهٔ تاریخچه؟") },
            text = {
                Text(
                    "همهٔ تاریخچهٔ پخش و در صورت وجود، نسخهٔ قرنطینه‌شدهٔ آن حذف می‌شود. " +
                        "این کار برگشت‌پذیر نیست و سایر داده‌های برنامه را تغییر نمی‌دهد."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClear()
                }) { Text("پاک کن", color = OsPalette.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun HistoryEntryRow(
    entry: MediaLibraryEntry,
    video: LibraryVideo?,
    onResume: () -> Unit,
    onRemove: () -> Unit
) {
    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onResume),
        shape = MaterialTheme.shapes.medium,
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            if (video != null) {
                OsThumbnail(video = video, modifier = Modifier.width(108.dp).height(62.dp))
            } else {
                Surface(
                    modifier = Modifier.width(108.dp).height(62.dp),
                    shape = MaterialTheme.shapes.small,
                    color = OsPalette.surfaceRaised
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Movie, contentDescription = null, tint = OsPalette.textMuted)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    entry.displayName,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (entry.durationMs > 0L) {
                        "ادامه از ${OsBidiText.clock(entry.lastPositionMs)} از ${OsBidiText.clock(entry.durationMs)}"
                    } else {
                        "ویدیوی اخیر"
                    },
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1
                )
                OsProgressBar(progressFraction(entry.lastPositionMs, entry.durationMs))
                if (video == null) {
                    Text(
                        "این فایل در کتابخانهٔ فعلی پیدا نشد؛ ممکن است پوشه یا دسترسی تغییر کرده باشد.",
                        color = OsPalette.warning,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = "ادامهٔ پخش", tint = OsPalette.accent)
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "حذف از تاریخچه", tint = OsPalette.textMuted)
                }
            }
        }
    }
}
