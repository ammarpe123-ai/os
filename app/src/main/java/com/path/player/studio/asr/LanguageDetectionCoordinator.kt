package com.path.player.studio.asr

import android.content.Context
import android.net.Uri
import com.path.player.services.OnDeviceLanguageId
import com.path.player.studio.InstalledLocalModel
import com.path.player.studio.LocalModelFormat
import com.path.player.studio.LocalModelPackageStore
import com.path.player.studio.ModelDefinition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface LanguageDetectionOutcome {
    data class Detected(
        val sourceLanguageTag: String,
        val detection: SpokenLanguageDetection,
        val warnings: List<String> = emptyList()
    ) : LanguageDetectionOutcome

    data class Undecided(
        val message: String,
        val detection: SpokenLanguageDetection? = null
    ) : LanguageDetectionOutcome

    data class Failed(val message: String) : LanguageDetectionOutcome
}

/**
 * Collects real spoken-language evidence for the active media.
 *
 * Evidence sources, in order of trust:
 * 1. the container's declared audio-track language (real metadata);
 * 2. bounded Vosk probe transcriptions with ML Kit language identification on each window;
 * 3. script and engine-confidence checks only as weak supporting evidence.
 *
 * Probing requires at least two installed speech models so two languages can be compared.
 * With a single model and no container tag the coordinator refuses to guess: running an
 * English model on Persian audio (or the reverse) is exactly the failure this avoids.
 */
class LanguageDetectionCoordinator(
    private val context: Context,
    private val modelStore: LocalModelPackageStore,
    private val identifyLanguages: suspend (String) -> List<TextLanguageSample> = { text ->
        OnDeviceLanguageId.possibleLanguages(text, SpokenLanguageDetector.DEFAULT_ALLOWED_LANGUAGES)
    }
) {
    suspend fun detect(
        mediaUri: String,
        installed: List<InstalledLocalModel>,
        catalog: List<ModelDefinition>,
        allowedLanguages: Set<String> = SpokenLanguageDetector.DEFAULT_ALLOWED_LANGUAGES,
        onProgress: (Float) -> Unit = {}
    ): LanguageDetectionOutcome = withContext(Dispatchers.Default) {
        val allowed = allowedLanguages
            .mapNotNull { SpokenLanguageDetector.normalizeTag(it) }
            .toSet()
        if (allowed.isEmpty()) {
            return@withContext LanguageDetectionOutcome.Undecided(
                "هیچ زبان گفتاری برای تشخیص تنظیم نشده است."
            )
        }
        val uri = Uri.parse(mediaUri)
        val layout = runCatching { AudioTrackInspector.inspect(context, uri) }
            .getOrElse { failure ->
                return@withContext LanguageDetectionOutcome.Failed(
                    "خواندن مسیرهای صوتی فایل ناموفق بود: ${failure.message ?: "فایل قابل دسترسی نیست."}"
                )
            }
        val defaultTrack = AudioTrackSelector.select(layout.tracks)
        val declared = SpokenLanguageDetector.normalizeTag(defaultTrack?.languageTag)
            ?.takeIf { it in allowed }

        val runnableModels = installed.filter {
            it.format == LocalModelFormat.VOSK_DIRECTORY &&
                SpokenLanguageDetector.normalizeTag(
                    LanguageRoutingPolicy.modelLanguageTag(it, catalog)
                ) in allowed
        }
        val modelLanguages = runnableModels
            .mapNotNull { SpokenLanguageDetector.normalizeTag(LanguageRoutingPolicy.modelLanguageTag(it, catalog)) }
            .toSet()

        if (declared != null && modelLanguages.size < 2) {
            val detection = SpokenLanguageDetector.detect(
                listOf(
                    LanguageObservation(
                        windowIndex = 0,
                        startMs = 0L,
                        endMs = layout.durationMs.coerceAtLeast(1L),
                        containerLanguageTag = declared,
                        speechDurationMs = layout.durationMs,
                        recognizedWords = 1
                    )
                ),
                allowedLanguages = allowed,
                config = SpokenLanguageDetectorConfig(
                    minSpeechDurationMs = 0L,
                    minConsecutiveWindows = 1,
                    switchConsecutiveWindows = 1
                )
            )
            onProgress(1f)
            return@withContext LanguageDetectionOutcome.Detected(
                sourceLanguageTag = declared,
                detection = detection,
                warnings = listOf(
                    "زبان از برچسب مسیر صوتی فایل خوانده شد. برای تشخیص آکوستیک، هر دو مدل فارسی و انگلیسی را نصب کن."
                )
            )
        }

        if (modelLanguages.size < 2) {
            return@withContext LanguageDetectionOutcome.Undecided(
                "برای تشخیص خودکار زبان، دست‌کم دو مدل گفتار (فارسی و انگلیسی) باید نصب باشند " +
                    "یا فایل باید برچسب زبان مسیر صوتی داشته باشد. زبان را دستی انتخاب کن."
            )
        }

        val windows = LanguageProbePlanner.plan(layout.durationMs)
        val observations = ArrayList<LanguageObservation>(runnableModels.size * windows.size)
        val warnings = ArrayList<String>()
        val totalSteps = (runnableModels.size * windows.size).coerceAtLeast(1)
        var doneSteps = 0
        val trackIndex = defaultTrack?.index
        var successfulModels = 0

        runnableModels.forEach { model ->
            val language = SpokenLanguageDetector.normalizeTag(
                LanguageRoutingPolicy.modelLanguageTag(model, catalog)
            ) ?: return@forEach
            val directory = modelStore.modelDirectory(model)
            if (directory == null) {
                warnings += "پوشهٔ مدل «${model.displayName}» پیدا نشد و در تشخیص زبان کنار گذاشته شد."
                doneSteps += windows.size
                onProgress(doneSteps.toFloat() / totalSteps)
                return@forEach
            }
            val session = VoskProbeSession(directory)
            var processed = 0
            var producedEvidence = false
            try {
                windows.forEachIndexed { index, window ->
                    val result = session.transcribeWindow(
                        context = context,
                        uri = uri,
                        window = window,
                        preferredAudioTrackIndex = trackIndex
                    )
                    val samples = if (result.text.length >= MIN_LID_CHARACTERS) {
                        runCatching { identifyLanguages(result.text) }.getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }
                    observations += LanguageObservation(
                        windowIndex = index,
                        startMs = window.startMs,
                        endMs = window.endMs,
                        containerLanguageTag = declared,
                        probeModelLanguageTag = language,
                        speechDurationMs = result.speechDurationMs,
                        recognizedWords = result.words.size,
                        meanAsrConfidence = result.meanConfidence,
                        text = result.text,
                        textSamples = samples
                    )
                    processed++
                    producedEvidence = true
                    doneSteps++
                    onProgress(doneSteps.toFloat() / totalSteps)
                }
                if (producedEvidence) successfulModels++
            } catch (failure: Throwable) {
                if (failure is CancellationException) throw failure
                warnings += "کاوش صوتی با مدل «${model.displayName}» ناموفق بود: " +
                    (failure.message ?: "خطای ناشناخته")
                doneSteps += windows.size - processed
                onProgress(doneSteps.toFloat() / totalSteps)
            } finally {
                session.close()
            }
        }

        if (successfulModels == 0) {
            return@withContext LanguageDetectionOutcome.Failed(
                "هیچ مدل گفتاری نتوانست نمونهٔ صوتی را پردازش کند. نصب مدل و کدک صوتی را بررسی کن."
            )
        }

        val detection = SpokenLanguageDetector.detect(observations, allowed)
        if (!detection.decided) {
            val reason = when (detection.reason) {
                LanguageDetectionReason.NO_SPEECH ->
                    "در نمونه‌های صوتی گفتار کافی پیدا نشد (سکوت، موسیقی یا صدای بسیار کوتاه). زبان را دستی انتخاب کن."
                LanguageDetectionReason.INSUFFICIENT_TEXT ->
                    "متن کافی برای شناسایی زبان به‌دست نیامد. زبان را دستی انتخاب کن یا ویدیوی دیگری را امتحان کن."
                else ->
                    "شواهد زبان یکدست نبود. برای جلوگیری از خروجی اشتباه، زبان را دستی انتخاب کن."
            }
            return@withContext LanguageDetectionOutcome.Undecided(reason, detection)
        }
        if (detection.codeSwitching) {
            warnings += "گفتار چندزبانه دیده شد. موتور Vosk یک مدل را اجرا می‌کند، بنابراین " +
                "زبان غالب «${LanguageRoutingPolicy.languageName(detection.primaryLanguageTag.orEmpty())}» رونویسی می‌شود؛ " +
                "بخش‌های زبان دوم ممکن است ناقص باشند."
        }
        if (detection.languageChanged) {
            warnings += "زبان گفتار در طول ویدیو تغییر می‌کند. رونویسی با زبان غالب انجام می‌شود."
        }
        LanguageDetectionOutcome.Detected(
            sourceLanguageTag = detection.primaryLanguageTag.orEmpty(),
            detection = detection,
            warnings = warnings
        )
    }

    private companion object {
        const val MIN_LID_CHARACTERS = 20
    }
}
