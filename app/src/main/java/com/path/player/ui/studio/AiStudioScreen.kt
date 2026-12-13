package com.path.player.ui.studio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.library.LibraryVideo
import com.path.player.studio.InstalledLocalModel
import com.path.player.studio.LocalAiProviders
import com.path.player.studio.LocalAiReadiness
import com.path.player.studio.LocalAiStatus
import com.path.player.studio.LocalModelCatalog
import com.path.player.studio.LocalModelKind
import com.path.player.studio.LocalModelPackageStore
import com.path.player.studio.StudioStore
import com.path.player.studio.TranscriptImport
import com.path.player.subtitles.SubtitleFormat
import com.path.player.ui.components.OsProgressBar
import com.path.player.ui.components.OsStatusPill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AiStudioScreen(
    videos: List<LibraryVideo>,
    selectedVideo: LibraryVideo?,
    onSelectVideo: (LibraryVideo) -> Unit,
    store: StudioStore,
    modelStore: LocalModelPackageStore,
    models: List<InstalledLocalModel>,
    onChanged: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var pendingDefinitionId by remember { mutableStateOf<String?>(null) }
    var importJob by remember { mutableStateOf<Job?>(null) }
    var importProgress by remember { mutableStateOf<Pair<Long, Long?>?>(null) }
    var importCancelRequested by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { importCancelRequested = true }
    }

    // Phase 1 does not ship a native ASR/translation runtime in the APK.
    // Keep this explicit so the UI can never claim a model is runnable.
    val speechProvider = remember { LocalAiProviders.speechToText() }
    val translationProvider = remember { LocalAiProviders.translation() }

    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val definitionId = pendingDefinitionId
        pendingDefinitionId = null
        if (uri == null || definitionId == null) return@rememberLauncherForActivityResult
        val definition = LocalModelCatalog.definition(definitionId) ?: return@rememberLauncherForActivityResult
        busy = "در حال کپی و بررسی مدل…"
        error = null
        notice = null
        importProgress = 0L to null
        importCancelRequested = false
        val job = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    modelStore.importModel(
                        context = context,
                        uri = uri,
                        definition = definition,
                        onProgress = { copied, total -> importProgress = copied to total },
                        shouldCancel = { importCancelRequested }
                    )
                }
                notice = "مدل «${definition.displayName}» در حافظهٔ خصوصی برنامه ذخیره شد."
                onChanged()
            } catch (_: CancellationException) {
                notice = "ورود مدل لغو شد؛ فایل ناقص حذف شد."
            } catch (failure: Exception) {
                error = failure.message ?: "ورود مدل ناموفق بود."
            } finally {
                busy = null
                importProgress = null
                importJob = null
            }
        }
        importJob = job
    }

    val transcriptPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val video = selectedVideo
        if (uri == null || video == null) return@rememberLauncherForActivityResult
        busy = "در حال خواندن زیرنویس…"
        error = null
        notice = null
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) { readBoundedSubtitleText(context, uri) }
                val name = uri.lastPathSegment.orEmpty().lowercase()
                val format = when {
                    name.endsWith(".vtt") -> SubtitleFormat.WEBVTT
                    else -> SubtitleFormat.SRT
                }
                val transcript = withContext(Dispatchers.Default) {
                    TranscriptImport.parseSubtitle(
                        text = text,
                        format = format,
                        mediaUri = video.uri,
                        languageTag = "und"
                    )
                }
                store.saveTranscript(transcript)
                notice = "زیرنویس با ${transcript.cues.size} دیالوگ برای «${video.displayName}» ذخیره شد."
                onChanged()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = failure.message ?: "ورود زیرنویس ناموفق بود."
            } finally {
                busy = null
            }
        }
    }

    val speechReadiness = LocalModelCatalog.readiness(
        LocalModelKind.SPEECH_TO_TEXT,
        models,
        runtimeAvailable = speechProvider != null
    )
    val translationReadiness = LocalModelCatalog.readiness(
        LocalModelKind.TRANSLATION,
        models,
        runtimeAvailable = translationProvider != null
    )
    val currentTranscript = remember(selectedVideo?.uri, models.size, notice) {
        selectedVideo?.let { store.transcript(it.uri) }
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
        item { StudioSubHeader("AI Studio", "مدیر مدل، گفتار به متن و ترجمهٔ آفلاین", onBack) }
        item {
            StudioCard {
                Text("انتخاب ویدیوی کاری", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                VideoSelector(videos, selectedVideo, onSelectVideo)
                Text(
                    "زیرنویس واردشده و جست‌وجو به همین ویدیو متصل می‌شود.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Mic, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(8.dp))
                    Text("گفتار به متن (ASR)", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    OsStatusPill(
                        text = when (speechReadiness.status) {
                            LocalAiStatus.READY -> "آماده"
                            LocalAiStatus.MODEL_MISSING -> "مدل نیست"
                            LocalAiStatus.RUNTIME_MISSING -> "موتور نیست"
                            LocalAiStatus.UNSUPPORTED -> "پشتیبانی نمی‌شود"
                        },
                        positive = speechReadiness.isReady
                    )
                }
                Text(speechReadiness.detail, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                speechReadiness.nextStep?.let {
                    Text(it, color = OsPalette.warning, style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { },
                        enabled = false,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = OsPalette.surfaceRaised,
                            disabledContentColor = OsPalette.textMuted
                        )
                    ) { Text("تولید زیرنویس از صدا (غیرفعال)") }
                    OutlinedButton(
                        onClick = {
                            if (selectedVideo == null) {
                                error = "ابتدا یک ویدیو انتخاب کن."
                            } else {
                                transcriptPicker.launch(
                                    arrayOf("application/x-subrip", "text/vtt", "text/plain", "application/octet-stream")
                                )
                            }
                        },
                        enabled = selectedVideo != null && busy == null
                    ) { Text("ورود زیرنویس") }
                }
                Text(
                    "اگر زیرنویس آماده داری، همین حالا می‌توانی آن را وارد و ویرایش کنی. تولید خودکار فقط پس از افزودن موتور بومی و مدل فعال می‌شود.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Language, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(8.dp))
                    Text("ترجمهٔ زیرنویس", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    OsStatusPill(
                        text = if (translationReadiness.isReady) "آماده" else "مدل/موتور نیست",
                        positive = translationReadiness.isReady
                    )
                }
                Text(translationReadiness.detail, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                Text(
                    "زمان‌بندی اصلی هر دیالوگ در خط لولهٔ ترجمه حفظ می‌شود. تا نصب مدل محلی، ترجمه غیرفعال است و هیچ متن ساختگی تولید نمی‌شود.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("مدیر مدل", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    "مصرف: ${LocalModelCatalog.formatSize(modelStore.totalBytes())}",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        if (models.isEmpty()) {
            item { StudioEmpty("هنوز هیچ بستهٔ مدلی وارد نشده است. مدل‌ها در APK همراه نیستند.") }
        } else {
            items(models.size) { index ->
                val model = models[index]
                StudioCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(model.displayName, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${LocalModelCatalog.formatSize(model.sizeBytes)} • ${model.kind.name} • ${model.fileName}",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { modelStore.delete(model) }
                                notice = "مدل حذف شد."
                                onChanged()
                            }
                        }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف مدل", tint = OsPalette.error)
                        }
                    }
                    Text("SHA-256: ${model.sha256.take(16)}…", color = OsPalette.textMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        item {
            StudioCard {
                Text("بسته‌های پیشنهادی (دانلود دستی)", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text(
                    "OS خودش دانلود نمی‌کند. فایل را از منبع رسمی روی گوشی ذخیره کن و با دکمهٔ «ورود فایل مدل» انتخاب کن.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                LocalModelCatalog.definitions.forEach { definition ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(definition.displayName, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${LocalModelCatalog.formatSize(definition.approximateSizeBytes)} • ${definition.license}",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(onClick = { uriHandler.openUri(definition.projectUrl) }) {
                            Icon(Icons.Outlined.Download, contentDescription = null, tint = OsPalette.accent)
                            Spacer(Modifier.width(4.dp))
                            Text("منبع", color = OsPalette.accent)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            pendingDefinitionId = definition.id
                            modelPicker.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = OsPalette.accent)
                        Spacer(Modifier.width(6.dp))
                        Text("ورود فایل مدل", color = OsPalette.textPrimary)
                    }
                }
            }
        }
        if (busy != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            busy!!,
                            color = OsPalette.accent,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        if (importJob != null) {
                            TextButton(onClick = {
                                importCancelRequested = true
                                importJob?.cancel()
                            }) { Text("لغو", color = OsPalette.error) }
                        }
                    }
                    importProgress?.let { (copied, total) ->
                        if (total != null && total > 0L) {
                            OsProgressBar(fraction = copied.toFloat() / total.toFloat())
                            Text(
                                "${LocalModelCatalog.formatSize(copied)} از ${LocalModelCatalog.formatSize(total)}",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        } else {
                            Text(
                                "${LocalModelCatalog.formatSize(copied)} کپی شد",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
        error?.let { item { Text(it, color = OsPalette.error, style = MaterialTheme.typography.bodySmall) } }
        notice?.let { item { Text(it, color = OsPalette.success, style = MaterialTheme.typography.bodySmall) } }
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "حریم خصوصی: زیرنویس‌ها و فراداده در حافظهٔ خصوصی برنامه ذخیره می‌شوند و به هیچ سروری ارسال نمی‌شوند.",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                currentTranscript?.let {
                    Text(
                        "زیرنویس فعلی این ویدیو: ${it.cues.size} دیالوگ • ${it.source.name}",
                        color = OsPalette.success,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
