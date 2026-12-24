package com.path.player.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Format
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsIconography
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpacing
import com.path.player.designsystem.OsSpatialSurface

@Composable
internal fun MediaTechnicalInfoCard(
    mediaName: String,
    videoFormat: Format?,
    audioFormat: Format?,
    durationMs: Long?,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val videoDetails = buildList {
        videoFormat?.let { format ->
            if (format.width > 0 && format.height > 0) add("ابعاد" to OsBidiText.isolateTechnical("${format.width} × ${format.height}"))
            if (format.frameRate > 0f) add("نرخ فریم" to OsBidiText.isolateTechnical(String.format(java.util.Locale.US, "%.2f FPS", format.frameRate)))
            format.sampleMimeType?.let { add("کدک تصویر" to OsBidiText.isolateTechnical(it)) }
            format.codecs?.takeIf { it.isNotBlank() }?.let { add("شناسهٔ کدک" to OsBidiText.isolateTechnical(it)) }
            if (format.bitrate > 0) add("بیت‌ریت تصویر" to OsBidiText.isolateTechnical("${format.bitrate / 1000} kbps"))
        }
    }
    val audioDetails = buildList {
        audioFormat?.let { format ->
            format.sampleMimeType?.let { add("کدک صدا" to OsBidiText.isolateTechnical(it)) }
            if (format.sampleRate > 0) add("نرخ نمونه" to OsBidiText.isolateTechnical("${format.sampleRate} Hz"))
            if (format.channelCount > 0) {
                add(
                    "کانال" to when (format.channelCount) {
                        1 -> "تک‌کانال"
                        2 -> "استریو"
                        else -> "${OsNumbers.count(format.channelCount)} کانال"
                    }
                )
            }
            format.language?.takeIf { it.isNotBlank() && it != "und" }?.let { add("زبان صدا" to OsBidiText.isolateTechnical(it)) }
            if (format.bitrate > 0) add("بیت‌ریت صدا" to OsBidiText.isolateTechnical("${format.bitrate / 1000} kbps"))
        }
    }

    OsSpatialSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(OsIconography.info, contentDescription = null, tint = OsPalette.accent)
                Column(Modifier.weight(1f).padding(start = 9.dp)) {
                    Text("اطلاعات فنی رسانه", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Text(
                        OsBidiText.filename(mediaName),
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "بستن" else "جزئیات", color = OsPalette.accent)
                }
            }
            if (expanded) {
                if (durationMs != null && durationMs > 0L) {
                    InfoRow("مدت", OsBidiText.clock(durationMs))
                }
                Text("تصویر", color = OsPalette.accent, style = MaterialTheme.typography.labelMedium)
                if (videoDetails.isEmpty()) {
                    Text("اطلاعات تصویر هنوز از پلیر دریافت نشده است.", color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
                } else {
                    videoDetails.forEach { (label, value) -> InfoRow(label, value) }
                }
                HorizontalDivider(color = OsPalette.divider)
                Text("صدا", color = OsPalette.accent, style = MaterialTheme.typography.labelMedium)
                if (audioDetails.isEmpty()) {
                    Text("ترک صوتی قابل گزارش پیدا نشد.", color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
                } else {
                    audioDetails.forEach { (label, value) -> InfoRow(label, value) }
                }
                Text(
                    "مقادیر فقط وقتی نمایش داده می‌شوند که کدک گزارش کند؛ مقدار ناموجود حدس زده نمی‌شود.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
        Text(
            value,
            color = OsPalette.textPrimary,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

