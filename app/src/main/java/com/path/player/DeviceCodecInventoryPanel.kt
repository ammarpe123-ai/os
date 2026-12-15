package com.path.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.ui.components.OsSecondaryButton
import kotlinx.coroutines.CancellationException

@Composable
fun DeviceCodecInventoryPanel() {
    var refreshToken by remember { mutableIntStateOf(0) }
    var snapshot by remember { mutableStateOf<DeviceCodecSnapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(refreshToken) {
        loading = true
        error = null
        try {
            snapshot = DeviceCodecInventory.load()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = "خواندن فهرست رمزگشاهای دستگاه ممکن نشد."
        } finally {
            loading = false
        }
    }

    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("توانایی‌های رمزگشایی دستگاه", color = OsPalette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("فهرست رمزگشاهای نصب‌شدهٔ اندروید", color = OsPalette.textMuted, fontSize = 10.sp)
                }
                OsSecondaryButton(
                    text = if (loading) "در حال بررسی…" else "بازبینی",
                    onClick = { refreshToken++ },
                    enabled = !loading
                )
            }

            when {
                loading && snapshot == null -> Text("در حال شناسایی رمزگشاها…", color = OsPalette.accent, fontSize = 11.sp)
                error != null -> Text(error.orEmpty(), color = OsPalette.error, fontSize = 11.sp)
                snapshot != null -> {
                    val data = snapshot!!
                    Row(modifier = Modifier.fillMaxWidth()) {
                        SummaryMetric("ویدیویی", OsNumbers.count(data.videoCodecCount), Modifier.weight(1f))
                        SummaryMetric("صوتی", OsNumbers.count(data.audioCodecCount), Modifier.weight(1f))
                        SummaryMetric("سخت‌افزاری", OsNumbers.count(data.hardwareCount), Modifier.weight(1f))
                        SummaryMetric("نرم‌افزاری", OsNumbers.count(data.softwareCount), Modifier.weight(1f))
                        SummaryMetric("نامشخص", OsNumbers.count(data.unknownCount), Modifier.weight(1f))
                    }
                    data.codecs.take(8).forEach { codec ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                OsBidiText.isolateTechnical(codec.name),
                                color = OsPalette.textSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                OsBidiText.isolateTechnical(
                                    codec.mimeTypes.joinToString("  •  ") { DeviceCodecInventory.mimeTypeLabel(it) } +
                                        "   |   " + DeviceCodecInventory.implementationLabel(codec.implementation)
                                ),
                                color = OsPalette.textMuted,
                                fontSize = 9.sp
                            )
                        }
                    }
                    if (data.codecs.size > 8) {
                        Text("+ ${OsNumbers.count(data.codecs.size - 8)} رمزگشای دیگر", color = OsPalette.accent, fontSize = 10.sp)
                    }
                    Text(
                        "این فهرست قابلیت‌های اعلام‌شدهٔ سیستم را نشان می‌دهد؛ تضمین پخش هر فایل یا ترکیب کدک/پروفایل نیست.",
                        color = OsPalette.textMuted,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(value, color = OsPalette.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(label, color = OsPalette.textMuted, fontSize = 8.sp)
    }
}
