package com.path.player.studio.asr

import com.path.player.subtitles.SubtitleCue
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * One recognized word with absolute timestamps. Vosk reports word times in
 * seconds relative to the start of the audio it was fed; the provider adds the
 * decoded stream offset before creating these values.
 */
data class AsrWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    /** Engine confidence, or null when the engine did not report one. */
    val confidence: Float? = null
) {
    init {
        require(text.isNotBlank()) { "ASR word text cannot be blank." }
        require(startMs >= 0L) { "ASR word start cannot be negative." }
        require(endMs > startMs) { "ASR word end must follow its start." }
        require(confidence == null || confidence in 0f..1f) { "Confidence must be within 0..1." }
    }
}

/** Parses the word-timed JSON that Vosk returns when setWords(true) is enabled. */
object VoskResultParser {
    fun parse(json: String): List<AsrWord> {
        if (json.isBlank()) return emptyList()
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        val rows = root.optJSONArray("result") ?: return emptyList()
        val words = ArrayList<AsrWord>(rows.length())
        for (index in 0 until rows.length()) {
            val row = rows.optJSONObject(index) ?: continue
            val text = row.optString("word").trim()
            if (text.isEmpty() || text == "[unk]") continue
            val start = (row.optDouble("start", -1.0) * 1000.0).roundToLong()
            val end = (row.optDouble("end", -1.0) * 1000.0).roundToLong()
            if (start < 0L || end <= start) continue
            val confidence = if (row.has("conf")) {
                row.optDouble("conf").toFloat().coerceIn(0f, 1f)
            } else {
                null
            }
            words += AsrWord(text, start, end, confidence)
        }
        return words
    }
}

/**
 * Appends recognized words without throwing away a word that merely overlaps the
 * previous timestamp. Fully covered words are skipped only when they repeat the
 * previous word; otherwise their start is clamped to the previous end.
 */
object AsrWordTimeline {
    const val MIN_WORD_DURATION_MS = 20L

    fun append(
        target: MutableList<AsrWord>,
        word: AsrWord,
        offsetMs: Long,
        maxWords: Int
    ): Boolean {
        if (word.text.isBlank()) return false
        if (target.size >= maxWords) {
            throw IllegalStateException("تعداد کلمات تشخیص‌داده‌شده از سقف مجاز بیشتر است.")
        }
        var start = (word.startMs + offsetMs).coerceAtLeast(0L)
        var end = (word.endMs + offsetMs).coerceAtLeast(start + 1L)
        val previous = target.lastOrNull()
        if (previous != null && start < previous.endMs) {
            // A resume seeks back into already recognized audio and can re-emit several
            // words. Check every timeline-overlapping word, not only the last one, so the
            // second and later overlap words are not appended as duplicates.
            var index = firstOverlappingIndex(target, start)
            while (index < target.size) {
                val existing = target[index]
                if (existing.startMs >= end) break
                if (isOverlapDuplicate(existing, word.text, start, end)) return false
                index++
            }
            start = previous.endMs
            if (end <= start) end = start + MIN_WORD_DURATION_MS
        }
        target += word.copy(startMs = start, endMs = end)
        return true
    }

    /** First word whose end is after [start]; words are appended in nondecreasing time order. */
    private fun firstOverlappingIndex(target: List<AsrWord>, start: Long): Int {
        var low = 0
        var high = target.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (target[middle].endMs <= start) low = middle + 1 else high = middle
        }
        return low
    }

    private fun isOverlapDuplicate(existing: AsrWord, text: String, start: Long, end: Long): Boolean {
        if (!text.equals(existing.text, ignoreCase = true)) return false
        val overlap = minOf(end, existing.endMs) - maxOf(start, existing.startMs)
        if (overlap <= 0L) return false
        val shorter = minOf(end - start, existing.endMs - existing.startMs).coerceAtLeast(1L)
        return overlap * 2L >= shorter
    }
}

/** One grouped cue with the confidence actually reported by the engine. */
data class AsrCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    /** Mean engine confidence, or null when no word reported one. */
    val confidence: Float?,
    /** Lowest engine confidence, or null when no word reported one. */
    val minWordConfidence: Float?,
    val wordCount: Int
) {
    init {
        require(endMs > startMs) { "Cue end must follow its start." }
        require(text.isNotBlank()) { "Cue text cannot be blank." }
        require(confidence == null || confidence in 0f..1f)
        require(minWordConfidence == null || minWordConfidence in 0f..1f)
        require(wordCount >= 1)
    }
}

/**
 * Groups word timings into readable subtitle cues. This is deliberately a
 * deterministic, local heuristic (pause, sentence punctuation, duration and
 * length limits); it does not claim semantic segmentation. It preserves the
 * engine's word confidences by aggregating them per cue and can extend a short
 * cue into the following silence so text is readable without inventing time.
 */
object AsrCueBuilder {
    const val MAX_CUE_DURATION_MS = 7_000L
    const val MAX_GAP_MS = 900L
    const val MAX_CUE_CHARACTERS = 84
    const val MAX_CUES = 50_000

    fun build(
        words: List<AsrWord>,
        maxCueDurationMs: Long = MAX_CUE_DURATION_MS,
        maxGapMs: Long = MAX_GAP_MS,
        maxCueCharacters: Int = MAX_CUE_CHARACTERS
    ): List<SubtitleCue> = buildCues(
        words = words,
        maxCueDurationMs = maxCueDurationMs,
        maxGapMs = maxGapMs,
        maxCueCharacters = maxCueCharacters
    ).map { SubtitleCue(it.startMs, it.endMs, it.text) }

    fun buildCues(
        words: List<AsrWord>,
        maxCueDurationMs: Long = MAX_CUE_DURATION_MS,
        maxGapMs: Long = MAX_GAP_MS,
        maxCueCharacters: Int = MAX_CUE_CHARACTERS,
        minCueDurationMs: Long = 0L,
        extendEndToNextCueMs: Long = 0L
    ): List<AsrCue> {
        require(maxCueDurationMs in 1_000L..60_000L)
        require(maxGapMs in 100L..10_000L)
        require(maxCueCharacters in 16..1_000)
        require(minCueDurationMs in 0L..maxCueDurationMs)
        require(extendEndToNextCueMs in 0L..5_000L)
        if (words.isEmpty()) return emptyList()

        val drafts = ArrayList<AsrCue>(16)
        var current = ArrayList<AsrWord>(8)
        var currentChars = 0

        fun flush() {
            if (current.isEmpty() || drafts.size >= MAX_CUES) {
                current = ArrayList(8)
                currentChars = 0
                return
            }
            val start = current.first().startMs
            val end = maxOf(current.last().endMs, start + 200L)
            val text = current.joinToString(" ") { it.text }.trim()
            if (text.isNotEmpty()) {
                val reported = current.mapNotNull { it.confidence }
                val confidence = reported.takeIf { it.isNotEmpty() }
                    ?.average()?.toFloat()?.coerceIn(0f, 1f)
                val minimum = reported.minOrNull()?.coerceIn(0f, 1f)
                drafts += AsrCue(start, end, text, confidence, minimum, current.size)
            }
            current = ArrayList(8)
            currentChars = 0
        }

        for (word in words) {
            if (current.isNotEmpty()) {
                val previous = current.last()
                val gap = word.startMs - previous.endMs
                val sentenceEnd = previous.text.lastOrNull()?.let { it in SENTENCE_ENDINGS } == true
                val wouldExceedDuration = word.endMs - current.first().startMs > maxCueDurationMs
                val wouldExceedCharacters = currentChars + 1 + word.text.length > maxCueCharacters
                if (gap > maxGapMs || sentenceEnd || wouldExceedDuration || wouldExceedCharacters) {
                    flush()
                }
            }
            if (current.isEmpty()) {
                currentChars = word.text.length
            } else {
                currentChars += 1 + word.text.length
            }
            current += word
        }
        flush()

        return drafts.mapIndexed { index, cue ->
            val nextStart = drafts.getOrNull(index + 1)?.startMs
            var end = maxOf(cue.endMs, cue.startMs + minCueDurationMs)
            if (nextStart != null && nextStart > cue.startMs) {
                end = minOf(end, nextStart)
                if (extendEndToNextCueMs > 0L) {
                    val gapToNext = nextStart - cue.endMs
                    if (gapToNext in 0L..extendEndToNextCueMs) end = nextStart
                }
            }
            cue.copy(endMs = maxOf(end, cue.startMs + 1L))
        }
    }

    private val SENTENCE_ENDINGS = setOf('.', '!', '?', '؟', '。')
}

/** One audio track offered by the media container. */
data class AudioTrackCandidate(
    val index: Int,
    val mimeType: String,
    val languageTag: String?,
    val isDefault: Boolean,
    val channelCount: Int,
    /** Container autoselect flag; absent metadata defaults to true. */
    val isAutoselect: Boolean = true
)

/**
 * Chooses the audio track used for speech recognition. An explicit user choice wins,
 * then a matching language, then the container's default track. MediaExtractor does
 * not expose role flags, so this never guesses commentary or description tracks.
 */
object AudioTrackSelector {
    fun select(
        candidates: List<AudioTrackCandidate>,
        preferredTrackIndex: Int? = null,
        preferredLanguageTag: String? = null
    ): AudioTrackCandidate? {
        if (candidates.isEmpty()) return null
        if (preferredTrackIndex != null) {
            candidates.firstOrNull { it.index == preferredTrackIndex }?.let { return it }
        }
        val language = normalize(preferredLanguageTag)
        if (language != null) {
            candidates.firstOrNull { normalize(it.languageTag) == language }?.let { return it }
            val base = language.substringBefore('-')
            candidates.firstOrNull { normalize(it.languageTag)?.substringBefore('-') == base }?.let { return it }
        }
        candidates.firstOrNull { it.isDefault }?.let { return it }
        candidates.firstOrNull { it.isAutoselect }?.let { return it }
        return candidates.first()
    }

    private fun normalize(tag: String?): String? =
        tag?.trim()?.replace('_', '-')?.lowercase()?.takeIf { it.isNotBlank() }
}

/**
 * Channel weights for mono downmix. Stereo is averaged. Multichannel layouts boost
 * the centre channel so dialogue is not buried by the simple 1/N average.
 */
object PcmDownmix {
    private const val FRONT_LEFT = 0x4
    private const val FRONT_RIGHT = 0x8
    private const val FRONT_CENTER = 0x10
    private const val LOW_FREQUENCY = 0x20
    private const val BACK_LEFT = 0x40
    private const val BACK_RIGHT = 0x80
    private const val FRONT_LEFT_OF_CENTER = 0x100
    private const val FRONT_RIGHT_OF_CENTER = 0x200
    private const val BACK_CENTER = 0x400
    private const val SIDE_LEFT = 0x800
    private const val SIDE_RIGHT = 0x1000

    fun weights(channels: Int, channelMask: Int = 0): FloatArray {
        require(channels in 1..8) { "Unsupported channel count." }
        if (channels <= 2) return FloatArray(channels) { 1f / channels }
        val roles = if (channelMask != 0) rolesFromMask(channelMask, channels) else defaultRoles(channels)
        val raw = FloatArray(channels) { roleWeight(roles[it]) }
        val total = raw.sum().takeIf { it > 0f } ?: channels.toFloat()
        return FloatArray(channels) { raw[it] / total }
    }

    fun mix(samples: FloatArray, weights: FloatArray): Float {
        var sum = 0f
        for (index in samples.indices) sum += samples[index] * weights[index]
        return sum
    }

    private fun roleWeight(role: Int): Float = when (role) {
        FRONT_CENTER -> 1.0f
        FRONT_LEFT, FRONT_RIGHT -> 0.707f
        BACK_LEFT, BACK_RIGHT, SIDE_LEFT, SIDE_RIGHT -> 0.5f
        BACK_CENTER -> 0.6f
        FRONT_LEFT_OF_CENTER, FRONT_RIGHT_OF_CENTER -> 0.6f
        LOW_FREQUENCY -> 0.3f
        else -> 0.5f
    }

    private fun rolesFromMask(mask: Int, channels: Int): IntArray {
        val roles = ArrayList<Int>(channels)
        for (bit in 0..30) {
            val role = 1 shl bit
            if ((mask and role) != 0) roles += role
        }
        while (roles.size < channels) roles += BACK_LEFT
        return IntArray(channels) { roles[it] }
    }

    private fun defaultRoles(channels: Int): IntArray = when (channels) {
        3 -> intArrayOf(FRONT_LEFT, FRONT_RIGHT, FRONT_CENTER)
        4 -> intArrayOf(FRONT_LEFT, FRONT_RIGHT, BACK_LEFT, BACK_RIGHT)
        5 -> intArrayOf(FRONT_LEFT, FRONT_RIGHT, FRONT_CENTER, BACK_LEFT, BACK_RIGHT)
        6 -> intArrayOf(FRONT_LEFT, FRONT_RIGHT, FRONT_CENTER, LOW_FREQUENCY, BACK_LEFT, BACK_RIGHT)
        7 -> intArrayOf(FRONT_LEFT, FRONT_RIGHT, FRONT_CENTER, LOW_FREQUENCY, BACK_LEFT, BACK_RIGHT, BACK_CENTER)
        else -> intArrayOf(
            FRONT_LEFT, FRONT_RIGHT, FRONT_CENTER, LOW_FREQUENCY,
            BACK_LEFT, BACK_RIGHT, SIDE_LEFT, SIDE_RIGHT
        )
    }
}

/** PCM encodings reported by MediaCodec; values match android.media.AudioFormat. */
object PcmEncoding {
    const val PCM_16BIT = 2
    const val PCM_8BIT = 3
    const val PCM_FLOAT = 4
    const val PCM_24BIT = 21
    const val PCM_32BIT = 22

    fun bytesPerSample(encoding: Int): Int = when (encoding) {
        PCM_8BIT -> 1
        PCM_16BIT -> 2
        PCM_24BIT -> 3
        PCM_FLOAT, PCM_32BIT -> 4
        else -> throw IllegalArgumentException("Unsupported PCM encoding: $encoding")
    }
}

/** Converts interleaved PCM buffers into mono float samples in [-1, 1]. */
object PcmCodec {
    fun readMono(
        buffer: ByteBuffer,
        encoding: Int,
        channels: Int,
        out: FloatArray,
        channelMask: Int = 0
    ): Int {
        require(channels in 1..8) { "Unsupported channel count." }
        val bytesPerSample = PcmEncoding.bytesPerSample(encoding)
        val frames = buffer.remaining() / (bytesPerSample * channels)
        require(out.size >= frames) { "Output buffer is too small for the decoded frame count." }
        if (frames == 0) return 0
        val weights = PcmDownmix.weights(channels, channelMask)
        val frame = FloatArray(channels)
        val input = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        when (encoding) {
            PcmEncoding.PCM_16BIT -> {
                val samples = input.asShortBuffer()
                for (index in 0 until frames) {
                    repeat(channels) { frame[it] = samples.get() / 32_768f }
                    out[index] = PcmDownmix.mix(frame, weights)
                }
            }
            PcmEncoding.PCM_FLOAT -> {
                val samples = input.asFloatBuffer()
                for (index in 0 until frames) {
                    repeat(channels) { frame[it] = samples.get() }
                    out[index] = PcmDownmix.mix(frame, weights)
                }
            }
            PcmEncoding.PCM_8BIT -> {
                for (index in 0 until frames) {
                    repeat(channels) {
                        val unsigned = input.get().toInt() and 0xFF
                        frame[it] = (unsigned - 128) / 128f
                    }
                    out[index] = PcmDownmix.mix(frame, weights)
                }
            }
            PcmEncoding.PCM_24BIT -> {
                for (index in 0 until frames) {
                    repeat(channels) {
                        val b0 = input.get().toInt() and 0xFF
                        val b1 = input.get().toInt() and 0xFF
                        val b2 = input.get().toInt() and 0xFF
                        var value = b0 or (b1 shl 8) or (b2 shl 16)
                        if (value and 0x800000 != 0) value = value or 0xFF000000.toInt()
                        frame[it] = value / 8_388_608f
                    }
                    out[index] = PcmDownmix.mix(frame, weights)
                }
            }
            PcmEncoding.PCM_32BIT -> {
                val samples = input.asIntBuffer()
                for (index in 0 until frames) {
                    repeat(channels) { frame[it] = samples.get() / 2_147_483_648f }
                    out[index] = PcmDownmix.mix(frame, weights)
                }
            }
            else -> throw IllegalArgumentException("Unsupported PCM encoding: $encoding")
        }
        return frames
    }
}

/**
 * Streaming mono resampler for Vosk. It applies a 4th-order Butterworth
 * low-pass before downsampling, then linearly interpolates. The filter and
 * fractional position are kept across calls so decoded codec chunks join
 * without clicks or sample duplication.
 */
class StreamingMonoResampler(
    private val sourceRate: Int,
    private val targetRate: Int = TARGET_SAMPLE_RATE
) {
    init {
        require(sourceRate in 4_000..384_000) { "Source sample rate is outside the supported range." }
        require(targetRate in 8_000..48_000) { "Target sample rate is outside the supported range." }
    }

    private val step = sourceRate.toDouble() / targetRate.toDouble()
    private val filters: Array<Biquad> = if (sourceRate > targetRate) {
        val cutoff = minOf(targetRate * 0.45, sourceRate * 0.45)
        arrayOf(
            Biquad.lowPass(sourceRate, cutoff, 0.541196100146197),
            Biquad.lowPass(sourceRate, cutoff, 1.306562964876377)
        )
    } else {
        emptyArray()
    }

    private var pending = FloatArray(0)
    private var position = 0.0

    fun process(input: FloatArray, count: Int): ShortArray {
        require(count in 0..input.size) { "Sample count is outside the input array." }
        if (count == 0) return ShortArray(0)

        val filtered = FloatArray(count)
        for (index in 0 until count) {
            var value = input[index]
            for (filter in filters) value = filter.process(value)
            filtered[index] = value
        }

        val previousSize = pending.size
        val combined = FloatArray(previousSize + count)
        System.arraycopy(pending, 0, combined, 0, previousSize)
        System.arraycopy(filtered, 0, combined, previousSize, count)
        pending = combined

        var output = ShortArray(((count / step) + 4).toInt().coerceAtLeast(4))
        var written = 0
        while (true) {
            val index = floor(position).toInt()
            if (index + 1 >= pending.size) break
            val left = pending[index]
            val right = pending[index + 1]
            val fraction = (position - index).toFloat()
            if (written == output.size) output = output.copyOf(output.size * 2)
            output[written++] = toPcm16(left + (right - left) * fraction)
            position += step
        }

        val consumed = floor(position).toInt().coerceIn(0, (pending.size - 1).coerceAtLeast(0))
        if (consumed > 0) {
            pending = pending.copyOfRange(consumed, pending.size)
            position -= consumed
        }
        return if (written == output.size) output else output.copyOf(written)
    }

    private fun toPcm16(value: Float): Short =
        (value.coerceIn(-1f, 1f) * 32_767f).roundToInt().toShort()

    companion object {
        const val TARGET_SAMPLE_RATE = 16_000
    }
}

private class Biquad private constructor(
    private val b0: Double,
    private val b1: Double,
    private val b2: Double,
    private val a1: Double,
    private val a2: Double
) {
    private var z1 = 0.0
    private var z2 = 0.0

    fun process(input: Float): Float {
        val output = b0 * input + z1
        z1 = b1 * input - a1 * output + z2
        z2 = b2 * input - a2 * output
        return output.toFloat()
    }

    companion object {
        fun lowPass(sampleRate: Int, cutoffHz: Double, q: Double): Biquad {
            val omega = 2.0 * PI * cutoffHz / sampleRate
            val cosOmega = cos(omega)
            val alpha = sin(omega) / (2.0 * q)
            val a0 = 1.0 + alpha
            val b0 = (1.0 - cosOmega) / 2.0 / a0
            val b1 = (1.0 - cosOmega) / a0
            val b2 = b0
            val a1 = -2.0 * cosOmega / a0
            val a2 = (1.0 - alpha) / a0
            return Biquad(b0, b1, b2, a1, a2)
        }
    }
}
