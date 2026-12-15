package com.path.player.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.path.player.os4.PlaybackEnginePolicy

private val SpeedPanelAccent = Color(0xFFB9A5FF)
private val SpeedPanelMuted = Color(0xFF929BAE)

@Composable
internal fun PlaybackSpeedPanel(
    selectedSpeed: Float,
    onSpeedSelected: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.layout.Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("سرعت پخش", color = SpeedPanelMuted, fontSize = 11.sp)
        PlaybackEnginePolicy.speedPresets.chunked(6).forEach { rowSpeeds ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                rowSpeeds.forEach { speed ->
                    OutlinedButton(
                        onClick = { onSpeedSelected(PlaybackEnginePolicy.clampSpeed(speed)) },
                        modifier = Modifier.weight(1f).height(38.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selectedSpeed == speed) Color(0xFF302A49) else Color.Transparent,
                            contentColor = if (selectedSpeed == speed) SpeedPanelAccent else SpeedPanelMuted
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp, if (selectedSpeed == speed) SpeedPanelAccent else Color(0xFF303648)
                        )
                    ) {
                        Text("${speed}x", fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
