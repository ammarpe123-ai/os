package com.path.player.studio.asr

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.path.player.MainActivity
import com.path.player.R
import com.path.player.core.model.MediaIdentity
import com.path.player.feature.player.trackPreferenceDisabledKey
import com.path.player.services.MlKitTranslationProvider
import com.path.player.services.SubtitleTranslationEngine
import com.path.player.services.TranslationCache
import com.path.player.services.TranslationQualityGuard
import com.path.player.subtitles.BilingualLineOrder
import com.path.player.subtitles.BilingualSubtitleComposer
import com.path.player.studio.InstalledLocalModel
import com.path.player.studio.LocalAiProviders
import com.path.player.studio.LocalModelCatalog
import com.path.player.studio.LocalModelFormat
import com.path.player.studio.LocalModelPackageStore
import com.path.player.studio.StudioStore
import com.path.player.studio.SubtitleLanguagePreference
import com.path.player.studio.TranscriptSource
import com.path.player.studio.TranscriptionRequest
import com.path.player.studio.VideoTranscript
import com.path.player.subtitles.SubtitleAttachmentStore
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.SubtitleFormat
import com.path.player.subtitles.TranslationGlossaryStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Honest stage of the one-tap subtitle workflow. */
enum class TranscriptionPhase { DETECTING_LANGUAGE, TRANSCRIBING, TRANSLATING, SAVING }

sealed interface TranscriptionUiState {
    data object Idle : TranscriptionUiState
    data class Running(
        val mediaUri: String,
        val modelId: String,
        val progress: Float,
        val words: Int,
        val phase: TranscriptionPhase = TranscriptionPhase.TRANSCRIBING,
        val detectedLanguageTag: String? = null,
        val translationDone: Int = 0,
        val translationTotal: Int = 0,
        val message: String? = null
    ) : TranscriptionUiState
    data class Completed(
        val mediaUri: String,
        val modelId: String,
        val cueCount: Int,
        /** Absolute path of the durable SRT written by the service, when available. */
        val attachmentPath: String? = null,
        /** Language of the delivered subtitle (translation target when translated). */
        val languageTag: String = "und",
        val warnings: List<String> = emptyList(),
        val lowConfidenceCues: Int = 0,
        val normalizationApplied: Boolean = false,
        /** Distinguishes repeated runs that happen to produce the same cue count. */
        val completedAtMs: Long = 0L,
        /** Spoken language ASR actually ran on. */
        val sourceLanguageTag: String = "und",
        val translationApplied: Boolean = false,
        /** Real provenance string for how the source language was chosen. */
        val detectionEvidence: String? = null
    ) : TranscriptionUiState
    data class Failed(val mediaUri: String, val modelId: String, val message: String) : TranscriptionUiState
    data class Cancelled(
        val mediaUri: String,
        val modelId: String,
        val message: String? = null
    ) : TranscriptionUiState
    data class Paused(
        val mediaUri: String,
        val modelId: String,
        val phase: TranscriptionPhase,
        val words: Int,
        val detectedLanguageTag: String? = null
    ) : TranscriptionUiState
}

/** Stable dedupe key for player auto-attach; each completed run gets a distinct key. */
internal fun transcriptionCompletionKey(state: TranscriptionUiState.Completed): String =
    "${state.mediaUri}|${state.cueCount}|${state.attachmentPath.orEmpty()}|${state.completedAtMs}"

private class PipelineFailure(message: String) : Exception(message)

/**
 * Foreground service that keeps a real offline transcription alive while the
 * app is backgrounded. Progress and the final result are exposed through a
 * process-wide StateFlow so the Studio screen can observe them.
 *
 * Two entry points exist:
 * - [start] transcribes with an explicitly chosen model;
 * - [startAuto] first detects the spoken language from real evidence, routes to the
 *   matching installed model, and only then transcribes and optionally translates.
 */
class TranscriptionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    @Volatile private var pauseRequested = false
    /** Process-local, bounded cache; no subtitle text is written to disk. */
    private val translationCache = TranslationCache()
    private val translationProvider by lazy { MlKitTranslationProvider(this) }
    private val notificationManager by lazy { getSystemService(NotificationManager::class.java) }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_START_AUTO -> handleStartAuto(intent)
            ACTION_CANCEL -> {
                pauseRequested = false
                val current = state.value
                when (current) {
                    is TranscriptionUiState.Running -> {
                        _state.value = TranscriptionStatePolicy.afterUserCancel(current)
                        val active = job
                        active?.cancel()
                        if (active == null) stopSelf()
                    }
                    is TranscriptionUiState.Paused -> {
                        _state.value = TranscriptionStatePolicy.afterUserCancel(current)
                        stopSelf()
                    }
                    else -> stopSelf()
                }
            }
            ACTION_PAUSE -> {
                val running = state.value as? TranscriptionUiState.Running
                if (running != null && job?.isActive == true) {
                    pauseRequested = true
                    job?.cancel()
                } else {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        _state.value = TranscriptionStatePolicy.afterServiceDestroyed(state.value)
        stopForegroundCompat()
        releaseWakeLock()
        scope.cancel()
        runCatching { translationProvider.close() }
        super.onDestroy()
    }

    override fun onTimeout(startId: Int) {
        val running = state.value as? TranscriptionUiState.Running
        if (running != null) {
            _state.value = TranscriptionUiState.Cancelled(running.mediaUri, running.modelId)
        }
        job?.cancel()
        stopSelf()
    }

    private fun handleStart(intent: Intent) {
        if (job?.isActive == true) return
        pauseRequested = false
        startForegroundCompat("آماده‌سازی مدل…", null, cancel = true)

        val mediaUri = intent.getStringExtra(EXTRA_MEDIA_URI)
        val modelId = intent.getStringExtra(EXTRA_MODEL_ID)
        if (mediaUri.isNullOrBlank() || modelId.isNullOrBlank()) {
            finishWithError(mediaUri.orEmpty(), modelId.orEmpty(), "درخواست رونویسی نامعتبر است.")
            return
        }
        if (MediaIdentity.isVault(mediaUri)) {
            finishWithError(mediaUri, modelId, "زیرنویس رسانهٔ گنجینه نباید بیرون از گنجینه ذخیره شود.")
            return
        }
        acquireWakeLock()
        val modelStore = LocalModelPackageStore(this)
        val model = modelStore.installed().firstOrNull {
            it.id == modelId && it.format == LocalModelFormat.VOSK_DIRECTORY
        }
        if (model == null) {
            finishWithError(mediaUri, modelId, "مدل Vosk انتخاب‌شده پیدا نشد. آن را دوباره وارد کن.")
            return
        }
        val requestedLanguage = intent.getStringExtra(EXTRA_LANGUAGE_TAG)
        val compatibility = AsrLanguagePolicy.checkModel(
            requestedLanguageTag = requestedLanguage,
            model = model,
            definition = LocalModelCatalog.definition(model.id)
        )
        if (!compatibility.compatible) {
            finishWithError(
                mediaUri,
                modelId,
                compatibility.reason ?: "زبان مدل با زبان انتخاب‌شده هم‌خوان نیست."
            )
            return
        }
        val targetLanguageTag = intent.getStringExtra(EXTRA_TARGET_LANGUAGE_TAG)?.takeIf { it.isNotBlank() }
        val consent = intent.getBooleanExtra(EXTRA_TRANSLATION_CONSENT, false)
        val style = persianStyle(intent)
        val resume = intent.getBooleanExtra(EXTRA_RESUME, false)
        val bilingual = intent.getBooleanExtra(EXTRA_BILINGUAL, false)
        val bilingualOrder = bilingualOrder(intent)
        val sourceTag = SpokenLanguageDetector.normalizeTag(compatibility.modelLanguageTag)
        _state.value = TranscriptionUiState.Running(
            mediaUri = mediaUri,
            modelId = modelId,
            progress = 0f,
            words = 0,
            phase = TranscriptionPhase.TRANSCRIBING,
            detectedLanguageTag = sourceTag
        )
        startJob(mediaUri, modelId) {
            executePipeline(
                mediaUri = mediaUri,
                model = model,
                modelId = modelId,
                targetLanguageTag = targetLanguageTag,
                resume = resume,
                translationConsent = consent,
                style = style,
                detectionWarnings = emptyList(),
                detectionEvidence = sourceTag?.let { "manual-model:$it" },
                bilingual = bilingual,
                bilingualOrder = bilingualOrder
            )
        }
    }

    private fun handleStartAuto(intent: Intent) {
        if (job?.isActive == true) return
        pauseRequested = false
        startForegroundCompat("تشخیص زبان گفتار…", null, cancel = true)
        val mediaUri = intent.getStringExtra(EXTRA_MEDIA_URI)
        if (mediaUri.isNullOrBlank()) {
            finishWithError("", "", "درخواست زیرنویس خودکار نامعتبر است.")
            return
        }
        if (MediaIdentity.isVault(mediaUri)) {
            finishWithError(mediaUri, "", "زیرنویس رسانهٔ گنجینه نباید بیرون از گنجینه ذخیره شود.")
            return
        }
        val targetLanguageTag = intent.getStringExtra(EXTRA_TARGET_LANGUAGE_TAG)?.takeIf { it.isNotBlank() }
        val manualSource = intent.getStringExtra(EXTRA_MANUAL_SOURCE_LANGUAGE)?.takeIf { it.isNotBlank() }
        val consent = intent.getBooleanExtra(EXTRA_TRANSLATION_CONSENT, false)
        val style = persianStyle(intent)
        val resume = intent.getBooleanExtra(EXTRA_RESUME, false)
        val bilingual = intent.getBooleanExtra(EXTRA_BILINGUAL, false)
        val bilingualOrder = bilingualOrder(intent)
        acquireWakeLock()
        _state.value = TranscriptionUiState.Running(
            mediaUri = mediaUri,
            modelId = "",
            progress = 0f,
            words = 0,
            phase = TranscriptionPhase.DETECTING_LANGUAGE,
            message = if (manualSource != null) "زبان دستی انتخاب شد." else "تشخیص زبان گفتار…"
        )
        startJob(mediaUri, "") {
            val store = LocalModelPackageStore(this@TranscriptionService)
            val installed = store.installed()
            val catalog = LocalModelCatalog.definitions
            val detection = if (manualSource != null) {
                null
            } else {
                LanguageDetectionCoordinator(this@TranscriptionService, store).detect(
                    mediaUri = mediaUri,
                    installed = installed,
                    catalog = catalog
                ) { fraction ->
                    _state.value = TranscriptionUiState.Running(
                        mediaUri = mediaUri,
                        modelId = "",
                        progress = fraction.coerceIn(0f, 1f),
                        words = 0,
                        phase = TranscriptionPhase.DETECTING_LANGUAGE,
                        message = "تشخیص زبان گفتار…"
                    )
                    updateProgressNotification((fraction * 100).toInt(), 0, "تشخیص زبان")
                }
            }
            val detectedSource = when (detection) {
                null -> manualSource
                is LanguageDetectionOutcome.Detected -> detection.sourceLanguageTag
                is LanguageDetectionOutcome.Undecided -> throw PipelineFailure(detection.message)
                is LanguageDetectionOutcome.Failed -> throw PipelineFailure(detection.message)
            }
            val evidence = detectionEvidence(detection, manualSource)
            val detectionWarnings = (detection as? LanguageDetectionOutcome.Detected)?.warnings ?: emptyList()
            when (val routing = LanguageRoutingPolicy.route(
                sourceLanguageTag = detectedSource,
                targetLanguageTag = targetLanguageTag,
                installed = installed,
                catalog = catalog,
                translationSupported = MlKitTranslationProvider::isSupported
            )) {
                is LanguageRouting.NeedsModel -> throw PipelineFailure(routing.message)
                is LanguageRouting.Undecided -> throw PipelineFailure(routing.message)
                is LanguageRouting.Unsupported -> throw PipelineFailure(routing.message)
                is LanguageRouting.Ready -> {
                    val model = installed.firstOrNull { it.id == routing.modelId }
                        ?: throw PipelineFailure("مدل انتخاب‌شده پیدا نشد. آن را دوباره نصب کن.")
                    executePipeline(
                        mediaUri = mediaUri,
                        model = model,
                        modelId = model.id,
                        targetLanguageTag = if (routing.translate) routing.targetLanguageTag else null,
                        resume = resume,
                        translationConsent = consent,
                        style = style,
                        detectionWarnings = detectionWarnings + routing.warnings,
                        detectionEvidence = evidence,
                        bilingual = bilingual,
                        bilingualOrder = bilingualOrder
                    )
                }
            }
        }
    }

    private fun startJob(mediaUri: String, modelId: String, block: suspend () -> String) {
        job = scope.launch {
            var finalMessage: String? = null
            try {
                finalMessage = block()
            } catch (cancelled: CancellationException) {
                val running = _state.value as? TranscriptionUiState.Running
                val media = running?.mediaUri ?: mediaUri
                val model = running?.modelId ?: modelId
                if (pauseRequested && running != null) {
                    _state.value = TranscriptionUiState.Paused(
                        mediaUri = media,
                        modelId = model,
                        phase = running.phase,
                        words = running.words,
                        detectedLanguageTag = running.detectedLanguageTag
                    )
                    val hasCheckpoint = model.isNotBlank() &&
                        TranscriptionCheckpointStore(this@TranscriptionService).exists(media, model)
                    finalMessage = if (hasCheckpoint) {
                        "کار متوقف شد؛ پیشرفت برای ادامه ذخیره شد."
                    } else {
                        "کار متوقف شد. ادامه از ابتدا رونویسی می‌کند."
                    }
                } else {
                    val hasCheckpoint = model.isNotBlank() &&
                        TranscriptionCheckpointStore(this@TranscriptionService).exists(media, model)
                    val message = if (hasCheckpoint) {
                        "رونویسی لغو شد؛ پیشرفت برای ادامه ذخیره شد."
                    } else {
                        "رونویسی لغو شد."
                    }
                    _state.value = TranscriptionUiState.Cancelled(media, model, message)
                    finalMessage = message
                }
            } catch (failure: PipelineFailure) {
                if (_state.value !is TranscriptionUiState.Cancelled) {
                    val running = _state.value as? TranscriptionUiState.Running
                    _state.value = TranscriptionUiState.Failed(
                        running?.mediaUri ?: mediaUri,
                        running?.modelId ?: modelId,
                        failure.message ?: "رونویسی ناموفق بود."
                    )
                    finalMessage = failure.message
                }
            } catch (failure: Throwable) {
                if (_state.value !is TranscriptionUiState.Cancelled) {
                    val running = _state.value as? TranscriptionUiState.Running
                    _state.value = TranscriptionUiState.Failed(
                        running?.mediaUri ?: mediaUri,
                        running?.modelId ?: modelId,
                        failure.message ?: "رونویسی ناموفق بود."
                    )
                    finalMessage = "رونویسی ناموفق بود."
                }
            } finally {
                pauseRequested = false
                releaseWakeLock()
                stopForegroundCompat()
                finalMessage?.let { publishFinalNotification(it) }
                stopSelf()
            }
        }
    }

    /**
     * Runs ASR, optional translation and durable delivery. The source transcript is saved
     * before translation starts, so a translation failure never destroys the recognised text.
     */
    private suspend fun executePipeline(
        mediaUri: String,
        model: InstalledLocalModel,
        modelId: String,
        targetLanguageTag: String?,
        resume: Boolean,
        translationConsent: Boolean,
        style: PersianSubtitleStyle,
        detectionWarnings: List<String>,
        detectionEvidence: String?,
        bilingual: Boolean = false,
        bilingualOrder: BilingualLineOrder = BilingualLineOrder.TRANSLATION_FIRST
    ): String {
        val definition = LocalModelCatalog.definition(model.id)
        val effectiveModel = if (model.languageTag == null && definition?.languageTag != null) {
            model.copy(languageTag = definition.languageTag)
        } else {
            model
        }
        val compatibility = AsrLanguagePolicy.checkModel(
            requestedLanguageTag = effectiveModel.languageTag,
            model = effectiveModel,
            definition = definition
        )
        if (!compatibility.compatible) {
            throw PipelineFailure(compatibility.reason ?: "زبان مدل گفتار با فایل هم‌خوان نیست.")
        }
        val provider = LocalAiProviders.speechToText(this, LocalModelPackageStore(this), effectiveModel)
            ?: throw PipelineFailure("موتور بومی Vosk روی این دستگاه بارگذاری نشد.")
        val checkpointStore = TranscriptionCheckpointStore(this)
        val checkpoint = if (resume) checkpointStore.load(mediaUri, modelId) else null
        if (!resume) checkpointStore.delete(mediaUri, modelId)

        val request = TranscriptionRequest(
            mediaUri = mediaUri,
            languageTag = effectiveModel.languageTag,
            resumeWords = checkpoint?.words ?: emptyList(),
            resumeFromMs = checkpoint?.resumeFromMs ?: 0L,
            preferredAudioLanguageTag = effectiveModel.languageTag
        )
        _state.value = TranscriptionUiState.Running(
            mediaUri = mediaUri,
            modelId = modelId,
            progress = 0f,
            words = request.resumeWords.size,
            phase = TranscriptionPhase.TRANSCRIBING,
            detectedLanguageTag = SpokenLanguageDetector.normalizeTag(effectiveModel.languageTag)
        )
        startForegroundCompat("رونویسی گفتار…", 0, cancel = true)

        var lastUiUpdate = 0L
        var wordCount = request.resumeWords.size
        val result = provider.transcribe(
            request = request,
            onProgress = { fraction ->
                val now = System.currentTimeMillis()
                if (now - lastUiUpdate >= UI_UPDATE_INTERVAL_MS || fraction >= 1f) {
                    lastUiUpdate = now
                    _state.value = TranscriptionUiState.Running(
                        mediaUri = mediaUri,
                        modelId = modelId,
                        progress = fraction,
                        words = wordCount,
                        phase = TranscriptionPhase.TRANSCRIBING,
                        detectedLanguageTag = SpokenLanguageDetector.normalizeTag(effectiveModel.languageTag)
                    )
                    updateProgressNotification((fraction * 100).toInt(), wordCount, "رونویسی")
                }
            },
            onWords = { words ->
                wordCount = words.size
                checkpointStore.save(
                    TranscriptionCheckpoint(
                        mediaUri = mediaUri,
                        modelId = modelId,
                        languageTag = effectiveModel.languageTag,
                        words = words,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
        )
        // ASR is complete. The source transcript below becomes the durable artifact, so the
        // resumable checkpoint is discarded — but only after that save succeeds (see below).
        val sourceLanguage = SpokenLanguageDetector.normalizeTag(result.languageTag)
            ?: SpokenLanguageDetector.normalizeTag(effectiveModel.languageTag)
            ?: "und"
        val targetBase = SpokenLanguageDetector.normalizeTag(targetLanguageTag)
        val translationRequested = targetBase != null && targetBase != sourceLanguage
        val sourceTranscript = VideoTranscript.fromDocument(
            mediaUri = mediaUri,
            languageTag = sourceLanguage,
            cues = result.cues,
            source = TranscriptSource.LOCAL_ASR,
            updatedAtMs = System.currentTimeMillis(),
            rawCues = result.rawCues,
            cueConfidence = result.cueConfidence,
            providerId = result.providerId,
            modelId = modelId,
            sourceLanguageTag = sourceLanguage,
            detectionEvidence = detectionEvidence
        )
        TranscriptionDurability.saveTranscriptThenClearCheckpoint(
            saveTranscript = {
                withContext(Dispatchers.IO) { StudioStore(this@TranscriptionService).saveTranscript(sourceTranscript) }
            },
            clearCheckpoint = { checkpointStore.delete(mediaUri, modelId) }
        )

        val warnings = ArrayList<String>(result.warnings)
        warnings += detectionWarnings
        var deliveredCues: List<SubtitleCue> = result.cues
        var translatedFrom: String? = null
        var translationProviderId: String? = null
        var normalizationApplied = result.normalizationChanges.isNotEmpty()
        var finalTranscript = sourceTranscript
        if (translationRequested) {
            if (!translationConsent) {
                throw PipelineFailure(
                    "برای ترجمه، رضایت دانلود مدل ترجمهٔ روی‌دستگاه لازم است. " +
                        "این مدل یک‌بار از سرویس ML Kit گوگل دانلود و سپس آفلاین اجرا می‌شود."
                )
            }
            if (!MlKitTranslationProvider.isSupported(sourceLanguage, targetBase)) {
                throw PipelineFailure(
                    "ترجمه از «${LanguageRoutingPolicy.languageName(sourceLanguage)}» به " +
                        "«${LanguageRoutingPolicy.languageName(targetBase)}» با موتور روی‌دستگاه پشتیبانی نمی‌شود."
                )
            }
            _state.value = TranscriptionUiState.Running(
                mediaUri = mediaUri,
                modelId = modelId,
                progress = 0f,
                words = wordCount,
                phase = TranscriptionPhase.TRANSLATING,
                detectedLanguageTag = sourceLanguage,
                translationTotal = result.cues.size
            )
            updateProgressNotification(0, wordCount, "ترجمه")
            val glossary = TranslationGlossaryStore.create(this@TranscriptionService).load()
            val translated = SubtitleTranslationEngine(
                translationProvider,
                glossary = glossary,
                cache = translationCache
            )
                .translate(sourceLanguage, targetBase, result.cues) { done, total ->
                    _state.value = TranscriptionUiState.Running(
                        mediaUri = mediaUri,
                        modelId = modelId,
                        progress = if (total > 0) done.toFloat() / total else 0f,
                        words = wordCount,
                        phase = TranscriptionPhase.TRANSLATING,
                        detectedLanguageTag = sourceLanguage,
                        translationDone = done,
                        translationTotal = total
                    )
                    updateProgressNotification(
                        if (total > 0) (done * 100 / total) else 0,
                        wordCount,
                        "ترجمه"
                    )
                }
            val formatted = if (targetBase == "fa") {
                translated.map { cue ->
                    val format = PersianSubtitleFormatter.format(cue.text, style)
                    if (format.changes.isNotEmpty()) normalizationApplied = true
                    cue.copy(text = format.text)
                }
            } else {
                translated
            }
            // A single untrustworthy cue must not discard an otherwise valid translation.
            // Keep the translated cues that pass and fall back to the source line for the
            // rest, with a warning the panel shows.
            val failing = TranslationQualityGuard.failingCueIndices(formatted, targetBase, result.cues)
            val deliverable = if (failing.isEmpty()) {
                formatted
            } else {
                warnings += "ترجمهٔ ${failing.size} دیالوگ معتبر نبود؛ متن اصلی برای آن‌ها نگه داشته شد."
                formatted.mapIndexed { index, cue ->
                    if (index in failing) cue.copy(text = result.cues[index].text) else cue
                }
            }
            deliveredCues = deliverable.map { SubtitleCue(it.startMs, it.endMs, it.text) }
            translatedFrom = sourceLanguage
            translationProviderId = TRANSLATION_PROVIDER_ID
            finalTranscript = VideoTranscript.fromDocument(
                mediaUri = mediaUri,
                languageTag = targetBase,
                cues = deliveredCues,
                source = TranscriptSource.LOCAL_ASR,
                updatedAtMs = System.currentTimeMillis(),
                rawCues = deliveredCues,
                cueConfidence = result.cueConfidence,
                providerId = result.providerId,
                modelId = modelId,
                translatedFrom = translatedFrom,
                translationProviderId = translationProviderId,
                sourceCues = result.cues,
                sourceLanguageTag = sourceLanguage,
                detectionEvidence = detectionEvidence
            )
        }

        val translationApplied = translatedFrom != null
        _state.value = TranscriptionUiState.Running(
            mediaUri = mediaUri,
            modelId = modelId,
            progress = 1f,
            words = wordCount,
            phase = TranscriptionPhase.SAVING,
            detectedLanguageTag = sourceLanguage,
            translationDone = if (translationApplied) result.cues.size else 0,
            translationTotal = if (translationApplied) result.cues.size else 0
        )
        updateProgressNotification(100, wordCount, "ذخیره")

        if (translationApplied) {
            withContext(Dispatchers.IO) { StudioStore(this@TranscriptionService).saveTranscript(finalTranscript) }
        }
        val engineName = AsrEngineId.entries
            .firstOrNull { it.providerId == result.providerId }
            ?.displayName
            ?: "Vosk"
        val deliveredLanguage = if (translationApplied) targetBase else sourceLanguage
        val displayName = when {
            translationApplied && bilingual -> "زیرنویس دوزبانه ($translatedFrom→$targetBase)"
            translationApplied -> "زیرنویس ترجمه‌شده ($translatedFrom→$targetBase)"
            else -> "زیرنویس خودکار ($engineName)"
        }
        val attachmentCues = if (translationApplied && bilingual) {
            BilingualSubtitleComposer.compose(result.cues, deliveredCues, bilingualOrder)
        } else {
            deliveredCues
        }
        val attachmentOutcome = runCatching {
            SubtitleAttachmentStore.create(this@TranscriptionService).saveCues(
                mediaUri = mediaUri,
                cues = attachmentCues,
                format = SubtitleFormat.SRT,
                displayName = displayName,
                languageTag = deliveredLanguage ?: sourceLanguage
            )
        }
        val attachment = attachmentOutcome.getOrNull()
        attachmentOutcome.exceptionOrNull()?.let { failure ->
            if (failure is CancellationException) throw failure
        }
        val delivery = SubtitleDeliveryPolicy.evaluate(
            cueCount = deliveredCues.size,
            attachmentPath = attachment?.file?.absolutePath,
            attachmentExists = attachment?.file?.exists() == true,
            attachmentFailure = attachmentOutcome.exceptionOrNull()?.message
        )
        if (SubtitleDeliveryPolicy.shouldClearCheckpoint(delivery)) {
            clearSubtitlesDisabledPreference(mediaUri)
            checkpointStore.delete(mediaUri, modelId)
        }
        return when (delivery) {
            is SubtitleDelivery.Delivered -> {
                _state.value = TranscriptionUiState.Completed(
                    mediaUri = mediaUri,
                    modelId = modelId,
                    cueCount = delivery.cueCount,
                    attachmentPath = attachment?.file?.absolutePath,
                    languageTag = deliveredLanguage ?: sourceLanguage,
                    warnings = warnings.distinct(),
                    lowConfidenceCues = finalTranscript.lowConfidenceCueCount,
                    normalizationApplied = normalizationApplied,
                    completedAtMs = System.currentTimeMillis(),
                    sourceLanguageTag = sourceLanguage,
                    translationApplied = translationApplied,
                    detectionEvidence = detectionEvidence
                )
                if (translationApplied) {
                    "زیرنویس ${LanguageRoutingPolicy.languageName(targetBase.orEmpty())} ذخیره شد: ${delivery.cueCount} دیالوگ"
                } else {
                    "زیرنویس آماده و ذخیره شد: ${delivery.cueCount} دیالوگ"
                }
            }
            is SubtitleDelivery.Rejected -> throw PipelineFailure(delivery.message)
        }
    }

    /**
     * A fresh subtitle must never be hidden by a previous "subtitles off" choice.
     * Clearing the per-media flag makes the new track eligible for display.
     */
    private fun clearSubtitlesDisabledPreference(mediaUri: String) {
        getSharedPreferences("os_track_preferences", MODE_PRIVATE)
            .edit()
            .remove(trackPreferenceDisabledKey(mediaUri))
            .apply()
    }

    private fun detectionEvidence(detection: LanguageDetectionOutcome?, manualSource: String?): String? {
        if (manualSource != null) {
            SpokenLanguageDetector.normalizeTag(manualSource)?.let { return "manual:$it" }
        }
        val detected = detection as? LanguageDetectionOutcome.Detected ?: return null
        val sources = detected.detection.evidenceSources
            .map { it.name.lowercase(Locale.ROOT) }
            .sorted()
            .joinToString("+")
            .ifBlank { "none" }
        val confidence = detected.detection.mlKitConfidence?.let {
            String.format(Locale.US, "%.2f", it)
        }
        return buildString {
            append("auto:").append(sources)
            if (confidence != null) append(':').append(confidence)
        }
    }

    private fun persianStyle(intent: Intent): PersianSubtitleStyle =
        when (intent.getStringExtra(EXTRA_PERSIAN_STYLE)) {
            "colloquial" -> PersianSubtitleStyle.COLLOQUIAL
            else -> PersianSubtitleStyle.FORMAL
        }

    private fun bilingualOrder(intent: Intent): BilingualLineOrder =
        if (intent.getStringExtra(EXTRA_BILINGUAL_ORDER) == "source_first") {
            BilingualLineOrder.SOURCE_FIRST
        } else {
            BilingualLineOrder.TRANSLATION_FIRST
        }

    private fun finishWithError(mediaUri: String, modelId: String, message: String) {
        _state.value = TranscriptionUiState.Failed(mediaUri, modelId, message)
        releaseWakeLock()
        stopForegroundCompat()
        publishFinalNotification(message)
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val powerManager = getSystemService(PowerManager::class.java)
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "OS:OfflineTranscription"
        ).apply {
            setReferenceCounted(false)
            acquire(WAKE_LOCK_TIMEOUT_MS)
        }
    }

    private fun releaseWakeLock() {
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        wakeLock = null
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "رونویسی آفلاین",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "پیشرفت تولید زیرنویس روی گوشی"
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun startForegroundCompat(text: String, progress: Int?, cancel: Boolean) {
        val notification = buildNotification(text, progress, cancel, ongoing = true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateProgressNotification(percent: Int, words: Int, phase: String) {
        if (!canPostNotifications()) return
        val clamped = percent.coerceIn(0, 100)
        val detail = if (words > 0) "$phase • $clamped٪ • $words کلمه" else "$phase • $clamped٪"
        notificationManager.notify(
            NOTIFICATION_ID,
            buildNotification(detail, clamped, cancel = true, ongoing = true)
        )
    }

    private fun publishFinalNotification(text: String) {
        if (!canPostNotifications()) return
        notificationManager.notify(
            FINAL_NOTIFICATION_ID,
            buildNotification(text, null, cancel = false, ongoing = false)
        )
    }

    private fun buildNotification(
        text: String,
        progress: Int?,
        cancel: Boolean,
        ongoing: Boolean
    ): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_transcribe)
            .setContentTitle("OS • تولید زیرنویس")
            .setContentText(text)
            .setContentIntent(openApp)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        if (progress != null) {
            builder.setProgress(100, progress.coerceIn(0, 100), false)
        } else {
            builder.setProgress(0, 0, ongoing)
        }
        if (cancel) {
            val cancelIntent = PendingIntent.getService(
                this,
                1,
                Intent(this, TranscriptionService::class.java).setAction(ACTION_CANCEL),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "لغو", cancelIntent)
        }
        return builder.build()
    }

    private fun canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    companion object {
        private const val CHANNEL_ID = "os_transcription"
        private const val NOTIFICATION_ID = 4101
        private const val FINAL_NOTIFICATION_ID = 4102
        private const val UI_UPDATE_INTERVAL_MS = 600L
        private const val WAKE_LOCK_TIMEOUT_MS = 6L * 60L * 60L * 1000L
        private const val TRANSLATION_PROVIDER_ID = MlKitTranslationProvider.PROVIDER_ID
        const val ACTION_START = "com.path.player.action.START_TRANSCRIPTION"
        const val ACTION_START_AUTO = "com.path.player.action.START_AUTO_SUBTITLE"
        const val ACTION_CANCEL = "com.path.player.action.CANCEL_TRANSCRIPTION"
        const val ACTION_PAUSE = "com.path.player.action.PAUSE_TRANSCRIPTION"
        private const val EXTRA_MEDIA_URI = "media_uri"
        private const val EXTRA_MODEL_ID = "model_id"
        private const val EXTRA_RESUME = "resume"
        private const val EXTRA_LANGUAGE_TAG = "language_tag"
        private const val EXTRA_TARGET_LANGUAGE_TAG = "target_language_tag"
        private const val EXTRA_MANUAL_SOURCE_LANGUAGE = "manual_source_language"
        private const val EXTRA_TRANSLATION_CONSENT = "translation_consent"
        private const val EXTRA_PERSIAN_STYLE = "persian_style"
        private const val EXTRA_BILINGUAL = "bilingual"
        private const val EXTRA_BILINGUAL_ORDER = "bilingual_order"

        private val _state = MutableStateFlow<TranscriptionUiState>(TranscriptionUiState.Idle)
        val state: StateFlow<TranscriptionUiState> = _state.asStateFlow()

        fun start(
            context: Context,
            mediaUri: String,
            modelId: String,
            resume: Boolean,
            languageTag: String? = null,
            targetLanguageTag: String? = null,
            translationConsent: Boolean = false,
            persianStyle: PersianSubtitleStyle = PersianSubtitleStyle.FORMAL,
            bilingual: Boolean = false,
            bilingualOrder: BilingualLineOrder = BilingualLineOrder.TRANSLATION_FIRST
        ) {
            if (rejectVault(context, mediaUri, modelId)) return
            val intent = Intent(context, TranscriptionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MEDIA_URI, mediaUri)
                putExtra(EXTRA_MODEL_ID, modelId)
                putExtra(EXTRA_RESUME, resume)
                putExtra(EXTRA_LANGUAGE_TAG, languageTag)
                putExtra(EXTRA_TARGET_LANGUAGE_TAG, targetLanguageTag)
                putExtra(EXTRA_TRANSLATION_CONSENT, translationConsent)
                putExtra(EXTRA_PERSIAN_STYLE, styleValue(persianStyle))
                putExtra(EXTRA_BILINGUAL, bilingual)
                putExtra(EXTRA_BILINGUAL_ORDER, orderValue(bilingualOrder))
            }
            ContextCompat.startForegroundService(context, intent)
        }

        /**
         * One-tap entry point: detect the spoken language, route to the matching installed
         * model, transcribe, and optionally translate to [targetLanguageTag].
         */
        fun startAuto(
            context: Context,
            mediaUri: String,
            targetLanguageTag: String? = SubtitleLanguagePreference.DEFAULT_TARGET_LANGUAGE,
            manualSourceLanguageTag: String? = null,
            translationConsent: Boolean = false,
            persianStyle: PersianSubtitleStyle = PersianSubtitleStyle.FORMAL,
            resume: Boolean = false,
            bilingual: Boolean = false,
            bilingualOrder: BilingualLineOrder = BilingualLineOrder.TRANSLATION_FIRST
        ) {
            if (rejectVault(context, mediaUri, "")) return
            val intent = Intent(context, TranscriptionService::class.java).apply {
                action = ACTION_START_AUTO
                putExtra(EXTRA_MEDIA_URI, mediaUri)
                putExtra(EXTRA_TARGET_LANGUAGE_TAG, targetLanguageTag)
                putExtra(EXTRA_MANUAL_SOURCE_LANGUAGE, manualSourceLanguageTag)
                putExtra(EXTRA_TRANSLATION_CONSENT, translationConsent)
                putExtra(EXTRA_PERSIAN_STYLE, styleValue(persianStyle))
                putExtra(EXTRA_RESUME, resume)
                putExtra(EXTRA_BILINGUAL, bilingual)
                putExtra(EXTRA_BILINGUAL_ORDER, orderValue(bilingualOrder))
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancel(context: Context) {
            context.startService(
                Intent(context, TranscriptionService::class.java).setAction(ACTION_CANCEL)
            )
        }

        fun pause(context: Context) {
            context.startService(
                Intent(context, TranscriptionService::class.java).setAction(ACTION_PAUSE)
            )
        }

        fun resetState() {
            if (_state.value !is TranscriptionUiState.Running) {
                _state.value = TranscriptionUiState.Idle
            }
        }

        private fun rejectVault(context: Context, mediaUri: String, modelId: String): Boolean {
            if (!MediaIdentity.isVault(mediaUri)) return false
            _state.value = TranscriptionUiState.Failed(
                mediaUri,
                modelId,
                "زیرنویس رسانهٔ گنجینه نباید بیرون از گنجینه ذخیره شود."
            )
            return true
        }

        private fun styleValue(style: PersianSubtitleStyle): String =
            if (style == PersianSubtitleStyle.COLLOQUIAL) "colloquial" else "formal"

        private fun orderValue(order: BilingualLineOrder): String =
            if (order == BilingualLineOrder.SOURCE_FIRST) "source_first" else "translation_first"
    }
}
