package com.path.player.ui.studio

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsPalette
import com.path.player.library.LibraryVideo
import com.path.player.studio.InstalledLocalModel
import com.path.player.studio.LocalAiProviders
import com.path.player.studio.LocalModelCatalog
import com.path.player.studio.LocalModelFormat
import com.path.player.studio.LocalModelKind
import com.path.player.studio.LocalModelPackageStore
import com.path.player.studio.ModelInstallPhase
import com.path.player.studio.ModelInstallState
import com.path.player.studio.ModelInstaller
import com.path.player.studio.asr.TranscriptionCheckpointStore
import com.path.player.studio.asr.TranscriptionService
import com.path.player.studio.asr.TranscriptionUiState
import com.path.player.studio.asr.VoskRuntime
import com.path.player.ui.components.OsFilterChip
import com.path.player.ui.components.OsProgressBar
import com.path.player.ui.components.OsStatusPill
import com.path.player.ui.components.formatFileSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * One-tap offline subtitle creation. The user picks a language, installs the official Vosk
 * model if needed, and transcription starts automatically for the same selected video.
 * Vosk performs speech-to-text only; translation is never implied.
 */
@Composable
internal fun AutoSubtitlePanel(
    selectedVideo: LibraryVideo?,
    onChanged: () -> Unit,
    onTranscriptGenerated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modelStore = remember(context) { LocalModelPackageStore(context) }
    val installer = remember(modelStore) { ModelInstaller(modelStore) }
    val checkpointStore = remember(context) { TranscriptionCheckpointStore(context) }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val catalog = remember {
        LocalModelCatalog.downloadable.filter { it.kind == LocalModelKind.SPEECH_TO_TEXT }
    }
    var models by remember { mutableStateOf(modelStore.installed()) }
    var selectedModelId by rememberSaveable {
        mutableStateOf(
            models.firstOrNull { it.format == LocalModelFormat.VOSK_DIRECTORY }?.id
                ?: catalog.firstOrNull()?.id.orEmpty()
        )
    }
    var installState by remember { mutableStateOf<ModelInstallState?>(null) }
    var installJob by remember { mutableStateOf<Job?>(null) }
    var cancelRequested by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    val transcriptionState by TranscriptionService.state.collectAsState()
    val running = transcriptionState as? TranscriptionUiState.Running
    val isTranscribing = running != null

    val definition = LocalModelCatalog.definition(selectedModelId)
    val installed: InstalledLocalModel? = models.firstOrNull {
        it.id == selectedModelId && it.format == LocalModelFormat.VOSK_DIRECTORY
    }
    val providerReady = installed != null &&
        VoskRuntime.isAvailable() &&
        modelStore.modelDirectory(installed) != null
    val busyInstalling = installState?.isBusy == true
    val hasPartial = definition != null && installer.hasPartialDownload(definition.id)
    val checkpointExists = remember(selectedVideo?.uri, installed?.id, transcriptionState, models) {
        val video = selectedVideo
        val model = installed
        video != null && model != null && !isTranscribing && checkpointStore.exists(video.uri, model.id)
    }

    DisposableEffect(Unit) {
        onDispose {
            cancelRequested = true
            installJob?.cancel()
        }
    }

    LaunchedEffect(transcriptionState) {
        when (val value = transcriptionState) {
            is TranscriptionUiState.Completed -> {
                if (value.mediaUri == selectedVideo?.uri) {
                    notice = "زیرنویس آفلاین ساخته شد: ${value.cueCount} دیالوگ."
                    error = null
                    onTranscriptGenerated()
                    onChanged()
                }
                TranscriptionService.resetState()
            }
            is TranscriptionUiState.Failed -> {
                error = value.message
                TranscriptionService.resetState()
            }
            is TranscriptionUiState.Cancelled -> {
                notice = "رونویسی لغو شد؛ پیشرفت برای ادامه ذخیره شد."
                onChanged()
                TranscriptionService.resetState()
            }
            else -> Unit
        }
    }

    fun startTranscription(resume: Boolean) {
        val video = selectedVideo
        val model = installed
        when {
            video == null -> error = "ابتدا یک ویدیو انتخاب کن."
            model == null -> error = "مدل زبان را ابتدا نصب کن."
            !providerReady -> error = "موتور بومی Vosk روی این دستگاه بارگذاری نشد."
            else -> {
                error = null
                notice = null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                TranscriptionService.start(context, video.uri, model.id, resume)
            }
        }
    }

    fun installThenTranscribe() {
        val target = definition ?: run {
            error = "مدل زبان انتخاب نشده است."
            return
        }
        error = null
        notice = null
        cancelRequested = false
        installJob = scope.launch {
            try {
                installer.install(
                    definition = target,
                    onState = { installState = it },
                    shouldCancel = { cancelRequested }
                )
                models = modelStore.installed()
                selectedModelId = target.id
                installState = ModelInstallState(target.id, ModelInstallPhase.INSTALLED)
                val video = selectedVideo
                val installedModel = modelStore.installed().firstOrNull { it.id == target.id }
                val runnable = installedModel != null &&
                    VoskRuntime.isAvailable() &&
                    modelStore.modelDirectory(installedModel) != null
                when {
                    video == null -> notice = "مدل «${target.displayName}» نصب شد. برای شروع، یک ویدیو انتخاب کن."
                    !runnable -> notice = "مدل نصب شد، اما موتور بومی Vosk روی این دستگاه بارگذاری نشد."
                    else -> {
                        notice = "مدل «${target.displayName}» نصب شد. رونویسی برای همان ویدیو شروع می‌شود."
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        TranscriptionService.start(context, video.uri, target.id, false)
                    }
                }
            } catch (cancelled: CancellationException) {
                notice = "نصب مدل لغو شد؛ دانلود نیمه‌کاره برای ادامه نگه داشته شد."
            } catch (failure: Exception) {
                error = failure.message ?: "نصب مدل ناموفق بود."
            } finally {
                installJob = null
            }
        }
    }

    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Mic, contentDescription = null, tint = OsPalette.accent)
            Spacer(Modifier.width(8.dp))
            Text(
                "ساخت زیرنویس خودکار (آفلاین)",
                color = OsPalette.textPrimary,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            OsStatusPill(
                text = when {
                    installed != null && providerReady -> "آماده"
                    installed != null -> "موتور نیست"
                    else -> "مدل نیست"
                },
                positive = installed != null && providerReady
            )
        }
        Text(
            if (selectedVideo != null) "ویدیوی کاری: ${selectedVideo.displayName}" else "ابتدا از بالای صفحه یک ویدیو انتخاب کن.",
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(catalog, key = { it.id }) { item ->
                val isInstalled = models.any { it.id == item.id }
                OsFilterChip(
                    text = (item.languageDisplayName ?: item.languageTag ?: item.displayName) +
                        if (isInstalled) " ✓" else "",
                    selected = selectedModelId == item.id,
                    onClick = {
                        if (!busyInstalling && !isTranscribing) {
                            selectedModelId = item.id
                            installState = null
                            error = null
                            notice = null
                        }
                    }
                )
            }
        }

        definition?.let { model ->
            Text(
                model.capabilities,
                color = OsPalette.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "آرشیو ${formatFileSize(model.approximateSizeBytes)} • نصب‌شده ${formatFileSize(model.approximateInstalledBytes)} • ${model.license}",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "فضای آزاد فعلی: ${formatFileSize(modelStore.availableSpaceBytes())} • منبع رسمی: alphacephei.com/vosk/models",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall
            )
        }

        if (installed == null) {
            Text(
                "دانلود اختیاری است و فقط با لمس دکمهٔ زیر آغاز می‌شود. مدل در حافظهٔ خصوصی برنامه ذخیره می‌شود. اگر از دادهٔ همراه استفاده می‌کنی، حجم آرشیو را در نظر بگیر.",
                color = OsPalette.warning,
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (busyInstalling) {
            val state = installState
            val label = when (state?.phase) {
                ModelInstallPhase.PREPARING -> "آماده‌سازی…"
                ModelInstallPhase.DOWNLOADING -> "در حال دانلود مدل…"
                ModelInstallPhase.VERIFYING -> "بررسی سلامت آرشیو…"
                ModelInstallPhase.EXTRACTING -> "استخراج و بررسی ساختار مدل…"
                else -> "در حال نصب…"
            }
            Text(label, color = OsPalette.accent, style = MaterialTheme.typography.bodySmall)
            when (state?.phase) {
                ModelInstallPhase.EXTRACTING -> {
                    val fraction = state.extractedTotalBytes?.takeIf { it > 0L }?.let {
                        (state.extractedBytes.toFloat() / it.toFloat()).coerceIn(0f, 1f)
                    }
                    OsProgressBar(fraction = fraction ?: 0f)
                    Text(
                        "${formatFileSize(state.extractedBytes)} استخراج شد",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                else -> {
                    OsProgressBar(fraction = state?.fraction ?: 0f)
                    state?.let {
                        Text(
                            if (it.totalBytes != null) {
                                "${formatFileSize(it.downloadedBytes)} از ${formatFileSize(it.totalBytes)}"
                            } else {
                                "${formatFileSize(it.downloadedBytes)} دانلود شد"
                            },
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    cancelRequested = true
                    installJob?.cancel()
                }
            ) {
                Icon(Icons.Outlined.Stop, contentDescription = null, tint = OsPalette.error)
                Spacer(Modifier.width(6.dp))
                Text("لغو نصب", color = OsPalette.error)
            }
        } else if (installed == null) {
            Button(
                onClick = { installThenTranscribe() },
                enabled = selectedVideo != null && definition != null,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OsPalette.accent,
                    contentColor = OsPalette.onAccent
                )
            ) {
                Icon(Icons.Outlined.CloudDownload, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (hasPartial) "ادامهٔ دانلود و نصب مدل" else "دانلود و نصب مدل (یک ضربه)")
            }
            if (hasPartial) {
                Text(
                    "بخش نیمه‌کارهٔ دانلود (${formatFileSize(installer.partialBytes(selectedModelId))}) برای ادامه نگه داشته شده است.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            if (installState?.phase == ModelInstallPhase.FAILED) {
                TextButton(onClick = { installThenTranscribe() }) {
                    Text("تلاش دوباره", color = OsPalette.accent)
                }
            }
        } else if (!providerReady) {
            Text(
                "مدل نصب شده اما کتابخانهٔ بومی Vosk بارگذاری نشد؛ معماری پردازنده یا نسخهٔ نصب را بررسی کن.",
                color = OsPalette.error,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { startTranscription(checkpointExists) },
                    enabled = selectedVideo != null && !isTranscribing,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OsPalette.accent,
                        contentColor = OsPalette.onAccent
                    )
                ) {
                    Text(
                        when {
                            isTranscribing -> "در حال رونویسی…"
                            checkpointExists -> "ادامهٔ رونویسی"
                            else -> "ساخت زیرنویس خودکار"
                        }
                    )
                }
                if (checkpointExists) {
                    OutlinedButton(
                        onClick = { startTranscription(false) },
                        enabled = !isTranscribing
                    ) { Text("از ابتدا") }
                }
            }
            if (isTranscribing) {
                val percent = ((running?.progress ?: 0f) * 100f).toInt().coerceIn(0, 100)
                Text(
                    "$percent٪ • ${running?.words ?: 0} کلمه • در سرویس پیش‌زمینه ادامه می‌یابد",
                    color = OsPalette.accent,
                    style = MaterialTheme.typography.bodySmall
                )
                OsProgressBar(fraction = running?.progress ?: 0f)
                OutlinedButton(onClick = { TranscriptionService.cancel(context) }) {
                    Text("لغو رونویسی", color = OsPalette.error)
                }
            }
        }

        Text(
            "Vosk فقط گفتار را به متن تبدیل می‌کند و ترجمه انجام نمی‌دهد. صدا روی گوشی پردازش می‌شود و جایی ارسال نمی‌شود. دقت مدل کوچک تقریبی است؛ خروجی را در همین صفحه بازبینی کن.",
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.labelSmall
        )
        error?.let { Text(it, color = OsPalette.error, style = MaterialTheme.typography.bodySmall) }
        notice?.let { Text(it, color = OsPalette.success, style = MaterialTheme.typography.bodySmall) }
    }
}
