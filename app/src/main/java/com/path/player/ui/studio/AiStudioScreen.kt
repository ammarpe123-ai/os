package com.path.player.ui.studio

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Subtitles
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsSpacing
import com.path.player.library.LibraryVideo
import com.path.player.studio.InstalledLocalModel
import com.path.player.studio.LocalAiProviders
import com.path.player.studio.LocalAiReadiness
import com.path.player.studio.LocalAiStatus
import com.path.player.studio.LocalModelCatalog
import com.path.player.studio.LocalModelFormat
import com.path.player.studio.LocalModelKind
import com.path.player.studio.LocalModelPackageStore
import com.path.player.studio.ModelDefinition
import com.path.player.studio.ModelInstallPhase
import com.path.player.studio.ModelInstallState
import com.path.player.studio.ModelInstaller
import com.path.player.studio.StudioStore
import com.path.player.studio.SummaryGrounding
import com.path.player.studio.TranscriptInsights
import com.path.player.studio.TranscriptImport
import com.path.player.studio.VideoTranscript
import com.path.player.studio.formatTimestamp
import com.path.player.studio.asr.AsrLanguagePolicy
import com.path.player.studio.asr.TranscriptionCheckpointStore
import com.path.player.studio.asr.TranscriptionService
import com.path.player.studio.asr.TranscriptionUiState
import com.path.player.studio.asr.VoskRuntime
import com.path.player.subtitles.SubtitleFormat
import com.path.player.ui.components.Aurora3Menu
import com.path.player.ui.components.Aurora3MenuItem
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsProgressBar
import com.path.player.ui.components.OsStatusPill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
internal fun AiStudioScreen(
    videos: List<LibraryVideo>,
    selectedVideo: LibraryVideo?,
    onSelectVideo: (LibraryVideo) -> Unit,
    store: StudioStore,
    modelStore: LocalModelPackageStore,
    models: List<InstalledLocalModel>,
    onChanged: () -> Unit,
    onOpenSubtitles: () -> Unit,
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
    var selectedModelId by rememberSaveable { mutableStateOf<String?>(null) }
    var modelMenuExpanded by remember { mutableStateOf(false) }
    var transcriptRevision by remember { mutableStateOf(0) }

    val installer = remember(modelStore) { ModelInstaller(modelStore) }
    var installState by remember { mutableStateOf<ModelInstallState?>(null) }
    var installDefinitionId by remember { mutableStateOf<String?>(null) }
    var installCancelRequested by remember { mutableStateOf(false) }
    var installJob by remember { mutableStateOf<Job?>(null) }
    val busyInstalling = installState?.isBusy == true

    val checkpointStore = remember { TranscriptionCheckpointStore(context) }
    val transcriptionState by TranscriptionService.state.collectAsState()
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    DisposableEffect(Unit) {
        onDispose {
            importCancelRequested = true
            installCancelRequested = true
            installJob?.cancel()
        }
    }

    val voskModels = remember(models) {
        models.filter {
            it.kind == LocalModelKind.SPEECH_TO_TEXT && it.format == LocalModelFormat.VOSK_DIRECTORY
        }
    }
    val preferredModelId = remember(voskModels) {
        AsrLanguagePolicy.preferredModelId(voskModels, emptyList())
    }
    val selectedModel = voskModels.firstOrNull { it.id == selectedModelId }
        ?: voskModels.firstOrNull { it.id == preferredModelId }
        ?: voskModels.firstOrNull()
    val speechProvider = remember(selectedModel?.id, models) {
        selectedModel?.let { LocalAiProviders.speechToText(context, modelStore, it) }
    }
    val catalogReadiness = LocalModelCatalog.readiness(
        kind = LocalModelKind.SPEECH_TO_TEXT,
        installed = models,
        runtimeAvailable = VoskRuntime.isAvailable()
    )
    val speechReadiness = if (catalogReadiness.status == LocalAiStatus.READY && speechProvider == null) {
        LocalAiReadiness(
            status = LocalAiStatus.UNSUPPORTED,
            title = "فایل مدل در دسترس نیست",
            detail = "این مدل در فهرست ثبت شده است، اما پوشهٔ آن در حافظهٔ خصوصی پیدا نشد.",
            nextStep = "مدل را حذف و دوباره وارد کن."
        )
    } else {
        catalogReadiness
    }
    val translationReadiness = LocalModelCatalog.readiness(
        kind = LocalModelKind.TRANSLATION,
        installed = models,
        runtimeAvailable = false
    )

    val activeRunning = transcriptionState as? TranscriptionUiState.Running
    val isAnyTranscribing = activeRunning != null
    val running = activeRunning?.takeIf { it.mediaUri == selectedVideo?.uri }
    val checkpointExists = remember(selectedVideo?.uri, selectedModel?.id, transcriptionState, models) {
        val video = selectedVideo
        val model = selectedModel
        video != null && model != null && !isAnyTranscribing &&
            checkpointStore.exists(video.uri, model.id)
    }

    LaunchedEffect(transcriptionState) {
        when (val value = transcriptionState) {
            is TranscriptionUiState.Completed -> {
                if (value.mediaUri == selectedVideo?.uri) {
                    notice = "زیرنویس آفلاین ذخیره شد: ${value.cueCount} دیالوگ."
                    error = null
                    transcriptRevision++
                    onChanged()
                }
                // Keep Completed observable so the player can attach the new subtitle.
            }
            is TranscriptionUiState.Failed -> {
                if (value.mediaUri == selectedVideo?.uri) error = value.message
                TranscriptionService.resetState()
            }
            is TranscriptionUiState.Cancelled -> {
                if (value.mediaUri == selectedVideo?.uri) {
                    notice = "رونویسی لغو شد؛ پیشرفت ذخیره شد و می‌توانی از همان‌جا ادامه بدهی."
                    onChanged()
                }
                TranscriptionService.resetState()
            }
            else -> Unit
        }
    }

    val startTranscription: (Boolean) -> Unit = { resume ->
        val video = selectedVideo
        val model = selectedModel
        when {
            video == null -> error = "ابتدا یک ویدیو انتخاب کن."
            model == null -> error = "ابتدا یک مدل Vosk را از مدیر مدل وارد کن."
            speechProvider == null -> error = "موتور بومی Vosk روی این دستگاه بارگذاری نشد."
            else -> {
                error = null
                notice = null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                TranscriptionService.start(
                    context = context,
                    mediaUri = video.uri,
                    modelId = model.id,
                    resume = resume,
                    languageTag = model.languageTag
                )
            }
        }
    }

    val startInstall: (ModelDefinition) -> Unit = { definition ->
        error = null
        notice = null
        installCancelRequested = false
        installDefinitionId = definition.id
        installJob = scope.launch {
            try {
                installer.install(
                    definition = definition,
                    onState = { installState = it },
                    shouldCancel = { installCancelRequested }
                )
                selectedModelId = definition.id
                notice = "مدل «${definition.displayName}» نصب شد."
                onChanged()
            } catch (cancelled: CancellationException) {
                notice = "نصب مدل لغو شد؛ دانلود نیمه‌کاره برای ادامه نگه داشته شد."
            } catch (failure: Exception) {
                error = failure.message ?: "نصب مدل ناموفق بود."
            } finally {
                installJob = null
                installDefinitionId = null
            }
        }
    }

    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val definitionId = pendingDefinitionId
        pendingDefinitionId = null
        if (uri == null || definitionId == null) return@rememberLauncherForActivityResult
        val definition = LocalModelCatalog.definition(definitionId) ?: return@rememberLauncherForActivityResult
        busy = if (definition.format == LocalModelFormat.VOSK_DIRECTORY) {
            "در حال استخراج و بررسی مدل…"
        } else {
            "در حال کپی و بررسی مدل…"
        }
        error = null
        notice = null
        importProgress = 0L to null
        importCancelRequested = false
        val job = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (definition.format == LocalModelFormat.VOSK_DIRECTORY) {
                        modelStore.importVoskModel(
                            context = context,
                            uri = uri,
                            definition = definition,
                            onProgress = { copied, total -> importProgress = copied to total },
                            shouldCancel = { importCancelRequested }
                        )
                    } else {
                        modelStore.importModel(
                            context = context,
                            uri = uri,
                            definition = definition,
                            onProgress = { copied, total -> importProgress = copied to total },
                            shouldCancel = { importCancelRequested }
                        )
                    }
                }
                selectedModelId = definition.id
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
                val name = uri.lastPathSegment.orEmpty().lowercase(Locale.ROOT)
                val declaredMime = context.contentResolver.getType(uri)
                val format = when {
                    name.endsWith(".vtt") ||
                        declaredMime == "text/vtt" ||
                        text.trimStart().startsWith("WEBVTT", ignoreCase = true) -> SubtitleFormat.WEBVTT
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
                notice = "زیرنویس با ${OsNumbers.count(transcript.cues.size)} دیالوگ برای «${video.displayName}» ذخیره شد."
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

    // A transcript file can be tens of megabytes, so it is read off the main thread; the previous
    // value stays visible while the new one loads instead of blocking the frame.
    val currentTranscript by produceState<VideoTranscript?>(
        initialValue = null,
        selectedVideo?.uri,
        transcriptRevision,
        store
    ) {
        val uri = selectedVideo?.uri
        value = if (uri == null) null else withContext(Dispatchers.IO) { store.transcript(uri) }
    }
    val insights = remember(currentTranscript) {
        val transcript = currentTranscript
        val cues = transcript?.cues.orEmpty()
        Triple(
            transcript?.let { SummaryGrounding.summarizeAndGround(it, maxLines = 5) },
            TranscriptInsights.suggestTranscriptLanguage(cues),
            TranscriptInsights.detectTranscriptSilences(cues, durationMs = 0L)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding,
            end = OsDimens.screenPadding,
            top = 8.dp,
            bottom = 110.dp
        ),
        verticalArrangement = Arrangement.spacedBy(OsSpacing.md)
    ) {
        item { Os6PageHeader(eyebrow = OsIdentity.EYEBROW_STUDIO, title = "مرکز مدل هوش مصنوعی", subtitle = "مدل‌های گفتار به متن، نصب یک‌ضربه‌ای و رونویسی آفلاین", onBack = onBack) }
        item {
            StudioCard {
                Text("انتخاب ویدیوی کاری", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                VideoSelector(videos, selectedVideo, onSelectVideo)
                Text(
                    "زیرنویس تولیدشده یا واردشده به همین ویدیو متصل می‌شود.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Mic, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(OsSpacing.sm))
                    Text(
                        "گفتار به متن (آفلاین)",
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    OsStatusPill(
                        text = speechStatusLabel(speechReadiness),
                        positive = speechReadiness.isReady
                    )
                }
                Text(speechReadiness.detail, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                speechReadiness.nextStep?.let {
                    Text(it, color = OsPalette.warning, style = MaterialTheme.typography.bodySmall)
                }
                if (voskModels.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { modelMenuExpanded = true },
                            enabled = !isAnyTranscribing && busy == null,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.Mic, contentDescription = null, tint = OsPalette.accent)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                selectedModel?.let {
                                    "${it.displayName} • ${it.languageTag.orEmpty()}"
                                } ?: "انتخاب مدل گفتار",
                                color = OsPalette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Aurora3Menu(
                            expanded = modelMenuExpanded,
                            onDismissRequest = { modelMenuExpanded = false }
                        ) {
                            voskModels.forEach { model ->
                                Aurora3MenuItem(
                                    text = "${model.displayName} • ${model.languageTag.orEmpty()}",
                                    selected = model.id == selectedModelId,
                                    onClick = {
                                        modelMenuExpanded = false
                                        selectedModelId = model.id
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        "زبان خروجی از روی مدل انتخاب‌شده تعیین می‌شود.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Text(
                        "برای فعال‌شدن، آرشیو ZIP رسمی یک مدل Vosk را از بخش مدیر مدل وارد کن.",
                        color = OsPalette.warning,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { startTranscription(checkpointExists) },
                        enabled = selectedVideo != null && speechProvider != null && !isAnyTranscribing && busy == null,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = OsPalette.surfaceRaised,
                            disabledContentColor = OsPalette.textMuted
                        )
                    ) {
                        Text(
                            when {
                                isAnyTranscribing -> "در حال رونویسی…"
                                checkpointExists -> "ادامهٔ رونویسی"
                                else -> "تولید زیرنویس از صدا"
                            }
                        )
                    }
                    if (isAnyTranscribing) {
                        OutlinedButton(onClick = { TranscriptionService.cancel(context) }) {
                            Text("لغو", color = OsPalette.error)
                        }
                    } else {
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
                }
                if (checkpointExists && !isAnyTranscribing) {
                    TextButton(onClick = { startTranscription(false) }) {
                        Text("شروع از ابتدا", color = OsPalette.warning)
                    }
                }
                if (isAnyTranscribing && running == null) {
                    Text(
                        "یک رونویسی دیگر در حال اجراست؛ پس از پایان آن دوباره تلاش کن.",
                        color = OsPalette.warning,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (running != null) {
                    val percent = (running.progress * 100f).toInt().coerceIn(0, 100)
                    Text(
                        "${OsNumbers.percent(percent)} • ${OsNumbers.count(running.words)} کلمهٔ تشخیص‌داده‌شده",
                        color = OsPalette.accent,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OsProgressBar(fraction = running.progress)
                    Text(
                        "این پردازش در سرویس پیش‌زمینه ادامه می‌یابد و با بستن صفحه متوقف نمی‌شود. برای ادامه پس از توقف، نقطهٔ پیشرفت ذخیره می‌شود.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    "صدا فقط روی گوشی رمزگشایی و تحلیل می‌شود. دقت مدل‌های کوچک کامل نیست؛ خروجی را در استودیوی زیرنویس بازبینی کن.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        val activeTranscript = currentTranscript
        if (activeTranscript != null && activeTranscript.isUsable) {
            item {
                val (summary, language, silences) = insights
                StudioCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = OsPalette.accent)
                        Spacer(Modifier.width(OsSpacing.sm))
                        Text(
                            "بینش‌های متن (آفلاین)",
                            color = OsPalette.textPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        OsStatusPill(text = "محلی", positive = true)
                    }
                    Text(
                        "این تحلیل روی همان رونویسی ذخیره‌شده اجرا می‌شود و به شبکه نیاز ندارد. خلاصه استخراجی است: جمله‌های پرتکرار متن انتخاب می‌شوند، متن جدید ساخته نمی‌شود و هر جمله فقط با ارجاع به cueهای همان رونویسی نمایش داده می‌شود.",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    language?.let {
                        Text(
                            "زبان پیشنهادی: ${it.label} • اطمینان ${OsNumbers.toPersian("%.0f".format(it.confidence * 100))}٪",
                            color = OsPalette.textPrimary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(it.basis, color = OsPalette.textMuted, style = MaterialTheme.typography.labelSmall)
                    }
                    if (summary != null && summary.isAvailable) {
                        Text("خلاصهٔ استخراجی با ارجاع به متن", color = OsPalette.textPrimary, style = MaterialTheme.typography.labelMedium)
                        summary.sentences.forEach { line ->
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(
                                    formatTimestamp(line.startMs),
                                    color = OsPalette.accent,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    line.text,
                                    color = OsPalette.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                "مرجع cue: ${line.cueIds.joinToString("، ") { OsNumbers.count(it + 1) }}",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (summary.dropped.isNotEmpty()) {
                            Text(
                                "${OsNumbers.count(summary.dropped.size)} خط به‌دلیل ارجاع نامعتبر به متن حذف شد.",
                                color = OsPalette.warning,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    } else {
                        Text(
                            if (currentTranscript?.cues.isNullOrEmpty()) {
                                "برای این ویدیو رونویسی ذخیره نشده است؛ خلاصه‌ای وجود ندارد."
                            } else {
                                "جملهٔ قابل استناد به همین رونویسی پیدا نشد؛ خلاصه‌ای ساخته نمی‌شود."
                            },
                            color = OsPalette.warning,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        if (silences.isEmpty()) {
                            "سکوت بلندِ محسوسی بین دیالوگ‌ها پیدا نشد."
                        } else {
                            "${OsNumbers.count(silences.size)} بازهٔ سکوت بالای ۲ ثانیه پیدا شد؛ برای پرش‌های دستی از نوار زمان استفاده کن."
                        },
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        "جست‌وجوی متن و ویرایش زمان‌بندی در استودیوی زیرنویس انجام می‌شود.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Language, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(OsSpacing.sm))
                    Text(
                        "ترجمهٔ زیرنویس",
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    OsStatusPill(text = "غیرفعال", positive = false)
                }
                Text(
                    translationReadiness.detail,
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "در این نسخه هیچ موتور ترجمهٔ آفلاین همراه نیست و ترجمه شبیه‌سازی نمی‌شود. زمان‌بندی اصلی دیالوگ‌ها برای افزودن موتور در آینده حفظ می‌شود.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "مدیر مدل",
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "مصرف: ${OsNumbers.size(modelStore.totalBytes())}",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        if (models.isEmpty()) {
            item { StudioEmpty("هنوز هیچ بستهٔ مدلی وارد نشده است. مدل‌ها در APK همراه نیستند.") }
        } else {
            // Stable identity keeps recomposition scoped to the package that changed.
            itemsIndexed(models, key = { index, model -> model.fileName + "#" + index }) { _, model ->
                StudioCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OsSpacing.xxs)) {
                            Text(model.displayName, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${OsNumbers.size(model.sizeBytes)} • ${model.languageTag ?: "بدون زبان"} • " +
                                    (if (model.isRunnableByBundledRuntime) "Vosk" else "ناسازگار با موتور"),
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                model.fileName,
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { modelStore.delete(model) }
                                    if (selectedModelId == model.id) selectedModelId = null
                                    notice = "مدل حذف شد."
                                    onChanged()
                                }
                            },
                            enabled = !isAnyTranscribing && busy == null
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف مدل", tint = OsPalette.error)
                        }
                    }
                    SelectionContainer {
                        Text(
                            "SHA-256: ${model.sha256}",
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (!model.isRunnableByBundledRuntime) {
                        Text(
                            "این بسته با موتور همراه Vosk اجرا نمی‌شود؛ برای رونویسی یک مدل Vosk وارد کن.",
                            color = OsPalette.warning,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
        item {
            StudioCard {
                Text("مرکز مدل هوش مصنوعی — مدل‌های رسمی Vosk", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text(
                    "دانلود اختیاری و یک‌ضربه‌ای است و فقط با لمس دکمه آغاز می‌شود. فایل‌ها از منبع رسمی HTTPS (alphacephei.com/vosk/models) در حافظهٔ خصوصی برنامه ذخیره، بررسی و استخراج می‌شوند. Vosk برای این آرشیوها checksum رسمی منتشر نمی‌کند؛ بنابراین سلامت با HTTPS، بازکردن ZIP و بررسی ساختار مدل (am/final.mdl، conf/model.conf، graph/*.fst) تأیید می‌شود.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                LocalModelCatalog.definitions.forEach { definition ->
                    val isInstalled = models.any { it.id == definition.id }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OsSpacing.xxs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(definition.displayName, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                                if (isInstalled) {
                                    Spacer(Modifier.width(6.dp))
                                    OsStatusPill("نصب‌شده", positive = true)
                                }
                            }
                            Text(
                                (definition.languageDisplayName ?: definition.languageTag ?: "زبان نامشخص") + " • " +
                                    "آرشیو ${OsNumbers.size(definition.approximateSizeBytes)} • " +
                                    "نصب ${OsNumbers.size(definition.approximateInstalledBytes)} • " +
                                    definition.license,
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                definition.description,
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(onClick = {
                            runCatching { uriHandler.openUri(definition.downloadUrl ?: definition.projectUrl) }
                                .onFailure { error = "مرورگر برای باز کردن صفحهٔ مدل در دسترس نیست." }
                        }) {
                            Icon(Icons.Outlined.Download, contentDescription = null, tint = OsPalette.accent)
                            Spacer(Modifier.width(OsSpacing.xs))
                            Text("منبع", color = OsPalette.accent)
                        }
                    }
                    if (definition.canDownloadInApp) {
                        val thisBusy = busyInstalling && installDefinitionId == definition.id
                        if (thisBusy) {
                            val state = installState
                            val label = when (state?.phase) {
                                ModelInstallPhase.PREPARING -> "آماده‌سازی…"
                                ModelInstallPhase.DOWNLOADING -> "دانلود مدل…"
                                ModelInstallPhase.VERIFYING -> "بررسی آرشیو…"
                                ModelInstallPhase.EXTRACTING -> "استخراج مدل…"
                                else -> "در حال نصب…"
                            }
                            Text(label, color = OsPalette.accent, style = MaterialTheme.typography.bodySmall)
                            val fraction = if (state?.phase == ModelInstallPhase.EXTRACTING) {
                                state.extractedTotalBytes?.takeIf { it > 0L }?.let {
                                    (state.extractedBytes.toFloat() / it.toFloat()).coerceIn(0f, 1f)
                                } ?: 0f
                            } else {
                                state?.fraction ?: 0f
                            }
                            OsProgressBar(fraction = fraction)
                            TextButton(onClick = {
                                installCancelRequested = true
                                installJob?.cancel()
                            }) { Text("لغو نصب", color = OsPalette.error) }
                        } else {
                            Button(
                                onClick = { startInstall(definition) },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !isAnyTranscribing && busy == null && !busyInstalling,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OsPalette.accent,
                                    contentColor = OsPalette.onAccent
                                )
                            ) {
                                Icon(Icons.Outlined.CloudDownload, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when {
                                        isInstalled -> "نصب دوباره"
                                        installer.hasPartialDownload(definition.id) -> "ادامهٔ دانلود و نصب"
                                        else -> "دانلود و نصب (یک ضربه)"
                                    }
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            pendingDefinitionId = definition.id
                            modelPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isAnyTranscribing && busy == null && !busyInstalling,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = OsPalette.accent)
                        Spacer(Modifier.width(6.dp))
                        Text("ورود دستی آرشیو مدل (.zip)", color = OsPalette.textPrimary)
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
                                "${OsNumbers.size(copied)} از ${OsNumbers.size(total)}",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        } else {
                            Text(
                                "${OsNumbers.size(copied)} پردازش شد",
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
                    Spacer(Modifier.width(OsSpacing.sm))
                    Text(
                        "حریم خصوصی: صدا، زیرنویس‌ها و فراداده در حافظهٔ خصوصی برنامه می‌مانند و به هیچ سروری ارسال نمی‌شوند.",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                currentTranscript?.let { transcript ->
                    Text(
                        "زیرنویس فعلی این ویدیو: ${OsNumbers.count(transcript.cues.size)} دیالوگ • ${transcript.source.name}",
                        color = OsPalette.success,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = onOpenSubtitles,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.Subtitles, contentDescription = null, tint = OsPalette.accent)
                        Spacer(Modifier.width(6.dp))
                        Text("ویرایش، خروجی SRT/VTT و افزودن به پخش‌کننده", color = OsPalette.textPrimary)
                    }
                }
            }
        }
    }
}

private fun speechStatusLabel(readiness: LocalAiReadiness): String = when (readiness.status) {
    LocalAiStatus.READY -> "آماده"
    LocalAiStatus.MODEL_MISSING -> "مدل نیست"
    LocalAiStatus.RUNTIME_MISSING -> "موتور نیست"
    LocalAiStatus.UNSUPPORTED -> "ناسازگار"
}
