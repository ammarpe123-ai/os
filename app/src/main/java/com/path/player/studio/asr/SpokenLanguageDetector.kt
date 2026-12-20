package com.path.player.studio.asr

import java.util.Locale

/** Where one piece of language evidence came from. */
enum class LidEvidenceSource { CONTAINER_TAG, TEXT_IDENTIFICATION, SCRIPT, MODEL_FIT }

/** One real language-identification result reported by ML Kit for a text window. */
data class TextLanguageSample(
    val languageTag: String,
    val confidence: Float,
    val characters: Int
) {
    init {
        require(languageTag.isNotBlank()) { "Language tag cannot be blank." }
        require(confidence in 0f..1f) { "Confidence must be within 0..1." }
        require(characters >= 0) { "Character count cannot be negative." }
    }
}

/**
 * Evidence collected for one bounded audio window.
 *
 * [probeModelLanguageTag] is the language of the ASR model that produced [text].
 * [textSamples] are real ML Kit language-identification results for that text.
 * [meanAsrConfidence] is the engine's own confidence, used only as weak model-fit
 * evidence, never as a language probability.
 */
data class LanguageObservation(
    val windowIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val containerLanguageTag: String? = null,
    val probeModelLanguageTag: String? = null,
    val speechDurationMs: Long = 0L,
    val recognizedWords: Int = 0,
    val meanAsrConfidence: Float? = null,
    val text: String = "",
    val textSamples: List<TextLanguageSample> = emptyList()
) {
    init {
        require(windowIndex >= 0) { "Window index cannot be negative." }
        require(startMs >= 0L && endMs > startMs) { "Observation timing is invalid." }
        require(speechDurationMs >= 0L) { "Speech duration cannot be negative." }
        require(recognizedWords >= 0) { "Word count cannot be negative." }
        require(meanAsrConfidence == null || meanAsrConfidence in 0f..1f)
    }
}

data class SpokenLanguageDetectorConfig(
    val minSpeechDurationMs: Long = 3_000L,
    val minCharacters: Int = 30,
    val minTextConfidence: Float = 0.55f,
    val minWindowWeight: Float = 0.5f,
    val minWindowMargin: Float = 0.2f,
    val minConsecutiveWindows: Int = 2,
    val switchConsecutiveWindows: Int = 2,
    val codeSwitchMinWindows: Int = 2,
    val codeSwitchMinShare: Float = 0.25f,
    val containerTagWeight: Float = 2.5f,
    val textWeight: Float = 1.0f,
    val scriptWeight: Float = 0.45f,
    val modelFitWeight: Float = 0.35f,
    val modelFitMinConfidence: Float = 0.80f,
    val modelFitMinWords: Int = 5,
    val minTotalWeight: Float = 1.0f
) {
    init {
        require(minSpeechDurationMs >= 0L)
        require(minCharacters >= 0)
        require(minTextConfidence in 0f..1f)
        require(minWindowWeight >= 0f)
        require(minWindowMargin >= 0f)
        require(minConsecutiveWindows >= 1)
        require(switchConsecutiveWindows >= 1)
        require(codeSwitchMinWindows >= 1)
        require(codeSwitchMinShare in 0f..1f)
    }
}

enum class LanguageDetectionReason {
    DECIDED,
    NO_SPEECH,
    INSUFFICIENT_TEXT,
    AMBIGUOUS,
    NO_EVIDENCE
}

data class WindowLanguageDecision(
    val windowIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val languageTag: String?,
    val weight: Float,
    val runnerUpTag: String?,
    val runnerUpWeight: Float,
    /** Real ML Kit confidence for [languageTag] in this window, when ML Kit reported one. */
    val mlKitConfidence: Float?,
    val sources: Set<LidEvidenceSource>
)

data class SpokenLanguageDetection(
    val primaryLanguageTag: String?,
    val secondaryLanguageTag: String?,
    val decided: Boolean,
    val codeSwitching: Boolean,
    val languageChanged: Boolean,
    val windows: List<WindowLanguageDecision>,
    val ignoredWindows: Int,
    /** Real ML Kit confidence for the primary language, or null when no text model agreed. */
    val mlKitConfidence: Float?,
    val reason: LanguageDetectionReason,
    val evidenceSources: Set<LidEvidenceSource>
)

/**
 * Deterministic spoken-language identification over multi-window evidence.
 *
 * It never invents a probability: numeric confidence is only propagated from ML Kit's
 * own text identification. Container metadata and script checks contribute weighted
 * rule evidence, and the result is `decided = false` when that evidence is weak,
 * contradictory, silent or musical. A language change is only accepted after the new
 * language wins several consecutive windows, which is the hysteresis that keeps a
 * single misread window from flipping the whole transcript.
 */
object SpokenLanguageDetector {
    val DEFAULT_ALLOWED_LANGUAGES: Set<String> = setOf("en", "fa")

    fun detect(
        observations: List<LanguageObservation>,
        allowedLanguages: Set<String> = DEFAULT_ALLOWED_LANGUAGES,
        config: SpokenLanguageDetectorConfig = SpokenLanguageDetectorConfig()
    ): SpokenLanguageDetection {
        require(allowedLanguages.isNotEmpty())
        val allowed = allowedLanguages.mapNotNull { normalizeTag(it) }.toSet()
        if (observations.isEmpty()) {
            return emptyDetection(LanguageDetectionReason.NO_EVIDENCE)
        }

        val windows = ArrayList<WindowLanguageDecision>()
        observations.groupBy { it.windowIndex }.toSortedMap().forEach { (index, rows) ->
            decideWindow(index, rows, allowed, config)?.let { windows += it }
        }

        val totalWeight = windows.sumOf { it.weight.toDouble() }.toFloat()
        if (windows.isEmpty() || totalWeight < config.minTotalWeight) {
            val reason = when {
                observations.none {
                    it.speechDurationMs >= config.minSpeechDurationMs ||
                        it.recognizedWords >= config.modelFitMinWords
                } -> LanguageDetectionReason.NO_SPEECH
                observations.sumOf { it.text.length } < config.minCharacters ->
                    LanguageDetectionReason.INSUFFICIENT_TEXT
                else -> LanguageDetectionReason.AMBIGUOUS
            }
            return SpokenLanguageDetection(
                primaryLanguageTag = null,
                secondaryLanguageTag = null,
                decided = false,
                codeSwitching = false,
                languageChanged = false,
                windows = windows,
                ignoredWindows = observations.map { it.windowIndex }.distinct().size - windows.size,
                mlKitConfidence = null,
                reason = reason,
                evidenceSources = emptySet()
            )
        }

        val aggregate = LinkedHashMap<String, Float>()
        windows.forEach { window ->
            val tag = window.languageTag ?: return@forEach
            aggregate[tag] = (aggregate[tag] ?: 0f) + window.weight
        }

        val hysteresis = applyHysteresis(windows, config)
        val primary = hysteresis.language
        val decided = primary != null && hysteresis.runLength >= config.minConsecutiveWindows
        val primaryWeight = primary?.let { aggregate[it] } ?: 0f
        val secondary = if (decided) {
            aggregate.entries
                .filter { it.key != primary && it.value / totalWeight >= config.codeSwitchMinShare }
                .filter { tag -> windows.count { it.languageTag == tag.key } >= config.codeSwitchMinWindows }
                .maxByOrNull { it.value }
                ?.key
        } else {
            null
        }
        val codeSwitching = decided && secondary != null &&
            windows.count { it.languageTag == primary } >= config.codeSwitchMinWindows &&
            windows.count { it.languageTag == secondary } >= config.codeSwitchMinWindows

        val mlKitConfidence = if (decided) {
            windows.filter { it.languageTag == primary }
                .mapNotNull { it.mlKitConfidence }
                .maxOrNull()
        } else {
            null
        }
        val sources = windows.filter { it.languageTag == primary }
            .flatMap { it.sources }
            .toSet()

        return SpokenLanguageDetection(
            primaryLanguageTag = if (decided) primary else null,
            secondaryLanguageTag = secondary,
            decided = decided,
            codeSwitching = codeSwitching,
            languageChanged = decided && hysteresis.changes > 0,
            windows = windows,
            ignoredWindows = observations.map { it.windowIndex }.distinct().size - windows.size,
            mlKitConfidence = mlKitConfidence,
            reason = if (decided) LanguageDetectionReason.DECIDED else LanguageDetectionReason.AMBIGUOUS,
            evidenceSources = sources
        )
    }

    /** Normalizes BCP-47-ish tags to a lowercase base code, including common legacy names. */
    fun normalizeTag(tag: String?): String? {
        val normalized = tag?.trim()?.lowercase(Locale.ROOT)?.replace('_', '-') ?: return null
        if (normalized.isEmpty()) return null
        val base = when (normalized) {
            "eng", "english" -> "en"
            "fas", "per", "persian", "farsi" -> "fa"
            "ara", "arabic" -> "ar"
            else -> normalized.substringBefore('-')
        }
        return base.takeIf { it.matches(Regex("[a-z]{2,3}")) && it !in setOf("und", "zxx", "mul") }
    }

    private fun decideWindow(
        index: Int,
        rows: List<LanguageObservation>,
        allowed: Set<String>,
        config: SpokenLanguageDetectorConfig
    ): WindowLanguageDecision? {
        val startMs = rows.minOf { it.startMs }
        val endMs = rows.maxOf { it.endMs }
        val speechMs = rows.maxOf { it.speechDurationMs }
        val words = rows.maxOf { it.recognizedWords }
        val characters = rows.sumOf { it.text.length }
        val hasSpeech = speechMs >= config.minSpeechDurationMs || words >= config.modelFitMinWords
        if (!hasSpeech) return null
        val hasContainerTag = rows.any { normalizeTag(it.containerLanguageTag) in allowed }
        if (!hasContainerTag && characters < config.minCharacters && rows.all { it.textSamples.isEmpty() }) {
            return null
        }

        val weights = LinkedHashMap<String, Float>()
        val sources = LinkedHashMap<String, MutableSet<LidEvidenceSource>>()
        val mlKitConfidence = LinkedHashMap<String, Float>()
        fun add(tag: String?, weight: Float, source: LidEvidenceSource, confidence: Float? = null) {
            val normalized = normalizeTag(tag) ?: return
            if (normalized !in allowed || weight <= 0f) return
            weights[normalized] = (weights[normalized] ?: 0f) + weight
            sources.getOrPut(normalized) { linkedSetOf() } += source
            if (confidence != null) {
                mlKitConfidence[normalized] = maxOf(mlKitConfidence[normalized] ?: 0f, confidence)
            }
        }

        // A container language tag is real metadata; a majority vote protects against a
        // stray per-track value while never guessing from an absent tag.
        val containerTags = rows.mapNotNull { normalizeTag(it.containerLanguageTag) }
            .filter { it in allowed }
        containerTags.groupingBy { it }.eachCount()
            .maxByOrNull { it.value }
            ?.takeIf { it.value * 2 >= rows.size }
            ?.let { add(it.key, config.containerTagWeight, LidEvidenceSource.CONTAINER_TAG) }

        rows.forEach { row ->
            val charFactor = (row.text.length / 80f).coerceIn(0f, 1f)
            row.textSamples.forEach { sample ->
                if (sample.confidence < config.minTextConfidence) return@forEach
                if (sample.characters < config.minCharacters) return@forEach
                val sampleFactor = (sample.characters / 80f).coerceIn(0f, 1f)
                add(
                    sample.languageTag,
                    config.textWeight * sample.confidence * sampleFactor,
                    LidEvidenceSource.TEXT_IDENTIFICATION,
                    sample.confidence
                )
            }

            // Script only narrows an already-allowed set; with English and Persian models it
            // separates Latin from Persian/Arabic without claiming which Latin language it is.
            val scriptTag = when (ScriptDetector.classify(row.text)) {
                TextScript.LATIN -> "en".takeIf { it in allowed }
                TextScript.PERSIAN_ARABIC -> "fa".takeIf { it in allowed }
                TextScript.MIXED, TextScript.NEUTRAL -> null
            }
            add(scriptTag, config.scriptWeight * charFactor, LidEvidenceSource.SCRIPT)

            val probeTag = normalizeTag(row.probeModelLanguageTag)
            val probeConfidence = row.meanAsrConfidence
            val topTextTag = row.textSamples.maxByOrNull { it.confidence }?.let { normalizeTag(it.languageTag) }
            val textAgrees = topTextTag == null || topTextTag == probeTag
            if (probeTag != null && probeConfidence != null &&
                probeConfidence >= config.modelFitMinConfidence &&
                row.recognizedWords >= config.modelFitMinWords &&
                textAgrees
            ) {
                add(
                    probeTag,
                    config.modelFitWeight * probeConfidence,
                    LidEvidenceSource.MODEL_FIT,
                    confidence = null
                )
            }
        }

        if (weights.isEmpty()) return null
        val ranked = weights.entries.sortedByDescending { it.value }
        val top = ranked.first()
        val runnerUp = ranked.getOrNull(1)
        if (top.value < config.minWindowWeight) return null
        if (runnerUp != null && top.value - runnerUp.value < config.minWindowMargin) return null

        return WindowLanguageDecision(
            windowIndex = index,
            startMs = startMs,
            endMs = endMs,
            languageTag = top.key,
            weight = top.value,
            runnerUpTag = runnerUp?.key,
            runnerUpWeight = runnerUp?.value ?: 0f,
            mlKitConfidence = mlKitConfidence[top.key],
            sources = sources[top.key].orEmpty()
        )
    }

    private data class HysteresisResult(val language: String?, val runLength: Int, val changes: Int)

    private fun applyHysteresis(
        windows: List<WindowLanguageDecision>,
        config: SpokenLanguageDetectorConfig
    ): HysteresisResult {
        var current: String? = null
        var currentRun = 0
        var pending: String? = null
        var pendingRun = 0
        var changes = 0
        windows.forEach { window ->
            val vote = window.languageTag ?: return@forEach
            if (current == null) {
                if (vote == pending) pendingRun++ else { pending = vote; pendingRun = 1 }
                if (pendingRun >= config.minConsecutiveWindows) {
                    current = pending
                    currentRun = pendingRun
                    pending = null
                    pendingRun = 0
                }
                return@forEach
            }
            if (vote == current) {
                currentRun++
                pending = null
                pendingRun = 0
            } else {
                if (vote == pending) pendingRun++ else { pending = vote; pendingRun = 1 }
                if (pendingRun >= config.switchConsecutiveWindows) {
                    current = pending
                    currentRun = pendingRun
                    pending = null
                    pendingRun = 0
                    changes++
                }
            }
        }
        return HysteresisResult(current, currentRun, changes)
    }

    private fun emptyDetection(reason: LanguageDetectionReason) = SpokenLanguageDetection(
        primaryLanguageTag = null,
        secondaryLanguageTag = null,
        decided = false,
        codeSwitching = false,
        languageChanged = false,
        windows = emptyList(),
        ignoredWindows = 0,
        mlKitConfidence = null,
        reason = reason,
        evidenceSources = emptySet()
    )
}
