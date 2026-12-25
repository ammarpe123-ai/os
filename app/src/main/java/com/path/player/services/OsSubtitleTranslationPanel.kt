package com.path.player.services

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.subtitles.BilingualLineOrder
import com.path.player.subtitles.BilingualSubtitleComposer
import com.path.player.subtitles.SrtWriter
import com.path.player.subtitles.SubtitleFormat
import com.path.player.subtitles.TranslationGlossaryStore
import com.path.player.subtitles.WebVttWriter
import com.path.player.ui.studio.TranslationGlossaryEditor
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class TranslatedFile(
    val name: String,
    val bytes: ByteArray,
    val untranslatedCues: Int,
    val bilingual: Boolean,
    val rejectedCues: List<RejectedTranslationCue>
) {
    fun rejectedCueRows(limit: Int = 5): List<String> = rejectedCues.take(limit).map { cue ->
        val reason = when (cue.reason) {
            TranslationRejectionReason.PROVIDER_FAILED -> "موتور ترجمه این دیالوگ را ترجمه نکرد"
            TranslationRejectionReason.QUALITY_GUARD -> "خروجی از بررسی کیفیت عبور نکرد"
            TranslationRejectionReason.GLOSSARY_TERM_MISSING -> "واژهٔ واژه‌نامه در ترجمه رعایت نشد"
            null -> "ترجمهٔ معتبری برای این دیالوگ برنگشت"
        }
        "${cue.index + 1}. «${cue.sourceText}» — $reason"
    }

    val hiddenRejectedCount: Int get() = (rejectedCues.size - 5).coerceAtLeast(0)
}

@Composable
fun OsSubtitleTranslationPanel(
    sourceUri: Uri?,
    onSave: (fileName: String, content: ByteArray) -> Unit
) {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences("os_translation", android.content.Context.MODE_PRIVATE)
    }
    var serverUrl by remember { mutableStateOf(preferences.getString("base_url", "") ?: "") }
    var useOnDevice by remember { mutableStateOf(preferences.getBoolean("on_device", true)) }
    var sourceLanguage by remember { mutableStateOf("en") }
    var targetLanguage by remember { mutableStateOf("fa") }
    var isTranslating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var translated by remember { mutableStateOf<TranslatedFile?>(null) }
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var modelConsent by remember { mutableStateOf(false) }
    var bilingual by remember { mutableStateOf(false) }
    var lineOrder by remember { mutableStateOf(BilingualLineOrder.TRANSLATION_FIRST) }
    val modelKey = "model_ready_${sourceLanguage.trim()}_${targetLanguage.trim()}"
    var modelReady by remember(modelKey) { mutableStateOf(preferences.getBoolean(modelKey, false)) }
    val cache = remember { TranslationCache() }
    val scope = rememberCoroutineScope()
    val capabilities = if (useOnDevice) MlKitTranslationProvider.CAPABILITIES else OsTranslationProvider.CAPABILITIES
    val supportedContext = remember(capabilities) {
        TranslationContextPolicy.supportedWindowSizes(capabilities)
    }
    var requestedContext by remember(useOnDevice) { mutableStateOf(capabilities.contextWindowCues) }
    val effectiveContext = TranslationContextPolicy.resolve(requestedContext, capabilities)

    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "ترجمهٔ هوشمند زیرنویس",
                color = OsPalette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (useOnDevice) {
                    "ترجمهٔ عصبی روی دستگاه با ML Kit؛ مدل هر جفت‌زبان یک‌بار با اجازهٔ تو دانلود می‌شود و سپس آفلاین اجرا می‌شود. متن زیرنویس به سرور OS فرستاده نمی‌شود."
                } else {
                    "ترجمه از طریق سرور شخصی OS انجام می‌شود؛ متن زیرنویس از دستگاه خارج می‌شود و کلید سرویس داخل برنامه قرار نمی‌گیرد."
                },
                color = OsPalette.textMuted,
                fontSize = 10.sp
            )
            capabilities.let { caps ->
                Text(
                    "موتور: ${caps.displayName} • " +
                        (if (caps.worksOffline) "پس از دانلود آفلاین" else "نیازمند شبکه") +
                        " • پنجرهٔ زمینه: ${effectiveContext} دیالوگ",
                    color = OsPalette.textSecondary,
                    fontSize = 10.sp
                )
                if (TranslationContextPolicy.supportsContext(caps)) {
                    Text(
                        "این موتور می‌تواند چند دیالوگ مجاور را یک‌جا ببیند. تقسیم ترجمه به همان دیالوگ‌ها " +
                            "فقط وقتی انجام می‌شود که هر بخش بررسی کیفیت را رد نکند؛ زمان‌بندی تغییر نمی‌کند.",
                        color = OsPalette.textMuted,
                        fontSize = 9.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        supportedContext.forEach { size ->
                            OutlinedButton(onClick = { requestedContext = size; translated = null }) {
                                Text(
                                    if (effectiveContext == size) "✓ $size دیالوگ" else "$size دیالوگ",
                                    color = OsPalette.textPrimary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        "این موتور زمینهٔ چنددیالوگی ندارد؛ متن هر دیالوگ جدا ترجمه می‌شود و زمان‌بندی دست‌نخورده می‌ماند.",
                        color = OsPalette.textMuted,
                        fontSize = 9.sp
                    )
                }
                Text(caps.notes, color = OsPalette.textMuted, fontSize = 9.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { useOnDevice = true; translated = null }) {
                    Text("روی دستگاه (آفلاین)", color = OsPalette.textPrimary, fontSize = 11.sp)
                }
                OutlinedButton(onClick = { useOnDevice = false; translated = null }) {
                    Text("سرور شخصی", color = OsPalette.textPrimary, fontSize = 11.sp)
                }
            }
            if (!useOnDevice) {
                OutlinedTextField(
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
            }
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
            if (useOnDevice && sourceLanguage.trim() != targetLanguage.trim()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = modelConsent, onCheckedChange = { modelConsent = it })
                    Text(
                        if (modelReady) {
                            "مدل این جفت‌زبان قبلاً با موفقیت آماده شده است."
                        } else {
                            "رضایت می‌دهم مدل ترجمه یک‌بار از سرویس گوگل دانلود شود (Wi‑Fi)."
                        },
                        color = OsPalette.textSecondary,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = bilingual, onCheckedChange = { bilingual = it; translated = null })
                Text(
                    "خروجی دوزبانه (متن اصلی و ترجمه در یک زیرنویس)",
                    color = OsPalette.textSecondary,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            if (bilingual) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { lineOrder = BilingualLineOrder.TRANSLATION_FIRST }) {
                        Text(
                            if (lineOrder == BilingualLineOrder.TRANSLATION_FIRST) "✓ ترجمه اول" else "ترجمه اول",
                            color = OsPalette.textPrimary,
                            fontSize = 10.sp
                        )
                    }
                    OutlinedButton(onClick = { lineOrder = BilingualLineOrder.SOURCE_FIRST }) {
                        Text(
                            if (lineOrder == BilingualLineOrder.SOURCE_FIRST) "✓ متن اصلی اول" else "متن اصلی اول",
                            color = OsPalette.textPrimary,
                            fontSize = 10.sp
                        )
                    }
                }
            }
            Button(
                onClick = {
                    val uri = sourceUri
                    if (uri == null) {
                        error = "ابتدا یک فایل زیرنویس SRT یا VTT انتخاب کن."
                        return@Button
                    }
                    val source = sourceLanguage.trim()
                    val target = targetLanguage.trim()
                    if (source == target) {
                        error = "زبان مبدأ و مقصد نباید یکسان باشند."
                        return@Button
                    }
                    if (useOnDevice && !modelReady && !modelConsent) {
                        error = "برای ترجمهٔ روی‌دستگاه، ابتدا دانلود مدل را تأیید کن."
                        return@Button
                    }
                    isTranslating = true
                    error = null
                    translated = null
                    progress = null
                    preferences.edit()
                        .putString("base_url", serverUrl.trim())
                        .putBoolean("on_device", useOnDevice)
                        .apply()
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.IO) {
                                val extension = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
                                val format = when (extension) {
                                    "srt" -> SubtitleFormat.SRT
                                    "vtt" -> SubtitleFormat.WEBVTT
                                    else -> throw IllegalArgumentException(
                                        "ترجمه در این مرحله برای فایل‌های SRT و VTT فعال است."
                                    )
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
                                        require(total <= 5 * 1024 * 1024) {
                                            "حجم زیرنویس از ۵ مگابایت بیشتر است."
                                        }
                                        output.write(buffer, 0, count)
                                    }
                                    output.toByteArray()
                                }
                                val sourceText = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
                                val provider: SubtitleTranslationProvider = if (useOnDevice) {
                                    MlKitTranslationProvider(context)
                                } else {
                                    OsTranslationProvider(serverUrl)
                                }
                                try {
                                    if (provider is MlKitTranslationProvider && !modelReady) {
                                        provider.prepareModel(source, target)
                                        preferences.edit().putBoolean(modelKey, true).apply()
                                        withContext(Dispatchers.Main) { modelReady = true }
                                    }
                                    val pipeline = SubtitleTranslationPipeline(
                                        provider,
                                        glossary = TranslationGlossaryStore.create(context).load(),
                                        cache = cache,
                                        requestedContextWindowCues = effectiveContext
                                    )
                                    val outcome = pipeline.translate(sourceText, format, source, target) { done, total ->
                                        progress = done to total
                                    }
                                    val cues = if (bilingual) {
                                        BilingualSubtitleComposer.compose(
                                            outcome.sourceCues,
                                            outcome.translatedCues,
                                            lineOrder
                                        )
                                    } else {
                                        outcome.translatedCues
                                    }
                                    val suffix = if (format == SubtitleFormat.WEBVTT) "vtt" else "srt"
                                    val outputText = if (bilingual) {
                                        when (format) {
                                            SubtitleFormat.SRT -> SrtWriter.write(cues)
                                            SubtitleFormat.WEBVTT -> WebVttWriter.write(
                                                cues,
                                                outcome.headerBlocks,
                                                outcome.headerLines
                                            )
                                        }
                                    } else {
                                        outcome.text
                                    }
                                    val stem = uri.lastPathSegment
                                        ?.substringAfterLast('/')
                                        ?.substringBeforeLast('.')
                                        ?.take(80)
                                        ?: "subtitle"
                                    val marker = if (bilingual) "bilingual" else target
                                    TranslatedFile(
                                        name = "${stem}-$marker.$suffix",
                                        bytes = outputText.toByteArray(Charsets.UTF_8),
                                        untranslatedCues = outcome.untranslatedCues,
                                        bilingual = bilingual,
                                        rejectedCues = outcome.rejectedCues
                                    )
                                } finally {
                                    (provider as? java.io.Closeable)?.close()
                                }
                            }
                            translated = result
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            error = failure.message ?: "ترجمه ناموفق بود."
                        } finally {
                            isTranslating = false
                            progress = null
                        }
                    }
                },
                enabled = !isTranslating && sourceUri != null && (useOnDevice || serverUrl.isNotBlank()),
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OsPalette.accent,
                    contentColor = OsPalette.onAccent
                )
            ) {
                Text(if (isTranslating) "در حال ترجمه…" else "شروع ترجمه", fontWeight = FontWeight.Bold)
            }
            if (isTranslating) {
                val progressText = progress?.let { (done, total) ->
                    " • $done از $total دیالوگ"
                }.orEmpty()
                Text(
                    if (effectiveContext > 1) {
                        "دیالوگ‌ها با پنجرهٔ $effectiveContext دیالوگی و حفظ زمان‌بندی ترجمه می‌شوند$progressText"
                    } else {
                        "دیالوگ‌ها یکی‌یکی و با حفظ زمان‌بندی ترجمه می‌شوند$progressText"
                    },
                    color = OsPalette.textMuted,
                    fontSize = 10.sp
                )
            }
            TranslationGlossaryEditor(
                sourceLanguageTag = sourceLanguage,
                targetLanguageTag = targetLanguage
            )
            error?.let { Text(it, color = OsPalette.error, fontSize = 11.sp) }
            translated?.let { result ->
                Text("ترجمه آماده است؛ فایل هنوز ذخیره نشده.", color = OsPalette.success, fontSize = 11.sp)
                if (result.untranslatedCues > 0) {
                    Text(
                        "ترجمهٔ ${result.untranslatedCues} دیالوگ معتبر نبود؛ متن اصلی برای آن‌ها نگه داشته شد.",
                        color = OsPalette.warning,
                        fontSize = 11.sp
                    )
                    result.rejectedCueRows().forEach { row ->
                        Text(row, color = OsPalette.textSecondary, fontSize = 10.sp)
                    }
                    if (result.hiddenRejectedCount > 0) {
                        Text(
                            "و ${result.hiddenRejectedCount} دیالوگ دیگر با همین وضعیت؛ متن اصلی همه‌شان در فایل خروجی حفظ شده است.",
                            color = OsPalette.textMuted,
                            fontSize = 9.sp
                        )
                    }
                }
                if (result.bilingual) {
                    Text(
                        "خروجی دوزبانه است؛ هر دیالوگ دو خط دارد و زمان‌بندی تغییر نکرده است.",
                        color = OsPalette.textMuted,
                        fontSize = 10.sp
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
