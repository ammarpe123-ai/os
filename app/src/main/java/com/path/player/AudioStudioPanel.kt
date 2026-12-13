package com.path.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val AudioPanelText = Color(0xFFF4F2FA)
private val AudioPanelMuted = Color(0xFF929BAE)
private val AudioPanelAccent = Color(0xFFB9A5FF)

@Composable
fun AudioStudioPanel(
    settings: AudioStudioSettings,
    bands: List<AudioStudioBand>,
    equalizerAvailable: Boolean,
    bassBoostAvailable: Boolean,
    loudnessAvailable: Boolean,
    onSettingsChange: (AudioStudioSettings) -> Unit
) {
    val normalized = settings.normalized(bands)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF121722)),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.width(64.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("OS AUDIO STUDIO", color = AudioPanelAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("استودیوی تنظیم صدا", color = AudioPanelText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Checkbox(
                    checked = normalized.enabled,
                    onCheckedChange = { onSettingsChange(normalized.copy(enabled = it)) }
                )
            }

            if (!equalizerAvailable && !bassBoostAvailable && !loudnessAvailable) {
                Text(
                    "این دستگاه افکت صوتی سازگار برای نشست پخش OS ارائه نکرده است. پخش عادی بدون تغییر ادامه دارد.",
                    color = AudioPanelMuted,
                    fontSize = 10.sp
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PresetButton("متعادل", AudioStudioPreset.FLAT, bands, normalized, onSettingsChange)
                    PresetButton("گفتار", AudioStudioPreset.VOICE, bands, normalized, onSettingsChange)
                    PresetButton("سینما", AudioStudioPreset.CINEMA, bands, normalized, onSettingsChange)
                    PresetButton("باس", AudioStudioPreset.BASS, bands, normalized, onSettingsChange)
                }

                if (equalizerAvailable && bands.isNotEmpty()) {
                    Text("اکولایزر ${bands.size} بانده", color = AudioPanelAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    bands.forEach { band ->
                        val level = normalized.bandLevelsMb.getOrElse(band.index) { 0 }
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(frequencyLabel(band.centerFrequencyHz), color = AudioPanelText, fontSize = 10.sp)
                                Text("${level} mB", color = AudioPanelMuted, fontSize = 9.sp)
                            }
                            Slider(
                                value = level.toFloat(),
                                onValueChange = { value ->
                                    val changed = normalized.bandLevelsMb.toMutableList()
                                    if (band.index in changed.indices) {
                                        changed[band.index] = value.roundToInt()
                                        onSettingsChange(normalized.copy(bandLevelsMb = changed))
                                    }
                                },
                                valueRange = band.minLevelMb.toFloat()..band.maxLevelMb.toFloat(),
                                enabled = normalized.enabled
                            )
                        }
                    }
                }

                if (bassBoostAvailable) {
                    ValueSlider(
                        title = "تقویت باس",
                        value = normalized.bassStrength,
                        range = 0f..700f,
                        unit = "/ 700",
                        enabled = normalized.enabled,
                        onValueChange = { onSettingsChange(normalized.copy(bassStrength = it)) }
                    )
                }

                if (loudnessAvailable) {
                    ValueSlider(
                        title = "تقویت بلندی صدا",
                        value = normalized.loudnessGainMb,
                        range = 0f..AudioStudioSettings.MAX_LOUDNESS_GAIN_MB.toFloat(),
                        unit = "mB",
                        enabled = normalized.enabled,
                        onValueChange = { onSettingsChange(normalized.copy(loudnessGainMb = it)) }
                    )
                    Text(
                        "تقویت بلندی می‌تواند باعث اعوجاج یا کلیپ‌شدن صدا شود؛ مقدار پیش‌فرض صفر است.",
                        color = AudioPanelMuted,
                        fontSize = 9.sp
                    )
                }
            }
            Text(
                "افکت‌ها به نشست صوتی Android وابسته‌اند؛ دسترس‌پذیری و اثر واقعی آن‌ها به سازندهٔ گوشی و مسیر خروجی صدا بستگی دارد.",
                color = AudioPanelMuted,
                fontSize = 9.sp
            )
        }
    }
}

@Composable
private fun PresetButton(
    label: String,
    preset: AudioStudioPreset,
    bands: List<AudioStudioBand>,
    settings: AudioStudioSettings,
    onSettingsChange: (AudioStudioSettings) -> Unit
) {
    Button(
        onClick = { onSettingsChange(settings.withPreset(preset, bands)) },
        modifier = Modifier.width(64.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp, vertical = 7.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF29243D),
            contentColor = AudioPanelText
        )
    ) {
        Text(label, fontSize = 9.sp, maxLines = 1)
    }
}

@Composable
private fun ValueSlider(
    title: String,
    value: Int,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    enabled: Boolean,
    onValueChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = AudioPanelText, fontSize = 10.sp)
            Text("$value $unit", color = AudioPanelMuted, fontSize = 9.sp)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = range,
            enabled = enabled
        )
    }
}

private fun frequencyLabel(hz: Int): String =
    if (hz >= 1000) "${hz / 1000.0} kHz" else "$hz Hz"
