package com.path.player.ui.studio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.automirrored.outlined.CallMerge
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsNumbers
import com.path.player.library.LibraryVideo
import com.path.player.studio.SubtitleStudioEditor
import com.path.player.studio.StudioStore
import com.path.player.studio.TranscriptCue
import com.path.player.studio.TranscriptImport
import com.path.player.studio.TranscriptInsights
import com.path.player.studio.TranscriptProvenance
import com.path.player.studio.TranscriptSource
import com.path.player.studio.VideoTranscript
import com.path.player.studio.asr.AsrEngineId
import com.path.player.studio.asr.AsrLanguagePolicy
import com.path.player.studio.asr.PersianEvaluationReport
import com.path.player.studio.asr.PersianWerCorpus
import com.path.player.studio.asr.PersianWerEvaluator
import com.path.player.studio.formatTimestamp
import com.path.player.studio.parseTimestampInput
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.SubtitleAttachmentStore
import com.path.player.subtitles.SubtitleFormat
import com.path.player.ui.components.OsStatusPill
import com.path.player.ui.components.formatFileSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
internal fun SubtitleStudioScreen(
    videos: List<LibraryVideo>,
    selectedVideo: LibraryVideo?,
    onSelectVideo: (LibraryVideo) -> Unit,
    store: StudioStore,
    onChanged: () -> Unit,
    onJumpTo: (LibraryVideo, Long) -> Unit,
    onAttachSubtitle: suspend (mediaUri: String, fileName: String, bytes: ByteArray) -> Result<Unit>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val videoKey = selectedVideo?.uri
    val activeVideoKey = rememberUpdatedState(videoKey)
    var cues by remember(videoKey) { mutableStateOf(emptyList<SubtitleCue>()) }
    var currentTranscript by remember(videoKey) { mutableStateOf<VideoTranscript?>(null) }
    LaunchedEffect(videoKey, store) {
        val video = selectedVideo
        val loaded = if (video == null) {
            null
        } else {
            withContext(Dispatchers.IO) { store.transcript(video.uri) }
        }
        cues = loaded?.toSubtitleCues().orEmpty()
        currentTranscript = loaded
    }
    var offsetMs by remember { mutableIntStateOf(0) }
    var editorIndex by remember { mutableStateOf<Int?>(null) }
    var textDraft by remember { mutableStateOf("") }
    var startDraft by remember { mutableStateOf("") }
    var endDraft by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var pendingExport by remember { mutableStateOf<String?>(null) }
    var evaluationReport by remember { mutableStateOf<PersianEvaluationReport?>(null) }
    var evaluationName by remember { mutableStateOf<String?>(null) }
    var evaluationError by remember { mutableStateOf<String?>(null) }
    val chapters = remember(cues) { TranscriptInsights.chapters(cues) }
    val silences = remember(cues) { TranscriptInsights.silences(cues) }
    val speechDuration = remember(cues) { TranscriptInsights.speechDurationMs(cues) }

    fun persist(updated: List<SubtitleCue>, message: String? = null) {
        val video = selectedVideo ?: return
        error = null
        notice = null
        scope.launch {
            if (activeVideoKey.value != video.uri) return@launch
            if (updated.isEmpty()) {
                val deleted = withContext(Dispatchers.IO) { store.deleteTranscript(video.uri) }
                if (!deleted) {
                    error = "حذف نسخهٔ قبلی ناموفق بود؛ زیرنویس همچنان ذخیره‌شده است."
                    return@launch
                }
                if (activeVideoKey.value != video.uri) return@launch
                cues = emptyList()
                currentTranscript = null
                onChanged()
                notice = message ?: "زیرنویس خالی ذخیره نشد؛ نسخهٔ قبلی حذف شد."
                return@launch
            }
            val saved = withContext(Dispatchers.IO) {
                val existing = store.transcript(video.uri)
                val entries = TranscriptProvenance.merge(existing?.cues.orEmpty(), updated)
                val transcript = VideoTranscript(
                    mediaUri = video.uri,
                    languageTag = existing?.languageTag ?: "und",
                    cues = entries,
                    source = existing?.source ?: TranscriptSource.MANUAL,
                    updatedAtMs = System.currentTimeMillis(),
                    providerId = existing?.providerId,
                    modelId = existing?.modelId,
                    translatedFrom = existing?.translatedFrom,
                    translationProviderId = existing?.translationProviderId,
                    sourceLanguageTag = existing?.sourceLanguageTag,
                    detectionEvidence = existing?.detectionEvidence
                )
                runCatching {
                    store.saveTranscript(transcript)
                    transcript
                }
            }
            if (activeVideoKey.value != video.uri) return@launch
            saved.onFailure { failure ->
                error = failure.message ?: "ذخیرهٔ تغییرات ناموفق بود."
            }.onSuccess { transcript ->
                cues = updated
                currentTranscript = transcript
                onChanged()
                notice = message ?: "تغییرات در متن ذخیره‌شده ثبت شد."
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val video = selectedVideo
        if (uri == null || video == null) return@rememberLauncherForActivityResult
        error = null
        notice = null
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) { readBoundedSubtitleText(context, uri) }
                val declaredMime = context.contentResolver.getType(uri)
                val isVtt = uri.lastPathSegment.orEmpty().lowercase(Locale.ROOT).endsWith(".vtt") ||
                    declaredMime == "text/vtt" ||
                    text.trimStart().startsWith("WEBVTT", ignoreCase = true)
                val parsed = withContext(Dispatchers.Default) {
                    if (isVtt) SubtitleStudioEditor.parseVtt(text) else SubtitleStudioEditor.parseSrt(text)
                }
                persist(parsed, "زیرنویس با ${OsNumbers.count(parsed.size)} دیالوگ وارد شد.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = failure.message ?: "ورود زیرنویس ناموفق بود."
            }
        }
    }

    val srtExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")) { uri ->
        val content = pendingExport
        pendingExport = null
        if (uri != null && content != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { writeTextToUri(context, uri, content) }
                    notice = "فایل SRT ذخیره شد."
                } catch (failure: Exception) {
                    error = failure.message ?: "ذخیرهٔ SRT ناموفق بود."
                }
            }
        }
    }
    val vttExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/vtt")) { uri ->
        val content = pendingExport
        pendingExport = null
        if (uri != null && content != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { writeTextToUri(context, uri, content) }
                    notice = "فایل VTT ذخیره شد."
                } catch (failure: Exception) {
                    error = failure.message ?: "ذخیرهٔ VTT ناموفق بود."
                }
            }
        }
    }

    val evaluationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        evaluationError = null
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    readBoundedText(context, uri, maxBytes = 2 * 1024 * 1024)
                }
                val samples = withContext(Dispatchers.Default) { PersianWerCorpus.parseTsv(text) }
                require(samples.isNotEmpty()) { "هیچ نمونهٔ معتبری در فایل پیدا نشد." }
                evaluationReport = withContext(Dispatchers.Default) {
                    PersianWerEvaluator.evaluateCorpus(samples)
                }
                evaluationName = uri.lastPathSegment?.substringAfterLast('/')
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                evaluationReport = null
                evaluationError = failure.message ?: "خواندن یا ارزیابی فایل ناموفق بود."
            }
        }
    }

    val validation = remember(cues) { SubtitleStudioEditor.validate(cues) }
    val attachmentStore = remember(context) { SubtitleAttachmentStore.create(context) }
    var versionRevision by remember { mutableIntStateOf(0) }
    val attachmentVersions = remember(videoKey, versionRevision, notice) {
        selectedVideo?.let { attachmentStore.versions(it.uri) } ?: emptyList()
    }
    val filtered = remember(cues, query) {
        val normalized = query.trim()
        if (normalized.isBlank()) cues.withIndex().toList()
        else cues.withIndex().filter { it.value.text.contains(normalized, ignoreCase = true) }
    }
    val engineName = currentTranscript?.providerId?.let { providerId ->
        AsrEngineId.entries.firstOrNull { it.providerId == providerId }?.displayName
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding,
            end = OsDimens.screenPadding,
            top = 8.dp,
            bottom = 110.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { StudioSubHeader("استودیوی زیرنویس", "ویرایشگر محلی زیرنویس با حفظ زمان‌بندی", onBack) }
        currentTranscript?.let { transcript ->
            if (transcript.providerId != null || transcript.hasRawText || transcript.lowConfidenceCueCount > 0) {
                item {
                    StudioCard {
                        Text(
                            "منشأ رونویسی",
                            color = OsPalette.textPrimary,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            "موتور: ${engineName ?: transcript.providerId ?: "نامشخص"} • مدل: ${transcript.modelId ?: "نامشخص"}",
                            color = OsPalette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "زبان: ${AsrLanguagePolicy.displayName(AsrLanguagePolicy.languageOf(transcript.languageTag))} (${transcript.languageTag})",
                            color = OsPalette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (transcript.hasRawText) {
                            Text(
                                "یکسان‌سازی نویسه‌های فارسی روی متن نمایش اعمال شده و متن خام موتور جداگانه حفظ شده است.",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (transcript.lowConfidenceCueCount > 0) {
                            Text(
                                "${transcript.lowConfidenceCueCount} دیالوگ با اطمینان کمتر از ۶۰٪؛ این موارد را بازبینی کن.",
                                color = OsPalette.warning,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        transcript.cues.filter { it.rawText != null }.take(2).forEach { cue ->
                            Text(
                                "خام: ${cue.rawText}",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            "این اطلاعات فقط از خروجی واقعی موتور می‌آید؛ هیچ کلمه‌ای بازسازی یا حدس زده نمی‌شود.",
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
        if (attachmentVersions.isNotEmpty()) {
            item {
                StudioCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "نسخه‌های ذخیره‌شده",
                            color = OsPalette.textPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        OsStatusPill(text = "${OsNumbers.count(attachmentVersions.size)} نسخه", positive = true)
                    }
                    Text(
                        "با هر بار جایگزینی یا اتصال دوباره، فایل قبلی به‌عنوان نسخه نگه داشته می‌شود. بازیابی، نسخهٔ فعلی را هم به تاریخچه اضافه می‌کند.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                    attachmentVersions.take(5).forEach { version ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    version.displayName,
                                    color = OsPalette.textPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${version.format?.name ?: "نامشخص"} • ${formatFileSize(version.sizeBytes)}",
                                    color = OsPalette.textMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            TextButton(
                                onClick = {
                                    val video = selectedVideo ?: return@TextButton
                                    val attempt = runCatching {
                                        attachmentStore.restoreVersion(video.uri, version.id)
                                    }
                                    val restored = attempt.getOrNull()
                                    if (restored == null) {
                                        error = attempt.exceptionOrNull()?.message
                                            ?: "این نسخه در حافظه پیدا نشد."
                                    } else {
                                        runCatching { restored.file.readBytes() }
                                            .onSuccess { bytes ->
                                                scope.launch {
                                                    onAttachSubtitle(
                                                        video.uri,
                                                        "${restored.displayName}.${restored.extension}",
                                                        bytes
                                                    ).onSuccess {
                                                        versionRevision++
                                                        notice = "نسخهٔ قبلی بازیابی و به پخش‌کننده متصل شد."
                                                    }.onFailure {
                                                        error = it.message ?: "اتصال نسخهٔ بازیابی‌شده ناموفق بود."
                                                    }
                                                }
                                            }
                                            .onFailure {
                                                error = it.message ?: "خواندن نسخه ناموفق بود."
                                            }
                                    }
                                }
                            ) {
                                Text("بازیابی", color = OsPalette.accent)
                            }
                            TextButton(
                                onClick = {
                                    val video = selectedVideo ?: return@TextButton
                                    if (attachmentStore.deleteVersion(video.uri, version.id)) {
                                        versionRevision++
                                        notice = "نسخه حذف شد."
                                    } else {
                                        error = "حذف نسخه ناموفق بود."
                                    }
                                }
                            ) {
                                Text("حذف", color = OsPalette.error)
                            }
                        }
                    }
                }
            }
        }
        item {
            StudioCard {
                VideoSelector(videos, selectedVideo, onSelect = { video ->
                    editorIndex = null
                    offsetMs = 0
                    error = null
                    notice = null
                    textDraft = ""
                    startDraft = ""
                    endDraft = ""
                    onSelectVideo(video)
                })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OsStatusPill(
                        text = "${OsNumbers.count(cues.size)} دیالوگ",
                        positive = cues.isNotEmpty()
                    )
                    OsStatusPill(
                        text = if (validation.isValid) "ساختار معتبر" else "${OsNumbers.count(validation.errors.size)} خطا",
                        positive = validation.isValid
                    )
                    Spacer(Modifier.weight(1f))
                    if (selectedVideo != null) {
                        TextButton(onClick = { onJumpTo(selectedVideo, 0L) }) {
                            Text("پخش", color = OsPalette.accent)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/x-subrip", "text/vtt", "text/plain", "application/octet-stream")) },
                        enabled = selectedVideo != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = OsPalette.accent)
                        Spacer(Modifier.width(6.dp))
                        Text("ورود SRT/VTT")
                    }
                    OutlinedButton(
                        onClick = {
                            val video = selectedVideo
                            if (video != null) {
                                val lastEnd = cues.lastOrNull()?.endMs ?: 0L
                                val updated = SubtitleStudioEditor.insertCue(
                                    cues, cues.lastIndex, lastEnd + 500, lastEnd + 3_000, "دیالوگ جدید"
                                )
                                persist(updated, "دیالوگ جدید اضافه شد؛ متن و زمان را ویرایش کن.")
                                editorIndex = updated.lastIndex
                            }
                        },
                        enabled = selectedVideo != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = OsPalette.accent)
                        Spacer(Modifier.width(6.dp))
                        Text("دیالوگ جدید")
                    }
                }
            }
        }
        item {
            AutoSubtitlePanel(
                selectedVideo = selectedVideo,
                onChanged = onChanged,
                onTranscriptGenerated = {
                    val uri = selectedVideo?.uri
                    if (uri == null) {
                        cues = emptyList()
                        currentTranscript = null
                    } else {
                        scope.launch {
                            val transcript = withContext(Dispatchers.IO) { store.transcript(uri) }
                            if (activeVideoKey.value == uri) {
                                cues = transcript?.toSubtitleCues().orEmpty()
                                currentTranscript = transcript
                            }
                        }
                    }
                }
            )
        }
        if (selectedVideo == null) {
            item { StudioEmpty("ابتدا یک ویدیو انتخاب کن.") }
        } else {
            item {
                StudioCard {
                    Text("هماهنگی زمانی", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "مقدار فعلی: ${if (offsetMs > 0) "+" else ""}$offsetMs ms",
                        color = OsPalette.accent,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Slider(
                        value = offsetMs.toFloat(),
                        onValueChange = { offsetMs = it.toInt() },
                        valueRange = -10_000f..10_000f,
                        steps = 39
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { offsetMs = (offsetMs - 250).coerceAtLeast(-10_000) }) { Text("− ۲۵۰") }
                        OutlinedButton(onClick = { offsetMs = (offsetMs + 250).coerceAtMost(10_000) }) { Text("+ ۲۵۰") }
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = {
                                val shifted = SubtitleStudioEditor.shift(cues, offsetMs.toLong())
                                if (shifted.isEmpty()) {
                                    error = "با این جابه‌جایی هیچ دیالوگ معتبری باقی نمی‌ماند."
                                } else {
                                    persist(shifted, "زمان‌بندی متن ذخیره‌شده به اندازهٔ $offsetMs میلی‌ثانیه جابه‌جا شد؛ برای اعمال در پخش، «ذخیره و اتصال» را بزن.")
                                    offsetMs = 0
                                }
                            },
                            enabled = cues.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
                        ) { Text("اعمال") }
                    }
                    Text(
                        "مثبت: نمایش دیرتر • منفی: نمایش زودتر. خروجی همیشه SRT/VTT معتبر می‌ماند.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            editorIndex?.let { index ->
                val cue = cues.getOrNull(index)
                if (cue != null) {
                    item {
                        StudioCard {
                            Text("ویرایش دیالوگ ${OsNumbers.count(index + 1)}", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = startDraft,
                                    onValueChange = { startDraft = it },
                                    label = { Text("شروع") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = endDraft,
                                    onValueChange = { endDraft = it },
                                    label = { Text("پایان") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = textDraft,
                                onValueChange = { textDraft = it },
                                label = { Text("متن دیالوگ") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2
                            )
                            val rawCue = currentTranscript?.cues
                                ?.firstOrNull { it.startMs == cue.startMs && it.text == cue.text }
                            rawCue?.rawText?.let { raw ->
                                Text(
                                    "متن خام موتور: $raw",
                                    color = OsPalette.textMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            rawCue?.confidence?.let { confidence ->
                                Text(
                                    "اطمینان موتور: ${(confidence * 100).toInt()}٪",
                                    color = if (confidence < TranscriptCue.LOW_CONFIDENCE_THRESHOLD) {
                                        OsPalette.warning
                                    } else {
                                        OsPalette.textMuted
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = {
                                        val start = parseTimestampInput(startDraft)
                                        val end = parseTimestampInput(endDraft)
                                        if (start == null || end == null) {
                                            error = "زمان را به شکل mm:ss یا hh:mm:ss وارد کن."
                                        } else {
                                            runCatching {
                                                SubtitleStudioEditor.updateCue(cues, index, start, end, textDraft)
                                            }.onSuccess { updated ->
                                                persist(updated, "دیالوگ ${index + 1} ذخیره شد.")
                                                editorIndex = null
                                                error = null
                                            }.onFailure { error = it.message }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
                                ) {
                                    Icon(Icons.Outlined.Save, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("ذخیره")
                                }
                                OutlinedButton(onClick = { editorIndex = null }) { Text("بستن") }
                                TextButton(onClick = {
                                    runCatching { SubtitleStudioEditor.mergeWithNext(cues, index) }
                                        .onSuccess {
                                            persist(it, "دیالوگ با بعدی ادغام شد.")
                                            editorIndex = null
                                        }
                                        .onFailure { error = it.message }
                                }) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.CallMerge,
                                        contentDescription = "ادغام با دیالوگ بعدی",
                                        tint = OsPalette.accent
                                    )
                                }
                                TextButton(onClick = {
                                    val midpoint = cue.startMs + (cue.endMs - cue.startMs) / 2
                                    runCatching { SubtitleStudioEditor.splitCue(cues, index, midpoint) }
                                        .onSuccess {
                                            persist(it, "دیالوگ از میان زمان به دو بخش تقسیم شد.")
                                            editorIndex = null
                                        }
                                        .onFailure { error = it.message }
                                }) {
                                    Icon(
                                        Icons.Outlined.ContentCut,
                                        contentDescription = "تقسیم دیالوگ",
                                        tint = OsPalette.accent
                                    )
                                }
                                TextButton(onClick = {
                                    runCatching { SubtitleStudioEditor.deleteCue(cues, index) }
                                        .onSuccess {
                                            persist(it, "دیالوگ حذف شد.")
                                            editorIndex = null
                                        }
                                        .onFailure { error = it.message }
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = OsPalette.error)
                                }
                            }
                            TextButton(onClick = { onJumpTo(selectedVideo, cue.startMs) }) {
                                Text("پرش به ${formatTimestamp(cue.startMs)}", color = OsPalette.accent)
                            }
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("جست‌وجو در دیالوگ‌ها") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Text(OsNumbers.count(filtered.size), color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (cues.size >= 2) {
                item {
                    StudioCard {
                        Text(
                            "فصل‌بندی و سکوت — کاملاً روی دستگاه",
                            color = OsPalette.textPrimary,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            "${OsNumbers.count(chapters.size)} فصل از روی مکث‌های بلند • ${OsNumbers.count(silences.size)} بازهٔ سکوت • " +
                                "گفتار: ${formatTimestamp(speechDuration)}",
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            chapters.forEachIndexed { index, chapter ->
                                TextButton(onClick = { onJumpTo(selectedVideo, chapter.startMs) }) {
                                    Text(
                                        "${index + 1}. ${chapter.title}",
                                        color = OsPalette.accent,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Text(
                            "این تحلیل فقط از زمان‌بندی زیرنویس ساخته می‌شود؛ متن، خلاصه یا زبان حدس زده نمی‌شود.",
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
            if (validation.warnings.isNotEmpty()) {
                item {
                    StudioCard {
                        Text("هشدارهای ساختاری", color = OsPalette.warning, style = MaterialTheme.typography.titleSmall)
                        validation.warnings.take(5).forEach {
                            Text(it, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (validation.errors.isNotEmpty()) {
                item {
                    StudioCard {
                        Text("خطاها", color = OsPalette.error, style = MaterialTheme.typography.titleSmall)
                        validation.errors.take(8).forEach {
                            Text(it, color = OsPalette.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (filtered.isEmpty()) {
                item { StudioEmpty(if (cues.isEmpty()) "زیرنویسی برای این ویدیو ذخیره نشده است." else "نتیجه‌ای پیدا نشد.") }
            } else {
                items(filtered, key = { it.index }) { entry ->
                    val cue = entry.value
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(OsPalette.card, RoundedCornerShape(14.dp))
                            .clickable {
                                editorIndex = entry.index
                                textDraft = cue.text
                                startDraft = formatTimestamp(cue.startMs)
                                endDraft = formatTimestamp(cue.endMs)
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "${entry.index + 1}",
                            color = OsPalette.accent,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.width(24.dp)
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                "${formatTimestamp(cue.startMs)} → ${formatTimestamp(cue.endMs)}",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                            val engineCue = currentTranscript?.cues
                                ?.firstOrNull { it.startMs == cue.startMs && it.text == cue.text }
                            if (engineCue?.isLowConfidence == true) {
                                Text(
                                    "اطمینان کم • ${((engineCue.confidence ?: 0f) * 100).toInt()}٪",
                                    color = OsPalette.warning,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Text(
                                cue.text,
                                color = OsPalette.textPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { onJumpTo(selectedVideo, cue.startMs) }) {
                            Text("پرش", color = OsPalette.accent, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            item {
                StudioCard {
                    Text(
                        "ارزیابی دقت فارسی (WER/CER)",
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "یک فایل TSV محلی با ستون‌های «مرجع» و «خروجی مدل» وارد کن. محاسبه کاملاً روی دستگاه انجام می‌شود و هیچ متن یا صوتی ارسال نمی‌شود.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = {
                            evaluationError = null
                            evaluationLauncher.launch(
                                arrayOf("text/tab-separated-values", "text/plain", "text/*")
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = OsPalette.accent)
                        Spacer(Modifier.width(6.dp))
                        Text("وارد کردن فایل ارزیابی", color = OsPalette.textPrimary)
                    }
                    evaluationError?.let {
                        Text(it, color = OsPalette.error, style = MaterialTheme.typography.bodySmall)
                    }
                    evaluationReport?.let { report ->
                        val percent = { value: Double ->
                            OsNumbers.toPersian(String.format(java.util.Locale.US, "%.2f", value * 100.0)).replace('.', '٫') + "٪"
                        }
                        Text(
                            evaluationName ?: "فایل ارزیابی",
                            color = OsPalette.textSecondary,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            OsBidiText.isolateLtr(
                                "WER ${percent(report.wer)} • CER ${percent(report.cer)}"
                            ),
                            color = OsPalette.accent,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            OsBidiText.isolateLtr(
                                "utterances=${report.utterances} • refWords=${report.word.referenceWords} • refChars=${report.character.referenceCharacters}"
                            ),
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            "این اعداد فقط از فایل مرجع انتخابی تو محاسبه شده‌اند و ادعای دقت کلی مدل نیستند.",
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
            item {
                StudioCard {
                    Text("خروجی و اتصال", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                runCatching { SubtitleStudioEditor.exportSrt(cues) }
                                    .onSuccess {
                                        pendingExport = it
                                        srtExportLauncher.launch("os-subtitle.srt")
                                    }
                                    .onFailure { error = it.message }
                            },
                            enabled = validation.isValid && cues.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
                        ) { Text("ذخیره SRT") }
                        OutlinedButton(
                            onClick = {
                                runCatching { SubtitleStudioEditor.exportVtt(cues) }
                                    .onSuccess {
                                        pendingExport = it
                                        vttExportLauncher.launch("os-subtitle.vtt")
                                    }
                                    .onFailure { error = it.message }
                            },
                            enabled = validation.isValid && cues.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        ) { Text("ذخیره VTT") }
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching { SubtitleStudioEditor.exportSrt(cues) }
                                .onSuccess { text ->
                                    scope.launch {
                                        onAttachSubtitle(
                                            selectedVideo.uri,
                                            "os-studio-subtitle.srt",
                                            text.toByteArray(Charsets.UTF_8)
                                        ).onSuccess {
                                            notice = "زیرنویس برای همین ویدیو ذخیره شد و هنگام پخش خودکار نمایش داده می‌شود."
                                        }.onFailure {
                                            error = it.message ?: "ذخیرهٔ زیرنویس ناموفق بود."
                                        }
                                    }
                                }
                                .onFailure { error = it.message }
                        },
                        enabled = validation.isValid && cues.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Subtitles, contentDescription = null, tint = OsPalette.accent)
                        Spacer(Modifier.width(6.dp))
                        Text("ذخیره و اتصال به همین ویدیو", color = OsPalette.textPrimary)
                    }
                    Text(
                        "ویرایش‌های بالا فقط متن ذخیره‌شده در استودیو را تغییر می‌دهند و روی پخش جاری اثر ندارند. " +
                            "با «ذخیره و اتصال»، فایل در حافظهٔ خصوصی برنامه ذخیره و به همین هویت رسانه (URI) گره می‌خورد؛ " +
                            "پس از بازکردن دوبارهٔ برنامه هم خودکار پیدا می‌شود. فایل اصلی رسانه تغییر نمی‌کند.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        error?.let { item { Text(it, color = OsPalette.error, style = MaterialTheme.typography.bodySmall) } }
        notice?.let { item { Text(it, color = OsPalette.success, style = MaterialTheme.typography.bodySmall) } }
    }
}
