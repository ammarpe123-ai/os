package com.path.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsSpacing
import com.path.player.feature.player.SmartTimeline
import com.path.player.feature.player.formatPlaybackTime

/**
 * Seekable strip that shows chapters, silence spans, the resume point and the play head.
 * Every segment comes from the stored transcript; an empty timeline draws nothing, so the
 * player never pretends to know a structure it does not have.
 */
@Composable
internal fun SmartTimelineBar(
    timeline: SmartTimeline,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 22.dp
) {
    if (timeline.durationMs <= 0L) return
    val duration = timeline.durationMs
    val positionFraction = timeline.fraction(positionMs)
    val chapterColors = listOf(
        OsPalette.accent.copy(alpha = 0.24f),
        OsPalette.accent.copy(alpha = 0.12f)
    )
    val trackColor = OsPalette.surfaceRaised
    val silenceColor = OsPalette.textMuted.copy(alpha = 0.30f)
    val progressColor = OsPalette.accent.copy(alpha = 0.60f)
    val tickColor = OsPalette.border
    val resumeColor = OsPalette.warning
    val chapterCount = timeline.markers.size
    var widthPx by remember { mutableIntStateOf(0) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .semantics {
                contentDescription = "خط زمان هوشمند؛ ${OsNumbers.count(chapterCount)} فصل"
                progressBarRangeInfo = ProgressBarRangeInfo(positionFraction, 0f..1f)
                // TalkBack can scrub the timeline without a drag gesture.
                setProgress { target ->
                    onSeek((target.coerceIn(0f, 1f) * duration).toLong().coerceIn(0L, duration))
                    true
                }
            }
            .pointerInput(duration) {
                detectTapGestures { offset ->
                    if (widthPx > 0) {
                        val fraction = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                        onSeek((fraction * duration).toLong().coerceIn(0L, duration))
                    }
                }
            }
            .onSizeChanged { widthPx = it.width }
    ) {
        val w = size.width
        val h = size.height
        drawRect(color = trackColor, size = Size(w, h))

        if (timeline.markers.isNotEmpty()) {
            timeline.markers.forEachIndexed { index, marker ->
                val start = marker.positionMs
                val end = timeline.markers.getOrNull(index + 1)?.positionMs ?: duration
                val left = w * (start.toFloat() / duration)
                val right = w * (end.toFloat() / duration)
                drawRect(
                    color = chapterColors[index % chapterColors.size],
                    topLeft = Offset(left, 0f),
                    size = Size((right - left).coerceAtLeast(0f), h)
                )
            }
            timeline.markers.drop(1).forEach { marker ->
                val x = w * (marker.positionMs.toFloat() / duration)
                drawLine(
                    color = tickColor,
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }

        timeline.silences.forEach { silence ->
            val left = w * (silence.startMs.toFloat() / duration)
            val right = w * (silence.endMs.toFloat() / duration)
            drawRect(
                color = silenceColor,
                topLeft = Offset(left, 0f),
                size = Size((right - left).coerceAtLeast(0f), h)
            )
        }

        drawRect(
            color = progressColor,
            topLeft = Offset.Zero,
            size = Size(w * positionFraction, h)
        )

        timeline.resumeMs?.let { resume ->
            val x = w * (resume.toFloat() / duration)
            drawLine(
                color = resumeColor,
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 2.dp.toPx()
            )
        }

        drawCircle(
            color = Color.White,
            radius = 4.dp.toPx(),
            center = Offset(w * positionFraction, h / 2f)
        )
    }
}

/** Chapter-aware transport for the playback sheet. */
@Composable
internal fun SmartTimelinePanel(
    timeline: SmartTimeline,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (timeline.isEmpty) return
    val current = timeline.currentMarker(positionMs)
    val next = timeline.nextMarker(positionMs)
    val previous = timeline.previousMarker(positionMs)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    current?.label ?: "بدون فصل",
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${OsBidiText.clock(positionMs)} • ${OsNumbers.count(timeline.markers.size)} فصل • " +
                        "${OsNumbers.count(timeline.silences.size)} سکوت",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            IconButton(
                onClick = { previous?.let { onSeek(it.positionMs) } },
                enabled = previous != null,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Outlined.SkipPrevious,
                    contentDescription = "فصل قبلی",
                    tint = if (previous != null) OsPalette.accent else OsPalette.textMuted
                )
            }
            IconButton(
                onClick = { next?.let { onSeek(it.positionMs) } },
                enabled = next != null,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Outlined.SkipNext,
                    contentDescription = "فصل بعدی",
                    tint = if (next != null) OsPalette.accent else OsPalette.textMuted
                )
            }
        }
        SmartTimelineBar(timeline = timeline, positionMs = positionMs, onSeek = onSeek)
        Text(
            "فصل‌ها و سکوت‌ها فقط از زمان‌بندی زیرنویس محاسبه می‌شوند؛ خط زرد نقطهٔ ادامه است.",
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(top = OsSpacing.xxs)
        )
        if (timeline.markers.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                timeline.markers.take(6).forEachIndexed { index, marker ->
                    Text(
                        "${OsNumbers.count(index + 1)}. ${marker.label}",
                        color = if (marker == current) OsPalette.accent else OsPalette.textSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSeek(marker.positionMs) }
                            .padding(vertical = OsSpacing.xs)
                    )
                }
            }
        }
    }
}

/** Compact chapter label used above the video surface. */
@Composable
internal fun SmartTimelineCaption(
    timeline: SmartTimeline,
    positionMs: Long,
    modifier: Modifier = Modifier
) {
    if (timeline.isEmpty) return
    val current = timeline.currentMarker(positionMs)
    val next = timeline.nextMarker(positionMs)
    Text(
        buildString {
            append(current?.label ?: "بدون فصل")
            if (next != null) {
                append(" • بعدی: ")
                append(next.label)
                append(" (")
                append(OsBidiText.isolateLtr(formatPlaybackTime(next.positionMs)))
                append(")")
            }
        },
        color = OsPalette.textSecondary,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}
