package com.path.player.studio.asr

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.path.player.services.CodecProgressGuard
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException

/**
 * Streams a local media file's selected audio track as 16 kHz mono PCM16.
 *
 * Audio is decoded with the device's MediaCodec, downmixed and resampled on the
 * fly, so a multi-hour video never has to be materialized in memory or copied
 * to a temporary audio file.
 */
internal object AudioPcmDecoder {
    private const val TARGET_RATE = StreamingMonoResampler.TARGET_SAMPLE_RATE
    private const val CODEC_TIMEOUT_US = 10_000L

    data class Result(
        val durationMs: Long,
        val sourceSampleRate: Int,
        val sourceChannels: Int,
        val fedSamples: Long,
        val startTimeMs: Long
    )

    suspend fun decode(
        context: Context,
        uri: Uri,
        startPositionMs: Long = 0L,
        maxDurationMs: Long? = null,
        preferredAudioTrackIndex: Int? = null,
        preferredAudioLanguageTag: String? = null,
        shouldContinue: () -> Boolean = { true },
        onProgress: (Float) -> Unit,
        onPcm16Mono: (samples: ShortArray, count: Int, presentationTimeUs: Long) -> Unit
    ): Result {
        require(startPositionMs >= 0L) { "Start position cannot be negative." }
        require(maxDurationMs == null || maxDurationMs > 0L) { "Maximum duration must be positive." }
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val trackIndex = selectAudioTrack(extractor, preferredAudioTrackIndex, preferredAudioLanguageTag)
            val inputFormat = extractor.getTrackFormat(trackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IOException("کدک صوتی این فایل شناسایی نشد.")
            val durationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                -1L
            }
            extractor.selectTrack(trackIndex)
            if (startPositionMs > 0L) {
                extractor.seekTo(startPositionMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var pcmEncoding = if (inputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                inputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }
            var channelMask = inputFormat.optionalInteger(MediaFormat.KEY_CHANNEL_MASK)
            var resampler = StreamingMonoResampler(sampleRate, TARGET_RATE)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var firstOutputPtsUs = -1L
            var lastReportedFraction = -1f
            var mono = FloatArray(0)
            var fedSamples = 0L
            var lastQueuedPtsUs = 0L
            var idleIterations = 0
            val progressGuard = CodecProgressGuard(idleTimeoutMs = 60_000L)

            while (!outputDone) {
                currentCoroutineContext().ensureActive()
                if (!shouldContinue()) break
                progressGuard.check("رمزگشای صوت")

                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inputIndex >= 0) {
                        val input = codec.getInputBuffer(inputIndex)
                            ?: throw IOException("بافر ورودی رمزگشای صوت در دسترس نیست.")
                        input.clear()
                        val size = extractor.readSampleData(input, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(
                                inputIndex,
                                0,
                                0,
                                lastQueuedPtsUs,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            val pts = extractor.sampleTime.coerceAtLeast(0L)
                            lastQueuedPtsUs = pts
                            val flags = if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
                                MediaCodec.BUFFER_FLAG_KEY_FRAME
                            } else {
                                0
                            }
                            codec.queueInputBuffer(inputIndex, 0, size, pts, flags)
                            extractor.advance()
                        }
                        progressGuard.markProgress()
                        idleIterations = 0
                    }
                }

                val outputIndex = codec.dequeueOutputBuffer(info, CODEC_TIMEOUT_US)
                when {
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outputFormat = codec.outputFormat
                        sampleRate = outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        pcmEncoding = if (outputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        } else {
                            AudioFormat.ENCODING_PCM_16BIT
                        }
                        channelMask = outputFormat.optionalInteger(MediaFormat.KEY_CHANNEL_MASK)
                        if (sampleRate !in 4_000..384_000 || channels !in 1..8) {
                            throw IOException("نرخ نمونه‌برداری یا تعداد کانال صدای این فایل پشتیبانی نمی‌شود.")
                        }
                        resampler = StreamingMonoResampler(sampleRate, TARGET_RATE)
                        mono = FloatArray(0)
                        progressGuard.markProgress()
                        idleIterations = 0
                    }
                    outputIndex == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> Unit
                    outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        idleIterations++
                        if (idleIterations > 3_000) {
                            throw IOException("رمزگشای صوت بیش از حد منتظر ماند.")
                        }
                    }
                    outputIndex >= 0 -> {
                        progressGuard.markProgress()
                        idleIterations = 0
                        if (info.size > 0) {
                            val output = codec.getOutputBuffer(outputIndex)
                                ?: throw IOException("بافر خروجی رمزگشای صوت در دسترس نیست.")
                            output.position(info.offset)
                            output.limit(info.offset + info.size)
                            val bytesPerFrame = PcmEncoding.bytesPerSample(pcmEncoding) * channels
                            val frames = info.size / bytesPerFrame
                            if (frames > 0) {
                                if (firstOutputPtsUs < 0L) {
                                    firstOutputPtsUs = info.presentationTimeUs.coerceAtLeast(0L)
                                }
                                if (mono.size < frames) mono = FloatArray(frames)
                                val count = PcmCodec.readMono(output, pcmEncoding, channels, mono, channelMask)
                                if (count > 0) {
                                    val pcm = resampler.process(mono, count)
                                    if (pcm.isNotEmpty()) {
                                        onPcm16Mono(pcm, pcm.size, info.presentationTimeUs)
                                        fedSamples += pcm.size
                                    }
                                }
                                if (maxDurationMs != null && firstOutputPtsUs >= 0L &&
                                    info.presentationTimeUs - firstOutputPtsUs >= maxDurationMs * 1000L
                                ) {
                                    // Bounded probe: stop after the requested window instead of
                                    // decoding the whole file.
                                    outputDone = true
                                }
                            }
                            if (durationUs > 0L && firstOutputPtsUs >= 0L) {
                                val totalUs = (durationUs - firstOutputPtsUs).coerceAtLeast(1L)
                                val fraction = ((info.presentationTimeUs - firstOutputPtsUs).toFloat() / totalUs)
                                    .coerceIn(0f, 1f)
                                if (fraction - lastReportedFraction >= 0.005f || fraction >= 1f) {
                                    lastReportedFraction = fraction
                                    onProgress(fraction)
                                }
                            }
                        }
                        val endOfStream = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        codec.releaseOutputBuffer(outputIndex, false)
                        if (endOfStream) outputDone = true
                    }
                }
            }

            if (fedSamples <= 0L) {
                throw IOException("هیچ نمونهٔ صوتی قابل رمزگشایی در این فایل پیدا نشد.")
            }
            onProgress(1f)
            return Result(
                durationMs = if (durationUs > 0L) durationUs / 1000L else 0L,
                sourceSampleRate = sampleRate,
                sourceChannels = channels,
                fedSamples = fedSamples,
                startTimeMs = firstOutputPtsUs.coerceAtLeast(0L) / 1000L
            )
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun selectAudioTrack(
        extractor: MediaExtractor,
        preferredIndex: Int?,
        preferredLanguageTag: String?
    ): Int {
        val candidates = (0 until extractor.trackCount).mapNotNull { index ->
            val format = extractor.getTrackFormat(index)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (!mime.startsWith("audio/")) return@mapNotNull null
            val autoselect = if (format.containsKey(MediaFormat.KEY_IS_AUTOSELECT)) {
                format.optionalInteger(MediaFormat.KEY_IS_AUTOSELECT) != 0
            } else {
                true
            }
            AudioTrackCandidate(
                index = index,
                mimeType = mime,
                languageTag = format.optionalString(MediaFormat.KEY_LANGUAGE),
                isDefault = format.optionalInteger(MediaFormat.KEY_IS_DEFAULT) != 0 ||
                    format.optionalInteger("isDefault") != 0,
                channelCount = format.optionalInteger(MediaFormat.KEY_CHANNEL_COUNT),
                isAutoselect = autoselect
            )
        }
        return AudioTrackSelector.select(candidates, preferredIndex, preferredLanguageTag)?.index
            ?: throw IOException("این فایل مسیر صوتی قابل پردازش ندارد.")
    }

    private fun MediaFormat.optionalInteger(key: String): Int =
        if (containsKey(key)) runCatching { getInteger(key) }.getOrDefault(0) else 0

    private fun MediaFormat.optionalString(key: String): String? =
        if (containsKey(key)) runCatching { getString(key) }.getOrNull() else null
}
