package com.path.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun MediaPreflightPanel(report: MediaPreflightReport?, loading: Boolean, error: String?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151B28))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("تحلیل رسانه پیش از پخش", color = Color(0xFFF4F2FA), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            when {
                loading -> Text("در حال بررسی ترک‌ها و رمزگشاهای قابل استفاده…", color = Color(0xFFB9A5FF), fontSize = 10.sp)
                error != null -> Text(error, color = Color(0xFFFF858F), fontSize = 10.sp)
                report == null -> Text("اطلاعات پیش‌تحلیل برای این منبع در دسترس نیست.", color = Color(0xFF929BAE), fontSize = 10.sp)
                else -> {
                    val duration = report.durationMs?.let { ms ->
                        val seconds = ms / 1000
                        String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60)
                    } ?: "نامشخص"
                    Text(
                        "مدت: ${duration}   •   تصویر: ${report.videoTracks}   •   صدا: ${report.audioTracks}",
                        color = Color(0xFFB9A5FF), fontSize = 10.sp
                    )
                    val readiness = PlaybackReadinessAdvisor.assess(report)
                    val (readinessLabel, readinessColor) = when (readiness.readiness) {
                        PlaybackReadiness.READY -> "آمادهٔ آزمایش پخش" to Color(0xFF83D6B0)
                        PlaybackReadiness.CAUTION -> "احتمال فشار بالا یا ناسازگاری" to Color(0xFFFFB36B)
                        PlaybackReadiness.UNSUPPORTED -> "رمزگشای لازم پیدا نشد" to Color(0xFFFF858F)
                    }
                    Text(readinessLabel, color = readinessColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    readiness.findings.forEach { finding ->
                        Text("• $finding", color = Color(0xFFE6E2F0), fontSize = 9.sp)
                    }
                    readiness.recommendations.forEach { recommendation ->
                        Text("پیشنهاد: $recommendation", color = Color(0xFFB9A5FF), fontSize = 9.sp)
                    }
                    if (report.unsupportedTrackCount > 0) {
                        Text(
                            "${report.unsupportedTrackCount} ترک صوتی/تصویری رمزگشای قابل‌شناسایی ندارد.",
                            color = Color(0xFFFFB36B), fontSize = 10.sp
                        )
                    } else {
                        Text("برای ترک‌های صوتی/تصویری رمزگشای متناظر پیدا شد.", color = Color(0xFF83D6B0), fontSize = 10.sp)
                    }
                    report.tracks.take(6).forEach { track ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            val title = when (track.kind) {
                                MediaTrackKind.VIDEO -> "تصویر"
                                MediaTrackKind.AUDIO -> "صدا"
                                MediaTrackKind.OTHER -> "سایر"
                            } + " • ترک ${track.index + 1}"
                            Text(title, color = Color(0xFFE6E2F0), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            val details = buildList {
                                add(track.mimeType.ifBlank { "نوع نامشخص" })
                                if (track.width != null && track.height != null) add("${track.width}×${track.height}")
                                track.frameRate?.takeIf { it > 0f }?.let {
                                    add("${String.format(Locale.US, "%.2f", it)} fps")
                                }
                                track.sampleRate?.let { add("${it / 1000} kHz") }
                                track.channelCount?.let { add("${it} کانال") }
                                track.bitRate?.takeIf { it > 0 }?.let { add("${it / 1000} kbps") }
                                track.language?.takeIf { it.isNotBlank() }?.let { add(it) }
                            }
                            Text(details.joinToString("  •  "), color = Color(0xFF929BAE), fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                track.decoderName?.let { "رمزگشا: $it" } ?: if (track.kind == MediaTrackKind.OTHER) "نوع ترک در این بررسی ارزیابی نمی‌شود" else "رمزگشای منطبق پیدا نشد",
                                color = if (track.decoderAvailable) Color(0xFF83D6B0) else Color(0xFFFFB36B),
                                fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (report.tracks.size > 6) Text("+ ${report.tracks.size - 6} ترک دیگر", color = Color(0xFFB9A5FF), fontSize = 9.sp)
                    Text(
                        "این بررسی محلی و ایستا است؛ موفقیت واقعی پخش را تضمین نمی‌کند. رمزگذاری، مجوزها و محدودیت پروفایل/وضوح ممکن است نتیجه را تغییر دهند.",
                        color = Color(0xFF929BAE), fontSize = 9.sp
                    )
                }
            }
        }
    }
}
