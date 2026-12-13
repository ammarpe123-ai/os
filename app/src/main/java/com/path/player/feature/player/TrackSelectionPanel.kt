package com.path.player.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val TrackPanelSurface = Color(0xFF121722)
private val TrackPanelText = Color(0xFFF4F2FA)
private val TrackPanelMuted = Color(0xFF929BAE)
private val TrackPanelAccent = Color(0xFFB9A5FF)
private val TrackPanelAccentSoft = Color(0xFF8C78D5)
private val TrackPanelDanger = Color(0xFFFF858F)

@Composable
internal fun TrackSelectionPanel(
    audioTracks: List<TrackOption>,
    subtitleTracks: List<TrackOption>,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectSubtitle: (TrackOption) -> Unit,
    onDisableSubtitles: () -> Unit,
    onResetAutomatic: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = TrackPanelSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF292D40))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("مدیریت ترک‌ها", color = TrackPanelText, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onResetAutomatic) { Text("انتخاب خودکار", color = TrackPanelAccent, fontSize = 10.sp) }
            }
            Text("صدای اصلی و زیرنویس‌های تعبیه‌شده در فایل یا استریم", color = TrackPanelMuted, fontSize = 10.sp)
            Text("ترک صوتی", color = TrackPanelAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            if (audioTracks.isEmpty()) {
                Text("ترک صوتی قابل انتخاب دیگری گزارش نشده است.", color = TrackPanelMuted, fontSize = 10.sp)
            } else {
                audioTracks.forEach { track ->
                    OutlinedButton(
                        onClick = { onSelectAudio(track) },
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (track.selected) Color(0xFF302A49) else Color.Transparent,
                            contentColor = if (track.selected) TrackPanelAccent else TrackPanelText
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (track.selected) TrackPanelAccentSoft else Color(0xFF303648))
                    ) {
                        Text((if (track.selected) "✓  " else "") + track.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp)
                    }
                }
            }
            HorizontalDivider(color = Color(0xFF2A3040))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("زیرنویس تعبیه‌شده", color = TrackPanelAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDisableSubtitles) { Text("خاموش", color = TrackPanelDanger, fontSize = 10.sp) }
            }
            if (subtitleTracks.isEmpty()) {
                Text("ترک زیرنویس تعبیه‌شده پیدا نشد؛ می‌توانی فایل جداگانه اضافه کنی.", color = TrackPanelMuted, fontSize = 10.sp)
            } else {
                subtitleTracks.forEach { track ->
                    OutlinedButton(
                        onClick = { onSelectSubtitle(track) },
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (track.selected) Color(0xFF302A49) else Color.Transparent,
                            contentColor = if (track.selected) TrackPanelAccent else TrackPanelText
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (track.selected) TrackPanelAccentSoft else Color(0xFF303648))
                    ) {
                        Text((if (track.selected) "✓  " else "") + track.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

