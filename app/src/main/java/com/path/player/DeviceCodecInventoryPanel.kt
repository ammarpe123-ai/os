package com.path.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151B28))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("توانایی‌های رمزگشایی دستگاه", color = Color(0xFFF4F2FA), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("فهرست رمزگشاهای نصب‌شدهٔ اندروید", color = Color(0xFF929BAE), fontSize = 10.sp)
                }
                OutlinedButton(onClick = { refreshToken++ }, enabled = !loading) {
                    Text(if (loading) "در حال بررسی…" else "بازبینی")
                }
            }

            when {
                loading && snapshot == null -> Text("در حال شناسایی رمزگشاها…", color = Color(0xFFB9A5FF), fontSize = 11.sp)
                error != null -> Text(error.orEmpty(), color = Color(0xFFFF858F), fontSize = 11.sp)
                snapshot != null -> {
                    val data = snapshot!!
                    Row(modifier = Modifier.fillMaxWidth()) {
                        SummaryMetric("ویدیویی", data.videoCodecCount.toString(), Modifier.weight(1f))
                        SummaryMetric("صوتی", data.audioCodecCount.toString(), Modifier.weight(1f))
                        SummaryMetric("سخت‌افزاری", data.hardwareCount.toString(), Modifier.weight(1f))
                        SummaryMetric("نرم‌افزاری", data.softwareCount.toString(), Modifier.weight(1f))
                        SummaryMetric("نامشخص", data.unknownCount.toString(), Modifier.weight(1f))
                    }
                    data.codecs.take(8).forEach { codec ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                codec.name,
                                color = Color(0xFFE6E2F0),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                codec.mimeTypes.joinToString("  •  ") { DeviceCodecInventory.mimeTypeLabel(it) } +
                                    "   |   " + DeviceCodecInventory.implementationLabel(codec.implementation),
                                color = Color(0xFF929BAE),
                                fontSize = 9.sp
                            )
                        }
                    }
                    if (data.codecs.size > 8) {
                        Text("+ " + (data.codecs.size - 8) + " رمزگشای دیگر", color = Color(0xFFB9A5FF), fontSize = 10.sp)
                    }
                    Text(
                        "این فهرست قابلیت‌های اعلام‌شدهٔ سیستم را نشان می‌دهد؛ تضمین پخش هر فایل یا ترکیب کدک/پروفایل نیست.",
                        color = Color(0xFF929BAE),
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
        Text(value, color = Color(0xFFB9A5FF), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color(0xFF929BAE), fontSize = 8.sp)
    }
}
