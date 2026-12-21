package com.path.player.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsPalette
import java.util.Locale

@Composable
internal fun PlaybackProgressPanel(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onSeek: (Long) -> Unit,
    onTogglePlayback: () -> Unit,
    modifier: Modifier = Modifier,
    // The overlay puts the primary play/pause in its centred transport cluster; sheets keep it here.
    showPlayPause: Boolean = true
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val safeDuration = durationMs.coerceAtLeast(0L)
    val safePosition = positionMs.coerceIn(0L, safeDuration.takeIf { it > 0L } ?: Long.MAX_VALUE)
    val fraction = if (safeDuration > 0L) safePosition.toFloat() / safeDuration.toFloat() else 0f
    val shownFraction = if (dragging) dragFraction else fraction

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Slider(
            value = shownFraction.coerceIn(0f, 1f),
            onValueChange = {
                dragging = true
                dragFraction = it
            },
            onValueChangeFinished = {
                if (safeDuration > 0L) onSeek((dragFraction * safeDuration).toLong().coerceIn(0L, safeDuration))
                dragging = false
            },
            valueRange = 0f..1f,
            enabled = safeDuration > 0L
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showPlayPause) {
                IconButton(onClick = onTogglePlayback, enabled = safeDuration > 0L || isPlaying) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "توقف موقت" else "پخش",
                        tint = OsPalette.accent
                    )
                }
            }
            Text(
                OsBidiText.clock(if (dragging && safeDuration > 0L) (dragFraction * safeDuration).toLong() else safePosition),
                color = OsPalette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(" / ", color = OsPalette.textMuted, fontSize = 12.sp)
            Text(OsBidiText.clock(safeDuration), color = OsPalette.textMuted, fontSize = 12.sp)
            if (isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(start = 10.dp).size(14.dp),
                    color = OsPalette.accent,
                    strokeWidth = 2.dp
                )
            }
        }
    }
}

internal fun formatPlaybackTime(milliseconds: Long): String {
    val totalSeconds = milliseconds.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
