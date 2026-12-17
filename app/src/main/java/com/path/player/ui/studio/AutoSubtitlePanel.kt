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
import com.path.player.core.model.MediaIdentity
import com.path.player.designsystem.OsPalette
import com.path.player.library.LibraryVideo
import com.path.player.studio.InstalledLocalModel
import com.path.player.studio.LocalModelCatalog
import com.path.player.studio.LocalModelFormat
import com.path.player.studio.LocalModelKind
import com.path.player.studio.LocalModelPackageStore
import com.path.player.studio.ModelInstallManager
import com.path.player.studio.ModelInstallPhase
import com.path.player.studio.ModelInstaller
import com.path.player.services.MlKitTranslationProvider
import com.path.player.services.TranslationLanguages
import com.path.player.studio.asr.AsrEnginePreference
import com.path.player.studio.asr.AsrEngineRegistry
import com.path.player.studio.asr.AsrLanguagePolicy
import com.path.player.studio.asr.TranscriptionCheckpointStore
import com.path.player.studio.asr.TranscriptionPresentationPolicy
import com.path.player.studio.asr.TranscriptionService
import com.path.player.studio.asr.TranscriptionUiState
import com.path.player.studio.asr.VoskRuntime
import com.path.player.ui.components.OsFilterChip
import com.path.player.ui.components.OsProgressBar
import com.path.player.ui.components.OsStatusPill
import com.path.player.ui.components.formatFileSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Target languages offered in the player sheet; the source must be an English ASR model. */
private val TARGET_LANGUAGE_TAGS = listOf("fa", "ar", "tr", "de", "fr", "es", "ru", "zh", "hi", "ur")

/**
 * One-tap offline subtitle creation. The user picks a source model and an optional target
 * language, installs the official Vosk model if needed, and transcription starts for the
 * active video. Vosk performs ASR; translation is a separate, explicitly labelled ML Kit step.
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
    // Installs are owned by the application, not this composable, so navigating away
    // neither cancels a download nor starts a duplicate one.
    val installManager = remember(context) { ModelInstallManager.get(context) }
    val checkpointStore = remember(context) { TranscriptionCheckpointStore(context) }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val catalog = remember {
        LocalModelCatalog.downloadable.filter { it.kind == LocalModelKind.SPEECH_TO_TEXT }
    }
    var models by remember { mutableStateOf(modelStore.installed()) }
    var selectedModelId by rememberSaveable {
        mutableStateOf(AsrLanguagePolicy.preferredModelId(models, catalog).orEmpty())
    }
    val installStates by installManager.states.collectAsState()
    val installState = installStates[selectedModelId]
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var warning by remember { mutableStateOf<String?>(null) }

    val transcriptionState by TranscriptionService.state.collectAsState()
    val running = transcriptionState as? TranscriptionUiState.Running
    val isTranscribing = running != null
    val runningForThisVideo = running != null &&
        TranscriptionPresentationPolicy.belongsToCurrentMedia(running.mediaUri, selectedVideo?.uri)
    val otherVideoTranscribing = running != null && !runningForThisVideo
    val vaultMedia = selectedVideo?.uri?.let(MediaIdentity::isVault) == true

    val definition = LocalModelCatalog.definition(selectedModelId)
    val installed: InstalledLocalModel? = models.firstOrNull {
        it.id == selectedModelId && it.format == LocalModelFormat.VOSK_DIRECTORY
    }
    val selectableEngines = remember { AsrEnginePreference.selectable() }
    val allEngines = remember { AsrEngineRegistry.engines() }
    var selectedEngine by remember { mutableStateOf(AsrEnginePreference.load(context)) }
    var targetLanguageTag by rememberSaveable { mutableStateOf<String?>(null) }
    val targetLanguageName = targetLanguageTag?.let(TranslationLanguages::displayName)
    val sourceLanguageTag = installed?.languageTag ?: definition?.languageTag
    val requestedTargetTag = targetLanguageTag
    val translationSupported = sourceLanguageTag != null && requestedTargetTag != null &&
        MlKitTranslationProvider.isSupported(sourceLanguageTag, requestedTargetTag)
    val sourceIsEnglish = TranslationLanguages.baseCode(sourceLanguageTag.orEmpty()) == "en"
    val translationReady = targetLanguageTag == null || (sourceIsEnglish && translationSupported)
    val languageCompatibility = installed?.let {
        AsrLanguagePolicy.checkModel(definition?.languageTag, it, definition)
    }
    val modelCompatible = languageCompatibility?.compatible == true
    val providerReady = installed != null &&
        VoskRuntime.isAvailable() &&
        modelStore.modelDirectory(installed) != null &&
        modelCompatible
    val busyInstalling = installState?.isBusy == true || installManager.isRunning(selectedModelId)
    val hasPartial = definition != null && installer.hasPartialDownload(definition.id)
    val checkpointExists = remember(selectedVideo?.uri, installed?.id, transcriptionState, models) {
        val video = selectedVideo
        val model = installed
        video != null && model != null && !isTranscribing && checkpointStore.exists(video.uri, model.id)
    }

    LaunchedEffect(installStates, selectedModelId) {
        if (installStates[selectedModelId]?.phase == ModelInstallPhase.INSTALLED) {
            models = modelStore.installed()
        }
    }

    LaunchedEffect(transcriptionState) {
        when (val value = transcriptionState) {
            is TranscriptionUiState.Completed -> {
                if (value.mediaUri == selectedVideo?.uri) {
                    if (value.attachmentPath.isNullOrBlank()) {
                        // Never announce success without a durable subtitle file.
                        error = "زیرنویس تولید شد اما فایل ذخیره نشد؛ خروجی معتبر نیست. دوباره تلاش کن."
                        notice = null
                    } else {
                        val extras = buildList {
                            if (value.lowConfidenceCues > 0) add("${value.lowConfidenceCues} دیالوگ کم‌اطمینان")
                            if (value.normalizationApplied) add("نویسه‌های فارسی یکسان‌سازی شد")
                        }
                        notice = buildString {
                            append("زیرنویس ساخته و ذخیره شد: ${value.cueCount} دیالوگ.")
                            if (extras.isNotEmpty()) append(" • ").append(extras.joinToString(" • "))
                        }
                        warning = value.warnings.firstOrNull()
                        error = null
                        onTranscriptGenerated()
                        onChanged()
                    }
                }
                // Keep Completed observable so the player can attach it even when
                // this panel is not composed at the moment transcription finishes.
            }
            is TranscriptionUiState.Failed -> {
                error = value.message
                TranscriptionService.resetState()
            }
            is TranscriptionUiState.Cancelled -> {
                notice = value.message ?: "رونویسی لغو شد؛ پیشرفت برای ادامه ذخیره شد."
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
            MediaIdentity.isVault(video.uri) -> error =
                "زیرنویس رسانهٔ گنجینه نباید بیرون از گنجینه ذخیره شود؛ این رسانه در فهرست زیرنویس‌های رمزنگاری‌نشده قرار نمی‌گیرد."
            model == null -> error = "مدل زبان را ابتدا نصب کن."
            !modelCompatible -> error = languageCompatibility?.reason
                ?: "زبان مدل با زبان انتخاب‌شده هم‌خوان نیست."
            !providerReady -> error = "موتور بومی Vosk روی این دستگاه بارگذاری نشد."
            selectedEngine == null -> error = "هیچ موتور گفتار به متن قابل اجرایی روی این دستگاه پیدا نشد."
            targetLanguageTag != null && !translationSupported -> error =
                "برای ساخت زیرنویس ${targetLanguageName.orEmpty()}، ابتدا مدل گفتار انگلیسی را نصب و انتخاب کن؛ " +
                    "سپس مدل ترجمهٔ انگلیسی→${targetLanguageName.orEmpty()} در اولین استفاده با رضایت دانلود می‌شود."
            else -> {
                error = null
                notice = null
                warning = null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                TranscriptionService.start(
                    context = context,
                    mediaUri = video.uri,
                    modelId = model.id,
                    resume = resume,
                    languageTag = definition?.languageTag ?: model.languageTag,
                    targetLanguageTag = targetLanguageTag
                )
            }
        }
    }

    fun installThenTranscribe() {
        if (selectedVideo?.uri?.let(MediaIdentity::isVault) == true) {
            error = "زیرنویس رسانهٔ گنجینه نباید بیرون از گنجینه ذخیره شود."
            return
        }
        val target = definition ?: run {
            error = "مدل زبان انتخاب نشده است."
            return
        }
        error = null
        notice = null
        warning = null
        scope.launch {
            try {
                val installedModel = installManager.installAndAwait(target)
                models = modelStore.installed()
                selectedModelId = target.id
                val video = selectedVideo
                val runnable = VoskRuntime.isAvailable() &&
                    modelStore.modelDirectory(installedModel) != null
                val targetTag = targetLanguageTag
                val translationOk = targetTag == null ||
                    MlKitTranslationProvider.isSupported(
                        installedModel.languageTag.orEmpty(),
                        targetTag
                    )
                when {
                    video == null -> notice = "مدل «${target.displayName}» نصب شد. برای شروع، یک ویدیو انتخاب کن."
                    !runnable -> notice = "مدل نصب شد، اما موتور بومی Vosk روی این دستگاه بارگذاری نشد."
                    !translationOk -> error =
                        "مدل نصب شد، اما ترجمهٔ «${installedModel.languageTag}» به " +
                            "«${targetLanguageName.orEmpty()}» پشتیبانی نمی‌شود. مدل گفتار انگلیسی را انتخاب کن."
                    else -> {
                        notice = if (targetLanguageTag != null) {
                            "مدل «${target.displayName}» نصب شد. رونویسی و ترجمهٔ " +
                                "«${targetLanguageName.orEmpty()}» برای همان ویدیو شروع می‌شود."
                        } else {
                            "مدل «${target.displayName}» نصب شد. رونویسی برای همان ویدیو شروع می‌شود."
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        TranscriptionService.start(
                            context = context,
                            mediaUri = video.uri,
                            modelId = target.id,
                            resume = false,
                            languageTag = target.languageTag,
                            targetLanguageTag = targetLanguageTag
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                notice = if (installManager.state(target.id)?.phase == ModelInstallPhase.CANCELLED) {
                    "نصب مدل لغو شد؛ دانلود نیمه‌کاره برای ادامه نگه داشته شد."
                } else {
                    "دانلود مدل در پس‌زمینه ادامه دارد؛ وقتی برگشتی پیشرفت را می‌بینی."
                }
            } catch (failure: Exception) {
                error = failure.message ?: "نصب مدل ناموفق بود."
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
        if (vaultMedia) {
            Text(
                "این رسانه در گنجینهٔ خصوصی است؛ ساخت زیرنویس و ذخیرهٔ متن بیرون از گنجینه انجام نمی‌شود.",
                color = OsPalette.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Text("موتور گفتار به متن:", color = OsPalette.textMuted, style = MaterialTheme.typography.labelMedium)
        if (selectableEngines.isEmpty()) {
            Text(
                "هیچ موتور گفتار به متنی روی این دستگاه قابل اجرا نیست. کتابخانهٔ بومی Vosk بارگذاری نشد.",
                color = OsPalette.error,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(selectableEngines, key = { it.id.providerId }) { engine ->
                    val isDefault = engine.id == AsrEngineRegistry.defaultEngine()
                    OsFilterChip(
                        text = engine.id.displayName + if (isDefault) " • پیش‌فرض" else "",
                        selected = selectedEngine?.id == engine.id,
                        onClick = {
                            if (!isTranscribing) {
                                selectedEngine = engine
                                AsrEnginePreference.save(context, engine.id)
                                error = null
                                warning = null
                            }
                        }
                    )
                }
            }
            allEngines.filterNot { it.canRunInference }.forEach { engine ->
                TextButton(onClick = { warning = engine.blocker }) {
                    Text(
                        "${engine.id.displayName} • در دسترس نیست",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
        Text(
            "فقط موتورهای واقعاً قابل اجرا قابل انتخاب‌اند. Whisper.cpp در این ساخت اجرا نمی‌شود و انتخاب آن ممکن نیست.",
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.labelSmall
        )

        Text("زبان مقصد زیرنویس:", color = OsPalette.textMuted, style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            item {
                OsFilterChip(
                    text = "بدون ترجمه",
                    selected = targetLanguageTag == null,
                    onClick = {
                        if (!isTranscribing) {
                            targetLanguageTag = null
                            error = null
                            warning = null
                        }
                    }
                )
            }
            items(TARGET_LANGUAGE_TAGS, key = { it }) { tag ->
                OsFilterChip(
                    text = TranslationLanguages.displayName(tag),
                    selected = targetLanguageTag == tag,
                    onClick = {
                        if (!isTranscribing) {
                            targetLanguageTag = tag
                            error = null
                            warning = null
                            val english = catalog.firstOrNull {
                                TranslationLanguages.baseCode(it.languageTag.orEmpty()) == "en"
                            }
                            if (english != null && selectedModelId != english.id) {
                                selectedModelId = english.id
                            }
                        }
                    }
                )
            }
        }
        if (targetLanguageTag != null) {
            Text(
                "منبع: گفتار انگلیسی ← مقصد: ${targetLanguageName.orEmpty()}. رونویسی با مدل انگلیسی Vosk انجام می‌شود " +
                    "و سپس متن با مدل ترجمهٔ روی‌دستگاه ML Kit برگردانده می‌شود. زمان‌بندی دیالوگ‌ها حفظ می‌شود.",
                color = OsPalette.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "مدل ترجمهٔ انگلیسی→${targetLanguageName.orEmpty()} در اولین استفاده با رضایت تو دانلود می‌شود و " +
                    "سپس آفلاین اجرا می‌شود؛ متن زیرنویس به سرورهای پروژه ارسال نمی‌شود.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall
            )
            if (!sourceIsEnglish) {
                Text(
                    "مدل انتخاب‌شده انگلیسی نیست. برای این حالت مدل «English (US)» را انتخاب یا نصب کن.",
                    color = OsPalette.error,
                    style = MaterialTheme.typography.bodySmall
                )
            } else if (!translationSupported) {
                Text(
                    "ترجمهٔ این زبان به «${targetLanguageName.orEmpty()}» با موتور روی‌دستگاه پشتیبانی نمی‌شود.",
                    color = OsPalette.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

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
                            error = null
                            notice = null
                        }
                    }
                )
            }
        }

        definition?.let { model ->
            Text(
                "زبان: ${model.languageDisplayName ?: model.languageTag ?: "نامشخص"} • مدل: ${model.displayName}",
                color = OsPalette.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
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
                onClick = { installManager.cancel(selectedModelId) }
            ) {
                Icon(Icons.Outlined.Stop, contentDescription = null, tint = OsPalette.error)
                Spacer(Modifier.width(6.dp))
                Text("لغو نصب", color = OsPalette.error)
            }
        } else if (installed == null) {
            Button(
                onClick = { installThenTranscribe() },
                enabled = selectedVideo != null && !vaultMedia && definition != null && translationReady,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OsPalette.accent,
                    contentColor = OsPalette.onAccent
                )
            ) {
                Icon(Icons.Outlined.CloudDownload, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(
                    when {
                        hasPartial -> "ادامهٔ دانلود و نصب مدل"
                        targetLanguageTag != null ->
                            "دانلود مدل انگلیسی و ساخت زیرنویس ${targetLanguageName.orEmpty()}"
                        else -> "دانلود و نصب مدل (یک ضربه)"
                    }
                )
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
                    enabled = selectedVideo != null && !vaultMedia && !isTranscribing && translationReady,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OsPalette.accent,
                        contentColor = OsPalette.onAccent
                    )
                ) {
                    Text(
                        when {
                            otherVideoTranscribing -> "ویدیوی دیگری در حال رونویسی است"
                            runningForThisVideo && targetLanguageTag != null -> "در حال رونویسی و ترجمه…"
                            runningForThisVideo -> "در حال رونویسی…"
                            checkpointExists -> "ادامهٔ رونویسی"
                            targetLanguageTag != null ->
                                "ساخت زیرنویس ${targetLanguageName.orEmpty()}"
                            else -> "ساخت زیرنویس خودکار"
                        }
                    )
                }
                if (checkpointExists) {
                    OutlinedButton(
                        onClick = { startTranscription(false) },
                        enabled = !isTranscribing && translationReady
                    ) { Text("از ابتدا") }
                }
            }
            if (runningForThisVideo) {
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
            } else if (otherVideoTranscribing) {
                Text(
                    "یک رونویسی برای ویدیوی دیگری در حال اجراست و پیشرفت آن به این ویدیو مربوط نیست. " +
                        "پس از پایان می‌توانی برای این ویدیو شروع کنی.",
                    color = OsPalette.warning,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(onClick = { TranscriptionService.cancel(context) }) {
                    Text("لغو رونویسی ویدیوی دیگر", color = OsPalette.error)
                }
            }
        }

        Text(
            if (targetLanguageTag != null) {
                "رونویسی با Vosk و ترجمه با ML Kit روی همین گوشی انجام می‌شود؛ فقط دانلود یک‌بارهٔ مدل‌ها به شبکه نیاز دارد. " +
                    "دقت مدل کوچک تقریبی است و ممکن است برخی واژه‌ها نادرست باشند؛ خروجی را در همین صفحه بازبینی کن."
            } else {
                "Vosk فقط گفتار را به متن تبدیل می‌کند و ترجمه انجام نمی‌دهد. صدا روی گوشی پردازش می‌شود و جایی ارسال نمی‌شود. " +
                    "دقت مدل کوچک تقریبی است؛ خروجی را در همین صفحه بازبینی کن."
            },
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.labelSmall
        )
        if (installed != null && !modelCompatible) {
            Text(
                languageCompatibility?.reason
                    ?: "زبان مدل با زبان انتخاب‌شده هم‌خوان نیست؛ برای جلوگیری از خروجی اشتباه مدل هم‌زبان را انتخاب کن.",
                color = OsPalette.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        warning?.let { Text(it, color = OsPalette.warning, style = MaterialTheme.typography.bodySmall) }
        error?.let { Text(it, color = OsPalette.error, style = MaterialTheme.typography.bodySmall) }
        notice?.let { Text(it, color = OsPalette.success, style = MaterialTheme.typography.bodySmall) }
    }
}
