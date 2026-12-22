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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import com.path.player.designsystem.OsNumbers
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
import com.path.player.studio.SubtitleLanguagePreference
import com.path.player.studio.SubtitleTranslationConsent
import com.path.player.services.MlKitTranslationProvider
import com.path.player.services.TranslationLanguages
import com.path.player.subtitles.BilingualLineOrder
import com.path.player.studio.asr.AsrEnginePreference
import com.path.player.studio.asr.AsrEngineRegistry
import com.path.player.studio.asr.AsrLanguagePolicy
import com.path.player.studio.asr.LanguageRouting
import com.path.player.studio.asr.LanguageRoutingPolicy
import com.path.player.studio.asr.PersianSubtitleStyle
import com.path.player.studio.asr.TranscriptionCheckpointStore
import com.path.player.studio.asr.TranscriptionPhase
import com.path.player.studio.asr.TranscriptionPresentationPolicy
import com.path.player.studio.asr.TranscriptionService
import com.path.player.studio.asr.TranscriptionUiState
import com.path.player.studio.asr.VoskRuntime
import com.path.player.ui.components.OsFilterChip
import com.path.player.ui.components.OsProgressBar
import com.path.player.ui.components.OsStatusPill
import com.path.player.ui.components.formatFileSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Target languages offered in Subtitle Studio. Persian is the product default. */
private val TARGET_LANGUAGE_TAGS = SubtitleLanguagePreference.options()

private enum class SourceLanguageMode { AUTO, ENGLISH, PERSIAN }

private fun sourceModeTag(mode: SourceLanguageMode): String? = when (mode) {
    SourceLanguageMode.AUTO -> null
    SourceLanguageMode.ENGLISH -> "en"
    SourceLanguageMode.PERSIAN -> "fa"
}

private fun sourceModeLabel(mode: SourceLanguageMode): String = when (mode) {
    SourceLanguageMode.AUTO -> "تشخیص خودکار"
    SourceLanguageMode.ENGLISH -> "انگلیسی"
    SourceLanguageMode.PERSIAN -> "فارسی"
}

private fun phaseLabel(phase: TranscriptionPhase): String = when (phase) {
    TranscriptionPhase.DETECTING_LANGUAGE -> "تشخیص زبان"
    TranscriptionPhase.TRANSCRIBING -> "گفتار به متن"
    TranscriptionPhase.TRANSLATING -> "ترجمه"
    TranscriptionPhase.SAVING -> "همگام‌سازی و ذخیره"
}

private data class PendingStart(
    val mediaUri: String,
    val targetLanguageTag: String?,
    val manualSourceTag: String?,
    val auto: Boolean,
    val resume: Boolean,
    val modelId: String? = null,
    val modelLanguageTag: String? = null,
    val style: PersianSubtitleStyle,
    val bilingual: Boolean = false,
    val bilingualOrder: BilingualLineOrder = BilingualLineOrder.TRANSLATION_FIRST
)

/**
 * One-tap offline subtitle creation. The user installs the official Vosk model explicitly,
 * then starts the flow for the active video. Vosk performs ASR; translation is a separate,
 * explicitly labelled ML Kit step.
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
    var models by remember { mutableStateOf<List<InstalledLocalModel>>(emptyList()) }
    var modelsLoaded by remember { mutableStateOf(false) }
    var selectedModelId by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { modelStore.installed() }
        models = loaded
        if (selectedModelId.isBlank()) {
            selectedModelId = AsrLanguagePolicy.preferredModelId(loaded, catalog).orEmpty()
        }
        modelsLoaded = true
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
    var targetLanguageTag by rememberSaveable {
        mutableStateOf<String?>(SubtitleLanguagePreference.load(context))
    }
    var sourceMode by rememberSaveable { mutableStateOf(SourceLanguageMode.AUTO) }
    var persianStyle by rememberSaveable { mutableStateOf(PersianSubtitleStyle.FORMAL) }
    var bilingual by rememberSaveable { mutableStateOf(false) }
    var bilingualOrder by remember { mutableStateOf(BilingualLineOrder.TRANSLATION_FIRST) }
    var consentPending by remember { mutableStateOf<PendingStart?>(null) }
    val targetLanguageName = targetLanguageTag?.let(TranslationLanguages::displayName)
    val sourceLanguageTag = installed?.languageTag ?: definition?.languageTag
    val sourceBase = TranslationLanguages.baseCode(sourceLanguageTag.orEmpty())
    val requestedTarget = targetLanguageTag
    val translationSupported = sourceLanguageTag != null && requestedTarget != null &&
        MlKitTranslationProvider.isSupported(sourceLanguageTag, requestedTarget)
    val translationReady = targetLanguageTag == null ||
        targetLanguageTag == sourceBase ||
        translationSupported
    val languageCompatibility = installed?.let {
        AsrLanguagePolicy.checkModel(definition?.languageTag, it, definition)
    }
    val modelCompatible = languageCompatibility?.compatible == true
    var providerReady by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(installed?.id, installed?.format, modelCompatible) {
        providerReady = null
        val model = installed
        providerReady = if (model == null || !modelCompatible) {
            false
        } else {
            withContext(Dispatchers.IO) {
                VoskRuntime.isAvailable() && modelStore.modelDirectory(model) != null
            }
        }
    }
    val busyInstalling = installState?.isBusy == true || installManager.isRunning(selectedModelId)
    val hasPartial = definition != null && installer.hasPartialDownload(definition.id)
    val paused = transcriptionState as? TranscriptionUiState.Paused
    val pausedForThisVideo = paused != null &&
        TranscriptionPresentationPolicy.belongsToCurrentMedia(paused.mediaUri, selectedVideo?.uri)
    var checkpointExists by remember { mutableStateOf(false) }
    var anyCheckpointExists by remember { mutableStateOf(false) }
    LaunchedEffect(selectedVideo?.uri, installed?.id, models, transcriptionState) {
        val video = selectedVideo
        val model = installed
        checkpointExists = video != null && model != null && !isTranscribing &&
            withContext(Dispatchers.IO) { checkpointStore.exists(video.uri, model.id) }
        anyCheckpointExists = video != null && withContext(Dispatchers.IO) {
            models.any {
                it.format == LocalModelFormat.VOSK_DIRECTORY && checkpointStore.exists(video.uri, it.id)
            }
        }
    }

    LaunchedEffect(installStates, selectedModelId) {
        if (installStates[selectedModelId]?.phase == ModelInstallPhase.INSTALLED) {
            models = withContext(Dispatchers.IO) { modelStore.installed() }
        }
    }

    LaunchedEffect(transcriptionState) {
        when (val value = transcriptionState) {
            is TranscriptionUiState.Completed -> {
                if (TranscriptionPresentationPolicy.belongsToCurrentMedia(value.mediaUri, selectedVideo?.uri)) {
                    if (value.attachmentPath.isNullOrBlank()) {
                        // Never announce success without a durable subtitle file.
                        error = "زیرنویس تولید شد اما فایل ذخیره نشد؛ خروجی معتبر نیست. دوباره تلاش کن."
                        notice = null
                    } else {
                        val extras = buildList {
                            if (value.translationApplied) {
                                add("ترجمه از ${TranslationLanguages.displayName(value.sourceLanguageTag)}")
                            }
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
                if (TranscriptionPresentationPolicy.belongsToCurrentMedia(value.mediaUri, selectedVideo?.uri)) {
                    error = value.message
                    TranscriptionService.resetState()
                }
            }
            is TranscriptionUiState.Cancelled -> {
                if (TranscriptionPresentationPolicy.belongsToCurrentMedia(value.mediaUri, selectedVideo?.uri)) {
                    notice = value.message ?: "رونویسی لغو شد؛ پیشرفت برای ادامه ذخیره شد."
                    onChanged()
                    TranscriptionService.resetState()
                }
            }
            is TranscriptionUiState.Paused -> {
                if (TranscriptionPresentationPolicy.belongsToCurrentMedia(value.mediaUri, selectedVideo?.uri)) {
                    notice = "کار متوقف شد؛ اگر پیشرفت ذخیره شده باشد، «ادامه» آن را از همان‌جا پی می‌گیرد."
                    onChanged()
                }
            }
            else -> Unit
        }
    }

    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun launch(pending: PendingStart, consent: Boolean) {
        val selected = selectedVideo
        if (selected == null || !MediaIdentity.same(pending.mediaUri, selected.uri)) {
            error = "ویدیوی انتخاب‌شده تغییر کرد؛ لطفاً دوباره شروع کن."
            return
        }
        if (MediaIdentity.isVault(selected.uri)) {
            error = "زیرنویس رسانهٔ گنجینه نباید بیرون از گنجینه ذخیره شود."
            return
        }
        requestNotificationPermission()
        error = null
        notice = null
        warning = null
        if (pending.auto) {
            TranscriptionService.startAuto(
                context = context,
                mediaUri = pending.mediaUri,
                targetLanguageTag = pending.targetLanguageTag,
                manualSourceLanguageTag = pending.manualSourceTag,
                translationConsent = consent,
                persianStyle = pending.style,
                resume = pending.resume,
                bilingual = pending.bilingual,
                bilingualOrder = pending.bilingualOrder
            )
        } else {
            val modelId = pending.modelId ?: return
            TranscriptionService.start(
                context = context,
                mediaUri = pending.mediaUri,
                modelId = modelId,
                resume = pending.resume,
                languageTag = pending.modelLanguageTag,
                targetLanguageTag = pending.targetLanguageTag,
                translationConsent = consent,
                persianStyle = pending.style,
                bilingual = pending.bilingual,
                bilingualOrder = pending.bilingualOrder
            )
        }
    }

    fun requestOneTap(resume: Boolean, manualOverride: String? = null) {
        val video = selectedVideo
        when {
            video == null -> error = "ابتدا یک ویدیو انتخاب کن."
            MediaIdentity.isVault(video.uri) -> error =
                "زیرنویس رسانهٔ گنجینه نباید بیرون از گنجینه ذخیره شود."
            else -> {
                val manual = manualOverride ?: sourceModeTag(sourceMode)
                if (manual != null) {
                    when (val routing = LanguageRoutingPolicy.route(
                        sourceLanguageTag = manual,
                        targetLanguageTag = targetLanguageTag,
                        installed = models,
                        catalog = catalog,
                        translationSupported = MlKitTranslationProvider::isSupported
                    )) {
                        is LanguageRouting.NeedsModel -> {
                            error = routing.message
                            return
                        }
                        is LanguageRouting.Unsupported -> {
                            error = routing.message
                            return
                        }
                        else -> Unit
                    }
                }
                val pending = PendingStart(
                    mediaUri = video.uri,
                    targetLanguageTag = targetLanguageTag,
                    manualSourceTag = manual,
                    auto = true,
                    resume = resume,
                    style = persianStyle,
                    bilingual = bilingual && targetLanguageTag != null,
                    bilingualOrder = bilingualOrder
                )
                if (SubtitleTranslationConsent.requiresConsent(targetLanguageTag, manual)) {
                    consentPending = pending
                } else {
                    launch(pending, consent = false)
                }
            }
        }
    }

    fun startTranscription(resume: Boolean) {
        val video = selectedVideo
        val model = installed
        val manualSource = sourceModeTag(sourceMode)
        if (manualSource != null && manualSource != sourceBase) {
            error = "زبان صدا دستی انتخاب شده است، اما مدل انتخاب‌شده هم‌زبان نیست. " +
                "مدل ${if (manualSource == "fa") "فارسی" else "انگلیسی"} را انتخاب کن یا زبان صدا را روی تشخیص خودکار بگذار."
            return
        }
        when {
            video == null -> error = "ابتدا یک ویدیو انتخاب کن."
            MediaIdentity.isVault(video.uri) -> error =
                "زیرنویس رسانهٔ گنجینه نباید بیرون از گنجینه ذخیره شود؛ این رسانه در فهرست زیرنویس‌های رمزنگاری‌نشده قرار نمی‌گیرد."
            model == null -> error = "مدل زبان را ابتدا نصب کن."
            !modelCompatible -> error = languageCompatibility?.reason
                ?: "زبان مدل با زبان انتخاب‌شده هم‌خوان نیست."
            providerReady == null -> error = "در حال بررسی موتور Vosk؛ یک لحظه بعد دوباره تلاش کن."
            providerReady == false -> error = "موتور بومی Vosk روی این دستگاه بارگذاری نشد."
            selectedEngine == null -> error = "هیچ موتور گفتار به متن قابل اجرایی روی این دستگاه پیدا نشد."
            targetLanguageTag != null && targetLanguageTag != sourceBase && !translationSupported -> error =
                "ترجمه از «${TranslationLanguages.displayName(sourceLanguageTag.orEmpty())}» به " +
                    "«${targetLanguageName.orEmpty()}» با موتور روی‌دستگاه پشتیبانی نمی‌شود."
            else -> {
                val pending = PendingStart(
                    mediaUri = video.uri,
                    targetLanguageTag = targetLanguageTag,
                    manualSourceTag = sourceBase,
                    auto = false,
                    resume = resume,
                    modelId = model.id,
                    modelLanguageTag = definition?.languageTag ?: model.languageTag,
                    style = persianStyle,
                    bilingual = bilingual && targetLanguageTag != null,
                    bilingualOrder = bilingualOrder
                )
                if (SubtitleTranslationConsent.requiresConsent(targetLanguageTag, sourceBase)) {
                    consentPending = pending
                } else {
                    launch(pending, consent = false)
                }
            }
        }
    }

    fun installSelectedModel() {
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
                val refreshed = withContext(Dispatchers.IO) {
                    val installedModels = modelStore.installed()
                    val runnable = VoskRuntime.isAvailable() &&
                        modelStore.modelDirectory(installedModel) != null
                    installedModels to runnable
                }
                models = refreshed.first
                selectedModelId = target.id
                val runnable = refreshed.second
                notice = when {
                    !runnable -> "مدل نصب شد، اما موتور بومی Vosk روی این دستگاه بارگذاری نشد."
                    else -> "مدل «${target.displayName}» نصب شد. حالا ساخت زیرنویس را شروع کن؛ " +
                        "برای تشخیص خودکار بدون برچسب فایل، مدل هر دو زبان را نصب کن."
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

    consentPending?.let { pending ->
        AlertDialog(
            onDismissRequest = { consentPending = null },
            title = { Text("دانلود مدل ترجمهٔ روی‌دستگاه") },
            text = {
                Text(
                    "اگر زبان صدا با ${pending.targetLanguageTag?.let(TranslationLanguages::displayName).orEmpty()} متفاوت باشد، " +
                        "مدل ترجمهٔ ML Kit یک‌بار از سرویس گوگل دانلود می‌شود؛ این دانلود به Wi‑Fi نیاز دارد و ممکن است داده مصرف کند. " +
                        "در این مرحله فقط درخواست مدل به گوگل می‌رود، نه متن زیرنویس. " +
                        "پس از دانلود، ترجمه روی همین گوشی و آفلاین اجرا می‌شود و متن زیرنویس به سرورهای پروژه ارسال نمی‌شود. " +
                        "ادامه می‌دهی؟"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val start = pending
                    consentPending = null
                    launch(start, consent = true)
                }) { Text("موافقم و ادامه") }
            },
            dismissButton = {
                TextButton(onClick = { consentPending = null }) { Text("لغو") }
            }
        )
    }

    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Mic, contentDescription = null, tint = OsPalette.accent)
            Spacer(Modifier.width(8.dp))
            Text(
                "ساخت زیرنویس خودکار (پردازش روی گوشی)",
                color = OsPalette.textPrimary,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            OsStatusPill(
                text = when {
                    installed != null && providerReady == true -> "آماده"
                    installed != null -> "موتور نیست"
                    else -> "مدل نیست"
                },
                positive = installed != null && providerReady == true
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

        Text(
            "زیرنویس خودکار (یک ضربه)",
            color = OsPalette.textPrimary,
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            "تشخیص زبان صدا ← گفتار به متن ← ترجمه ← همگام‌سازی. پردازش روی همین گوشی است؛ " +
                "مدل‌ها فقط با تأیید تو دانلود می‌شوند.",
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.bodySmall
        )
        Button(
            onClick = { requestOneTap(false) },
            enabled = selectedVideo != null && !vaultMedia && !isTranscribing && !otherVideoTranscribing,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(
                containerColor = OsPalette.accent,
                contentColor = OsPalette.onAccent
            )
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(
                if (targetLanguageTag != null) {
                    "زیرنویس ${targetLanguageName.orEmpty()} خودکار"
                } else {
                    "زیرنویس خودکار (بدون ترجمه)"
                }
            )
        }

        Text("زبان صدا:", color = OsPalette.textMuted, style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(SourceLanguageMode.entries, key = { it.name }) { mode ->
                OsFilterChip(
                    text = sourceModeLabel(mode),
                    selected = sourceMode == mode,
                    onClick = {
                        if (!isTranscribing) {
                            sourceMode = mode
                            error = null
                            warning = null
                        }
                    }
                )
            }
        }
        Text(
            if (sourceMode == SourceLanguageMode.AUTO) {
                "برای تشخیص خودکار، هر دو مدل فارسی و انگلیسی را نصب کن یا فایل باید برچسب زبان صدا داشته باشد. " +
                    "برای ویدیوهای خیلی کوتاه یا شواهد ناکافی، برنامه حدس نمی‌زند و زبان را از تو می‌پرسد."
            } else {
                "زبان صدا دستی انتخاب شده است؛ رونویسی با مدل همان زبان انجام می‌شود و مدل ناهم‌زبان اجرا نمی‌شود."
            },
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.labelSmall
        )

        Text(
            "زبان مقصد زیرنویس (مستقل از زبان صدا):",
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.labelMedium
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            item {
                OsFilterChip(
                    text = "بدون ترجمه",
                    selected = targetLanguageTag == null,
                    onClick = {
                        if (!isTranscribing) {
                            targetLanguageTag = null
                            SubtitleLanguagePreference.save(context, null)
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
                            SubtitleLanguagePreference.save(context, tag)
                            error = null
                            warning = null
                        }
                    }
                )
            }
        }
        if (targetLanguageTag != null) {
            val caps = MlKitTranslationProvider.CAPABILITIES
            Text(
                "موتور: ${caps.displayName} • " +
                    (if (caps.worksOffline) "آفلاین پس از دانلود مدل" else "نیازمند شبکه") +
                    " • " + (if (caps.contextWindowCues <= 1) {
                        "هر دیالوگ جدا ترجمه می‌شود"
                    } else {
                        "حداکثر ${OsNumbers.count(caps.contextWindowCues)} دیالوگ با هم"
                    }),
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall
            )
        }
        if (modelsLoaded && targetLanguageTag != null && !translationReady) {
            Text(
                if (sourceLanguageTag == null) {
                    "برای ترجمه ابتدا مدل زبان صدا را نصب کن."
                } else {
                    "ترجمه از «${TranslationLanguages.displayName(sourceLanguageTag)}» به " +
                        "«${targetLanguageName.orEmpty()}» با موتور روی‌دستگاه پشتیبانی نمی‌شود؛ " +
                        "زبان مقصد دیگری انتخاب کن."
                },
                color = OsPalette.error,
                style = MaterialTheme.typography.labelSmall
            )
        }

        Text("سبک نگارش فارسی:", color = OsPalette.textMuted, style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(PersianSubtitleStyle.entries, key = { it.name }) { style ->
                OsFilterChip(
                    text = if (style == PersianSubtitleStyle.FORMAL) "رسمی" else "محاوره‌ای",
                    selected = persianStyle == style,
                    onClick = { if (!isTranscribing) persianStyle = style }
                )
            }
        }
        Text(
            "سبک فقط نشانه‌گذاری و فاصله را تنظیم می‌کند؛ موتور روی‌دستگاه واژه‌ها را بازنویسی نمی‌کند.",
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.labelSmall
        )

        if (targetLanguageTag != null && targetLanguageTag != sourceBase) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = bilingual,
                    onCheckedChange = { if (!isTranscribing) bilingual = it }
                )
                Text(
                    "زیرنویس دوزبانه (متن اصلی و ترجمه در یک دیالوگ)",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            if (bilingual) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(BilingualLineOrder.entries, key = { it.name }) { order ->
                        OsFilterChip(
                            text = when (order) {
                                BilingualLineOrder.TRANSLATION_FIRST -> "ترجمه اول"
                                BilingualLineOrder.SOURCE_FIRST -> "متن اصلی اول"
                            },
                            selected = bilingualOrder == order,
                            onClick = { if (!isTranscribing) bilingualOrder = order }
                        )
                    }
                }
                Text(
                    "هر دیالوگ دو خط می‌شود؛ زمان‌بندی و ترتیب دیالوگ‌ها تغییر نمی‌کند.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        if (targetLanguageTag != null) {
            TranslationGlossaryEditor(
                sourceLanguageTag = sourceLanguageTag,
                targetLanguageTag = targetLanguageTag
            )
        }

        if (runningForThisVideo) {
            Text(
                "مرحله: ${phaseLabel(running?.phase ?: TranscriptionPhase.TRANSCRIBING)}",
                color = OsPalette.accent,
                style = MaterialTheme.typography.bodySmall
            )
            when (running?.phase) {
                TranscriptionPhase.DETECTING_LANGUAGE -> Text(
                    "در حال بررسی نمونه‌های صوتی برای تشخیص زبان…",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                TranscriptionPhase.TRANSCRIBING -> Text(
                    "${((running.progress) * 100f).toInt().coerceIn(0, 100)}٪ • ${running.words} کلمه",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                TranscriptionPhase.TRANSLATING -> Text(
                    "${running?.translationDone ?: 0} از ${running?.translationTotal ?: 0} دیالوگ ترجمه شد",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                TranscriptionPhase.SAVING -> Text(
                    "ذخیرهٔ فایل زیرنویس…",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                null -> Unit
            }
            OsProgressBar(fraction = running?.progress ?: 0f)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { TranscriptionService.pause(context) },
                    enabled = running?.phase == TranscriptionPhase.TRANSCRIBING
                ) { Text("توقف") }
                OutlinedButton(onClick = { TranscriptionService.cancel(context) }) {
                    Text("لغو", color = OsPalette.error)
                }
            }
        } else if (otherVideoTranscribing) {
            Text(
                "یک رونویسی برای ویدیوی دیگری در حال اجراست و پیشرفت آن به این ویدیو مربوط نیست.",
                color = OsPalette.warning,
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(onClick = { TranscriptionService.cancel(context) }) {
                Text("لغو رونویسی ویدیوی دیگر", color = OsPalette.error)
            }
        } else if (pausedForThisVideo) {
            paused?.let { pausedState ->
                val canResume = pausedState.phase == TranscriptionPhase.TRANSCRIBING && anyCheckpointExists
                Text(
                    if (canResume) {
                        "کار متوقف شده و پیشرفت ذخیره شده است."
                    } else {
                        "کار متوقف شده است؛ برای این مرحله پیشرفت ذخیره نشده و از ابتدا اجرا می‌شود."
                    },
                    color = OsPalette.warning,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { requestOneTap(canResume, pausedState.detectedLanguageTag) },
                        enabled = selectedVideo != null && !vaultMedia,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OsPalette.accent,
                            contentColor = OsPalette.onAccent
                        )
                    ) { Text(if (canResume) "ادامه" else "شروع دوباره") }
                    OutlinedButton(onClick = { TranscriptionService.resetState() }) { Text("پاک‌کردن وضعیت") }
                }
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

        if (!modelsLoaded) {
            Text(
                "در حال خواندن فهرست مدل‌های نصب‌شده…",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        } else if (installed == null) {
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
        } else if (modelsLoaded && installed == null) {
            Button(
                onClick = { installSelectedModel() },
                enabled = selectedVideo != null && !vaultMedia && definition != null,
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
                        else -> "دانلود و نصب مدل گفتار (یک ضربه)"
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
                TextButton(onClick = { installSelectedModel() }) {
                    Text("تلاش دوباره", color = OsPalette.accent)
                }
            }
        } else if (providerReady == null) {
            Text(
                "در حال بررسی موتور Vosk…",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        } else if (providerReady == false) {
            Text(
                "مدل نصب شده اما کتابخانهٔ بومی Vosk بارگذاری نشد؛ معماری پردازنده یا نسخهٔ نصب را بررسی کن.",
                color = OsPalette.error,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { startTranscription(checkpointExists) },
                    enabled = selectedVideo != null && !vaultMedia && !isTranscribing &&
                        translationReady && providerReady == true,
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
                        enabled = !isTranscribing && translationReady && providerReady == true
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
