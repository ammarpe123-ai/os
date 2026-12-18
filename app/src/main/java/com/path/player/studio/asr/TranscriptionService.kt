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
import com.path.player.studio.LocalAiProviders
import com.path.player.studio.LocalModelCatalog
import com.path.player.studio.LocalModelFormat
import com.path.player.studio.LocalModelPackageStore
import com.path.player.studio.StudioStore
import com.path.player.studio.TranscriptSource
import com.path.player.studio.TranscriptionRequest
import com.path.player.studio.VideoTranscript
import com.path.player.services.MlKitTranslationProvider
import com.path.player.services.SubtitleTranslationEngine
import com.path.player.subtitles.SubtitleAttachmentStore
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.SubtitleFormat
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

sealed interface TranscriptionUiState {
    data object Idle : TranscriptionUiState
    data class Running(
        val mediaUri: String,
        val modelId: String,
        val progress: Float,
        val words: Int
    ) : TranscriptionUiState
    data class Completed(
        val mediaUri: String,
        val modelId: String,
        val cueCount: Int,
        /** Absolute path of the durable SRT written by the service, when available. */
        val attachmentPath: String? = null,
        val languageTag: String = "und",
        val warnings: List<String> = emptyList(),
        val lowConfidenceCues: Int = 0,
        val normalizationApplied: Boolean = false,
        /** Distinguishes repeated runs that happen to produce the same cue count. */
        val completedAtMs: Long = 0L
    ) : TranscriptionUiState
    data class Failed(val mediaUri: String, val modelId: String, val message: String) : TranscriptionUiState
    data class Cancelled(
        val mediaUri: String,
        val modelId: String,
        val message: String? = null
    ) : TranscriptionUiState
}

/** Stable dedupe key for player auto-attach; each completed run gets a distinct key. */
internal fun transcriptionCompletionKey(state: TranscriptionUiState.Completed): String =
    "${state.mediaUri}|${state.cueCount}|${state.attachmentPath.orEmpty()}|${state.completedAtMs}"

/**
 * Foreground service that keeps a real offline transcription alive while the
 * app is backgrounded. Progress and the final result are exposed through a
 * process-wide StateFlow so the Studio screen can observe them.
 */
class TranscriptionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val notificationManager by lazy { getSystemService(NotificationManager::class.java) }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_CANCEL -> {
                val running = state.value as? TranscriptionUiState.Running
                if (running != null) {
                    _state.value = TranscriptionUiState.Cancelled(running.mediaUri, running.modelId)
                    job?.cancel()
                } else {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        val running = state.value as? TranscriptionUiState.Running
        if (running != null) {
            _state.value = TranscriptionUiState.Cancelled(running.mediaUri, running.modelId)
        }
        stopForegroundCompat()
        releaseWakeLock()
        scope.cancel()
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
        startForegroundCompat("آماده‌سازی مدل…", null, cancel = true)

        val mediaUri = intent.getStringExtra(EXTRA_MEDIA_URI)
        val modelId = intent.getStringExtra(EXTRA_MODEL_ID)
        if (mediaUri.isNullOrBlank() || modelId.isNullOrBlank()) {
            finishWithError(mediaUri.orEmpty(), modelId.orEmpty(), "درخواست رونویسی نامعتبر است.")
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
        val provider = LocalAiProviders.speechToText(this, modelStore, model)
        if (provider == null) {
            finishWithError(mediaUri, modelId, "موتور بومی Vosk روی این دستگاه بارگذاری نشد.")
            return
        }

        val targetLanguageTag = intent.getStringExtra(EXTRA_TARGET_LANGUAGE_TAG)?.takeIf { it.isNotBlank() }
        val resume = intent.getBooleanExtra(EXTRA_RESUME, false)
        val checkpointStore = TranscriptionCheckpointStore(this)
        val checkpoint = if (resume) checkpointStore.load(mediaUri, modelId) else null
        if (!resume) checkpointStore.delete(mediaUri, modelId)

        val request = TranscriptionRequest(
            mediaUri = mediaUri,
            languageTag = model.languageTag,
            resumeWords = checkpoint?.words ?: emptyList(),
            resumeFromMs = checkpoint?.resumeFromMs ?: 0L,
            // Prefer the audio track whose language matches the selected ASR model;
            // AudioTrackSelector falls back to the container default when none matches.
            preferredAudioLanguageTag = model.languageTag
        )
        _state.value = TranscriptionUiState.Running(
            mediaUri = mediaUri,
            modelId = modelId,
            progress = 0f,
            words = request.resumeWords.size
        )

        job = scope.launch {
            var finalMessage: String? = null
            var lastUiUpdate = 0L
            var wordCount = request.resumeWords.size
            var checkpointAttempted = checkpoint != null
            var checkpointDurable = checkpoint != null
            try {
                val result = provider.transcribe(
                    request = request,
                    onProgress = { fraction ->
                        val now = System.currentTimeMillis()
                        if (now - lastUiUpdate >= UI_UPDATE_INTERVAL_MS || fraction >= 1f) {
                            lastUiUpdate = now
                            _state.value = TranscriptionUiState.Running(mediaUri, modelId, fraction, wordCount)
                            updateProgressNotification((fraction * 100).toInt(), wordCount)
                        }
                    },
                    onWords = { words ->
                        wordCount = words.size
                        checkpointAttempted = true
                        checkpointDurable = checkpointStore.save(
                            TranscriptionCheckpoint(
                                mediaUri = mediaUri,
                                modelId = modelId,
                                languageTag = model.languageTag,
                                words = words,
                                updatedAtMs = System.currentTimeMillis()
                            )
                        )
                    }
                )
                val sourceLanguage = result.languageTag
                val translationRequested = targetLanguageTag != null &&
                    !targetLanguageTag.equals(sourceLanguage, ignoreCase = true)
                val deliveredCues: List<SubtitleCue>
                val translatedFrom: String?
                val translationProviderId: String?
                if (translationRequested) {
                    if (!MlKitTranslationProvider.isSupported(sourceLanguage, targetLanguageTag!!)) {
                        throw IllegalArgumentException(
                            "ترجمه از «$sourceLanguage» به «$targetLanguageTag» با موتور روی‌دستگاه پشتیبانی نمی‌شود. " +
                                "یک مدل گفتار انگلیسی و زبان مقصد پشتیبانی‌شده انتخاب کن."
                        )
                    }
                    val translated = SubtitleTranslationEngine(
                        MlKitTranslationProvider(this@TranscriptionService)
                    ).translate(sourceLanguage, targetLanguageTag, result.cues)
                    deliveredCues = translated.map { SubtitleCue(it.startMs, it.endMs, it.text) }
                    translatedFrom = sourceLanguage
                    translationProviderId = TRANSLATION_PROVIDER_ID
                } else {
                    deliveredCues = result.cues
                    translatedFrom = null
                    translationProviderId = null
                }
                val transcript = VideoTranscript.fromDocument(
                    mediaUri = mediaUri,
                    languageTag = targetLanguageTag ?: sourceLanguage,
                    cues = deliveredCues,
                    source = TranscriptSource.LOCAL_ASR,
                    updatedAtMs = System.currentTimeMillis(),
                    rawCues = if (translationRequested) deliveredCues else result.rawCues,
                    cueConfidence = if (translationRequested) emptyList() else result.cueConfidence,
                    providerId = result.providerId,
                    modelId = modelId,
                    translatedFrom = translatedFrom,
                    translationProviderId = translationProviderId
                )
                withContext(Dispatchers.IO) { StudioStore(this@TranscriptionService).saveTranscript(transcript) }
                // Write a durable SRT next to the transcript so the player can attach
                // and display it later, including after an app restart.
                val engineName = AsrEngineId.entries
                    .firstOrNull { it.providerId == result.providerId }
                    ?.displayName
                    ?: "Vosk"
                val displayName = if (translatedFrom != null) {
                    "زیرنویس ترجمه‌شده ($translatedFrom→${targetLanguageTag})"
                } else {
                    "زیرنویس خودکار ($engineName)"
                }
                val attachmentOutcome = runCatching {
                    SubtitleAttachmentStore.create(this@TranscriptionService).saveCues(
                        mediaUri = mediaUri,
                        cues = deliveredCues,
                        format = SubtitleFormat.SRT,
                        displayName = displayName,
                        languageTag = targetLanguageTag ?: sourceLanguage
                    )
                }
                val attachment = attachmentOutcome.getOrNull()
                attachmentOutcome.exceptionOrNull()?.let { failure ->
                    if (failure is CancellationException) throw failure
                }
                // A failed attachment save must be reported, not swallowed: otherwise the
                // checkpoint is discarded and the user is left with no deliverable subtitle.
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
                when (delivery) {
                    is SubtitleDelivery.Delivered -> {
                        _state.value = TranscriptionUiState.Completed(
                            mediaUri = mediaUri,
                            modelId = modelId,
                            cueCount = delivery.cueCount,
                            attachmentPath = attachment?.file?.absolutePath,
                            languageTag = targetLanguageTag ?: sourceLanguage,
                            warnings = result.warnings,
                            lowConfidenceCues = transcript.lowConfidenceCueCount,
                            normalizationApplied = result.normalizationChanges.isNotEmpty(),
                            completedAtMs = System.currentTimeMillis()
                        )
                        finalMessage = if (translatedFrom != null) {
                            "زیرنویس ترجمه‌شده ذخیره شد: ${delivery.cueCount} دیالوگ"
                        } else {
                            "زیرنویس آماده و ذخیره شد: ${delivery.cueCount} دیالوگ"
                        }
                    }
                    is SubtitleDelivery.Rejected -> {
                        _state.value = TranscriptionUiState.Failed(mediaUri, modelId, delivery.message)
                        finalMessage = delivery.message
                    }
                }
            } catch (cancelled: CancellationException) {
                val message = when {
                    !checkpointAttempted -> "رونویسی لغو شد؛ پیشرفتی برای ذخیره وجود نداشت."
                    !checkpointDurable ->
                        "رونویسی لغو شد؛ ذخیرهٔ پیشرفت روی حافظه ناموفق بود و نقطهٔ پیشرفت قبلی حفظ شد."
                    else -> "رونویسی لغو شد؛ پیشرفت برای ادامه ذخیره شد."
                }
                _state.value = TranscriptionUiState.Cancelled(mediaUri, modelId, message)
                finalMessage = message
            } catch (failure: Throwable) {
                _state.value = TranscriptionUiState.Failed(
                    mediaUri,
                    modelId,
                    failure.message ?: "رونویسی ناموفق بود."
                )
                finalMessage = "رونویسی ناموفق بود."
            } finally {
                releaseWakeLock()
                stopForegroundCompat()
                finalMessage?.let { publishFinalNotification(it) }
                stopSelf()
            }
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

    private fun updateProgressNotification(percent: Int, words: Int) {
        if (!canPostNotifications()) return
        val clamped = percent.coerceIn(0, 100)
        notificationManager.notify(
            NOTIFICATION_ID,
            buildNotification("$clamped٪ • $words کلمه", clamped, cancel = true, ongoing = true)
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
        const val ACTION_START = "com.path.player.action.START_TRANSCRIPTION"
        const val ACTION_CANCEL = "com.path.player.action.CANCEL_TRANSCRIPTION"
        private const val EXTRA_MEDIA_URI = "media_uri"
        private const val EXTRA_MODEL_ID = "model_id"
        private const val EXTRA_RESUME = "resume"
        private const val EXTRA_LANGUAGE_TAG = "language_tag"
        private const val EXTRA_TARGET_LANGUAGE_TAG = "target_language_tag"
        private const val TRANSLATION_PROVIDER_ID = "mlkit-translate"

        private val _state = MutableStateFlow<TranscriptionUiState>(TranscriptionUiState.Idle)
        val state: StateFlow<TranscriptionUiState> = _state.asStateFlow()

        fun start(
            context: Context,
            mediaUri: String,
            modelId: String,
            resume: Boolean,
            languageTag: String? = null,
            targetLanguageTag: String? = null
        ) {
            if (MediaIdentity.isVault(mediaUri)) {
                _state.value = TranscriptionUiState.Failed(
                    mediaUri,
                    modelId,
                    "زیرنویس رسانهٔ گنجینه نباید بیرون از گنجینه ذخیره شود."
                )
                return
            }
            val intent = Intent(context, TranscriptionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MEDIA_URI, mediaUri)
                putExtra(EXTRA_MODEL_ID, modelId)
                putExtra(EXTRA_RESUME, resume)
                putExtra(EXTRA_LANGUAGE_TAG, languageTag)
                putExtra(EXTRA_TARGET_LANGUAGE_TAG, targetLanguageTag)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancel(context: Context) {
            context.startService(
                Intent(context, TranscriptionService::class.java).setAction(ACTION_CANCEL)
            )
        }

        fun resetState() {
            if (_state.value !is TranscriptionUiState.Running) {
                _state.value = TranscriptionUiState.Idle
            }
        }
    }
}
