package com.path.player.services

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.path.player.subtitles.SubtitleFormat
import com.path.player.subtitles.TranslationGlossaryStore
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.ui.studio.TranslationGlossaryEditor


private data class TranslatedFile(
    val name: String,
    val bytes: ByteArray,
    val untranslatedCues: Int
)

@Composable
fun OsSubtitleTranslationPanel(
    sourceUri: Uri?,
    onSave: (fileName: String, content: ByteArray) -> Unit
) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("os_translation", android.content.Context.MODE_PRIVATE) }
    var serverUrl by remember { mutableStateOf(preferences.getString("base_url", "") ?: "") }
    var useOnDevice by remember { mutableStateOf(preferences.getBoolean("on_device", true)) }
    var sourceLanguage by remember { mutableStateOf("en") }
    var targetLanguage by remember { mutableStateOf("fa") }
    var isTranslating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var translated by remember { mutableStateOf<TranslatedFile?>(null) }
    val scope = rememberCoroutineScope()

    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        depth = OsDepth.RAISED,
        color = OsPalette.card,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("ترجمهٔ هوشمند زیرنویس", color = OsPalette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                if (useOnDevice) {
                    "ترجمهٔ عصبی روی دستگاه با ML Kit؛ مدل هر جفت‌زبان یک‌بار با اجازهٔ تو دانلود می‌شود و سپس آفلاین اجرا می‌شود. متن زیرنویس به سرور OS فرستاده نمی‌شود."
                } else {
                    "ترجمه از طریق سرور شخصی OS انجام می‌شود؛ کلید سرویس داخل برنامه قرار نمی‌گیرد."
                },
                color = OsPalette.textMuted, fontSize = 10.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { useOnDevice = true; translated = null }) {
                    Text("روی دستگاه (آفلاین)", color = OsPalette.textPrimary, fontSize = 11.sp)
                }
                OutlinedButton(onClick = { useOnDevice = false; translated = null }) {
                    Text("سرور شخصی", color = OsPalette.textPrimary, fontSize = 11.sp)
                }
            }
            if (!useOnDevice) OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it; translated = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("آدرس سرور OS") },
                placeholder = { Text("https://your-os-server.example") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = OsPalette.accent,
                    unfocusedBorderColor = OsPalette.border,
                    focusedLabelColor = OsPalette.accent,
                    cursorColor = OsPalette.accent,
                    focusedTextColor = OsPalette.textPrimary,
                    unfocusedTextColor = OsPalette.textPrimary
                )
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = sourceLanguage,
                    onValueChange = { sourceLanguage = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("زبان مبدأ") },
                    placeholder = { Text("en") }
                )
                OutlinedTextField(
                    value = targetLanguage,
                    onValueChange = { targetLanguage = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("زبان مقصد") },
                    placeholder = { Text("fa") }
                )
            }
            Button(
                onClick = {
                    val uri = sourceUri
                    if (uri == null) {
                        error = "ابتدا یک فایل زیرنویس SRT یا VTT انتخاب کن."
                        return@Button
                    }
                    isTranslating = true
                    error = null
                    translated = null
                    preferences.edit().putString("base_url", serverUrl.trim()).putBoolean("on_device", useOnDevice).apply()
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.IO) {
                                val extension = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
                                val format = when (extension) {
                                    "srt" -> SubtitleFormat.SRT
                                    "vtt" -> SubtitleFormat.WEBVTT
                                    else -> throw IllegalArgumentException("ترجمه در این مرحله برای فایل‌های SRT و VTT فعال است.")
                                }
                                val input = context.contentResolver.openInputStream(uri)
                                    ?: throw IllegalStateException("فایل زیرنویس قابل خواندن نیست.")
                                val bytes = input.use { stream ->
                                    val output = ByteArrayOutputStream()
                                    val buffer = ByteArray(8192)
                                    var total = 0
                                    while (true) {
                                        val count = stream.read(buffer)
                                        if (count < 0) break
                                        total += count
                                        require(total <= 5 * 1024 * 1024) { "حجم زیرنویس از ۵ مگابایت بیشتر است." }
                                        output.write(buffer, 0, count)
                                    }
                                    output.toByteArray()
                                }
                                val sourceText = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
                                val provider: SubtitleTranslationProvider = if (useOnDevice) MlKitTranslationProvider(context) else OsTranslationProvider(serverUrl)
                                val pipeline = SubtitleTranslationPipeline(
                                    provider,
                                    glossary = TranslationGlossaryStore.create(context).load()
                                )
                                val output = pipeline.translate(sourceText, format, sourceLanguage, targetLanguage)
                                val suffix = if (format == SubtitleFormat.WEBVTT) "vtt" else "srt"
                                val stem = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.take(80) ?: "subtitle"
                                TranslatedFile(
                                    name = "${stem}-${targetLanguage.trim()}.$suffix",
                                    bytes = output.text.toByteArray(Charsets.UTF_8),
                                    untranslatedCues = output.untranslatedCues
                                )
                            }
                            translated = result
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            error = failure.message ?: "ترجمه ناموفق بود."
                        } finally {
                            isTranslating = false
                        }
                    }
                },
                enabled = !isTranslating && sourceUri != null && (useOnDevice || serverUrl.isNotBlank()),
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
            ) {
                Text(if (isTranslating) "در حال ترجمه…" else "شروع ترجمه", fontWeight = FontWeight.Bold)
            }
            if (isTranslating) {
                Text("دیالوگ‌ها به بسته‌های کوچک تقسیم می‌شوند؛ زمان‌بندی اصلی حفظ خواهد شد.", color = OsPalette.textMuted, fontSize = 10.sp)
            }
            TranslationGlossaryEditor()
            error?.let { Text(it, color = OsPalette.error, fontSize = 11.sp) }
            translated?.let { result ->
                Text("ترجمه آماده است؛ فایل هنوز ذخیره نشده.", color = OsPalette.success, fontSize = 11.sp)
                if (result.untranslatedCues > 0) {
                    Text(
                        "ترجمهٔ ${result.untranslatedCues} دیالوگ معتبر نبود؛ متن اصلی برای آن‌ها نگه داشته شد.",
                        color = OsPalette.warning,
                        fontSize = 11.sp
                    )
                }
                Button(
                    onClick = { onSave(result.name, result.bytes) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = OsPalette.surfaceRaised)
                ) { Text("ذخیرهٔ زیرنویس ترجمه‌شده", color = OsPalette.textPrimary) }
            }
        }
    }
}
