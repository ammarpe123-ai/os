package com.path.player.ui.studio

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsSpacing
import com.path.player.studio.WatchSummary
import com.path.player.ui.components.Aurora3Dialog
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsDialogTone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.library.LibraryVideo
import com.path.player.studio.WatchAnalytics
import com.path.player.studio.WatchEvent
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun AnalyticsScreen(
    events: List<WatchEvent>,
    videos: List<LibraryVideo>,
    onClear: () -> Unit,
    onBack: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    val summary = remember(events) { WatchAnalytics.summarize(events, System.currentTimeMillis()) }
    val nameByUri = remember(videos) { videos.associate { it.uri to it.displayName } }
    val maxDay = remember(summary) { summary.daily.maxOfOrNull { it.watchedMs }?.coerceAtLeast(1L) ?: 1L }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding,
            end = OsDimens.screenPadding,
            top = 8.dp,
            bottom = 110.dp
        ),
        verticalArrangement = Arrangement.spacedBy(OsSpacing.md)
    ) {
        item { Os6PageHeader(eyebrow = OsIdentity.EYEBROW_STUDIO, title = "آمار تماشا", subtitle = "محاسبهٔ محلی زمان واقعی تماشا، بدون ارسال داده", onBack = onBack) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                WatchStatCard("امروز", summary.todayMs, Modifier.weight(1f))
                WatchStatCard("۷ روز", summary.last7DaysMs, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                WatchStatCard("۳۰ روز", summary.last30DaysMs, Modifier.weight(1f))
                WatchStatCard("کل", summary.totalMs, Modifier.weight(1f))
            }
        }
        if (summary.isEmpty) {
            item { StudioEmpty("هنوز زمان تماشایی ثبت نشده است. آمار فقط هنگام پخش واقعی و با فاصلهٔ زمانی معتبر افزایش می‌یابد.") }
        } else {
            item {
                StudioCard {
                    Text("روند ۱۴ روز اخیر", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    summary.daily.take(14).reversed().forEach { day ->
                        val date = LocalDate.ofEpochDay(day.epochDay)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                            Text(
                                date.format(DateTimeFormatter.ofPattern("MM-dd")),
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(48.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .background(OsPalette.surfaceRaised, RoundedCornerShape(5.dp))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((day.watchedMs.toFloat() / maxDay).coerceIn(0.02f, 1f))
                                        .height(10.dp)
                                        .background(OsPalette.accent, RoundedCornerShape(5.dp))
                                )
                            }
                            Text(
                                formatWatchDuration(day.watchedMs),
                                color = OsPalette.textSecondary,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(58.dp)
                            )
                        }
                    }
                }
            }
            item {
                StudioCard {
                    Text("بیشترین تماشا", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    summary.topMedia.forEach { item ->
                        Row(Modifier.fillMaxWidth().padding(vertical = OsSpacing.xxs), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                nameByUri[item.mediaUri] ?: item.mediaUri.takeLast(50),
                                color = OsPalette.textPrimary,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                formatWatchDuration(item.watchedMs),
                                color = OsPalette.accent,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("پاک‌کردن آمار تماشا", color = OsPalette.error)
                }
            }
        }
        item {
            Text(
                "زمان تماشا از نمونه‌های واقعی پخش با فاصلهٔ حداکثر ۵ ثانیه محاسبه می‌شود؛ پرش، توقف و وقفه‌های طولانی باعث تورم آمار نمی‌شوند.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    if (confirmClear) {
        Aurora3Dialog(
            title = "پاک‌کردن آمار تماشا؟",
            message = "همهٔ رکوردهای زمان تماشا حذف می‌شوند. تاریخچه و فایل‌های رسانه دست‌نخورده می‌مانند.",
            tone = OsDialogTone.DESTRUCTIVE,
            confirmLabel = "پاک کن",
            onConfirm = {
                confirmClear = false
                onClear()
            },
            dismissLabel = "انصراف",
            onDismiss = { confirmClear = false }
        )
    }
}

@Composable
private fun WatchStatCard(label: String, valueMs: Long, modifier: Modifier = Modifier) {
    OsSpatialSurface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        depth = OsDepth.BASE,
        color = OsPalette.card
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(OsSpacing.xs)
        ) {
            Text(label, color = OsPalette.textMuted, style = MaterialTheme.typography.labelSmall)
            Text(formatWatchDuration(valueMs), color = OsPalette.textPrimary, style = MaterialTheme.typography.titleLarge)
        }
    }
}

internal fun formatWatchDuration(milliseconds: Long): String {
    val totalMinutes = milliseconds.coerceAtLeast(0L) / 60_000L
    if (totalMinutes < 1L) return "کمتر از ۱ دقیقه"
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) {
        "${OsNumbers.count(hours)} ساعت ${OsNumbers.count(minutes)} دقیقه"
    } else {
        "${OsNumbers.count(minutes)} دقیقه"
    }
}
