package com.path.player.services

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import com.path.player.core.io.CacheLeaseRegistry
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Extracts a local video's first audio track.
 * AAC is remuxed losslessly. Other device-decodable codecs are decoded to PCM
 * and encoded as AAC-LC for the OS transcription gateway.
 */
object VideoAudioExtractor {
    private const val MAX_OUTPUT_BYTES = 20L * 1024 * 1024
    private const val DEFAULT_BUFFER_BYTES = 1024 * 1024
    private const val MAX_BUFFER_BYTES = 8 * 1024 * 1024
    private const val AAC_BITRATE_STEREO = 128_000
    private const val AAC_BITRATE_MONO = 64_000
    private const val CODEC_TIMEOUT_US = 10_000L

    data class ExtractedAudio(
        val file: File,
        val mimeType: String,
        val durationMs: Long,
        val sourceCodec: String,
        val transcoded: Boolean
    )

    fun extract(context: Context, videoUri: Uri): ExtractedAudio {
        val output = File.createTempFile("os-audio-", ".m4a", context.cacheDir)
        CacheLeaseRegistry.acquire(output)
        val extractor = MediaExtractor()
        var success = false
        try {
            extractor.setDataSource(context, videoUri, null)
            val track = findAudioTrack(extractor)
            val sourceFormat = extractor.getTrackFormat(track)
            val sourceMime = sourceFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IOException("کدک صوتی ویدیو شناسایی نشد.")
            val durationUs = if (sourceFormat.containsKey(MediaFormat.KEY_DURATION))
                sourceFormat.getLong(MediaFormat.KEY_DURATION) else 0L

            if (sourceMime == MediaFormat.MIMETYPE_AUDIO_AAC) {
                remuxAac(extractor, track, sourceFormat, output)
                success = true
                return ExtractedAudio(output, "audio/mp4", durationUs / 1000L, sourceMime, false)
            }

            transcodeToAac(extractor, track, sourceFormat, output)
            success = true
            return ExtractedAudio(output, "audio/mp4", durationUs / 1000L, sourceMime, true)
        } catch (failure: Exception) {
            if (failure is IOException) throw failure
            throw IOException("استخراج یا تبدیل صدای ویدیو ناموفق بود: ${failure.message ?: "کدک پشتیبانی نمی‌شود."}", failure)
        } finally {
            runCatching { extractor.release() }
            if (!success) {
                CacheLeaseRegistry.release(output)
                output.delete()
            }
        }
    }

    private fun findAudioTrack(extractor: MediaExtractor): Int {
        for (index in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) return index
        }
        throw IOException("این ویدیو مسیر صوتی قابل استخراج ندارد.")
    }

    private fun remuxAac(
        extractor: MediaExtractor,
        trackIndex: Int,
        format: MediaFormat,
        output: File
    ) {
        var muxer: MediaMuxer? = null
        var started = false
        try {
            extractor.selectTrack(trackIndex)
            muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outputTrack = muxer.addTrack(format)
            muxer.start()
            started = true
            val requested = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE))
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else DEFAULT_BUFFER_BYTES
            val buffer = ByteBuffer.allocateDirect(requested.coerceIn(64 * 1024, MAX_BUFFER_BYTES))
            val info = MediaCodec.BufferInfo()
            var samples = 0
            var total = 0L
            while (true) {
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                total += size
                if (size > buffer.capacity() || total > MAX_OUTPUT_BYTES) {
                    throw IOException("حجم صدای استخراج‌شده بیشتر از محدودیت ۲۰ مگابایت است.")
                }
                val sampleFlags = if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_ENCRYPTED != 0) {
                    throw IOException("صدای رمزگذاری‌شده یا محافظت‌شده برای تبدیل زیرنویس پشتیبانی نمی‌شود.")
                } else if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                info.set(0, size, extractor.sampleTime, sampleFlags)
                if (info.presentationTimeUs >= 0) {
                    buffer.position(0)
                    buffer.limit(size)
                    muxer.writeSampleData(outputTrack, buffer, info)
                    samples++
                }
                if (!extractor.advance()) break
            }
            if (samples == 0) throw IOException("صدای AAC قابل استفاده‌ای در ویدیو پیدا نشد.")
            muxer.stop()
            started = false
            if (output.length() > MAX_OUTPUT_BYTES) throw IOException("حجم فایل صوتی از ۲۰ مگابایت بیشتر شد.")
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    private fun transcodeToAac(
        extractor: MediaExtractor,
        trackIndex: Int,
        sourceFormat: MediaFormat,
        output: File
    ) {
        val sourceMime = sourceFormat.getString(MediaFormat.KEY_MIME).orEmpty()
        val decoder = try {
            MediaCodec.createDecoderByType(sourceMime)
        } catch (failure: Exception) {
            throw IOException("این گوشی رمزگشای صوتی برای کدک $sourceMime ندارد.", failure)
        }
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var decoderStarted = false
        var encoderStarted = false
        var encoderInputEnded = false
        var encoderOutputEnded = false
        var outputTrack = -1
        var lastPresentationTimeUs = 0L
        val progressGuard = CodecProgressGuard(idleTimeoutMs = 30_000L)

        fun drainEncoder() {
            val activeEncoder = encoder ?: return
            val info = MediaCodec.BufferInfo()
            while (true) {
                progressGuard.check("رمزگذار AAC")
                val index = activeEncoder.dequeueOutputBuffer(info, 0)
                when {
                    index == MediaCodec.INFO_TRY_AGAIN_LATER -> return
                    index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        progressGuard.markProgress()
                        if (muxerStarted) throw IOException("فرمت خروجی رمزگذار چند بار تغییر کرد.")
                        muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                        outputTrack = muxer!!.addTrack(activeEncoder.outputFormat)
                        muxer!!.start()
                        muxerStarted = true
                    }
                    index == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> Unit
                    index >= 0 -> {
                        progressGuard.markProgress()
                        val encoded = activeEncoder.getOutputBuffer(index)
                        if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                            if (!muxerStarted || encoded == null) {
                                activeEncoder.releaseOutputBuffer(index, false)
                                throw IOException("خروجی صوتی قبل از آماده‌شدن ظرف M4A دریافت شد.")
                            }
                            if (output.length() + info.size > MAX_OUTPUT_BYTES) {
                                activeEncoder.releaseOutputBuffer(index, false)
                                throw IOException("حجم صدای تبدیل‌شده بیشتر از ۲۰ مگابایت است.")
                            }
                            encoded.position(info.offset)
                            encoded.limit(info.offset + info.size)
                            muxer!!.writeSampleData(outputTrack, encoded, info)
                        }
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            encoderOutputEnded = true
                        }
                        activeEncoder.releaseOutputBuffer(index, false)
                        if (encoderOutputEnded) return
                    }
                }
            }
        }

        try {
            extractor.selectTrack(trackIndex)
            decoder.configure(sourceFormat, null, null, 0)
            decoder.start()
            decoderStarted = true

            var decoderInputEnded = false
            var decoderOutputEnded = false
            var pcmSampleRate = 0
            var pcmChannels = 0
            var pcmEncoding = android.media.AudioFormat.ENCODING_PCM_16BIT

            while (!encoderOutputEnded) {
                progressGuard.check("رمزگشای صوت")
                if (!decoderInputEnded) {
                    val inputIndex = decoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inputIndex >= 0) {
                        val input = decoder.getInputBuffer(inputIndex)
                            ?: throw IOException("بافر ورودی رمزگشای صوت در دسترس نیست.")
                        input.clear()
                        val size = extractor.readSampleData(input, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(
                                inputIndex, 0, 0, lastPresentationTimeUs,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            decoderInputEnded = true
                            progressGuard.markProgress()
                        } else {
                            val pts = extractor.sampleTime.coerceAtLeast(0L)
                            lastPresentationTimeUs = pts
                            val sampleFlags = extractor.sampleFlags
                            if (sampleFlags and MediaExtractor.SAMPLE_FLAG_ENCRYPTED != 0) {
                                throw IOException("صدای رمزگذاری‌شده یا محافظت‌شده برای تبدیل زیرنویس پشتیبانی نمی‌شود.")
                            }
                            val codecFlags = if (sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0)
                                MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                            decoder.queueInputBuffer(inputIndex, 0, size, pts, codecFlags)
                            progressGuard.markProgress()
                            extractor.advance()
                        }
                    }
                }

                val decoderInfo = MediaCodec.BufferInfo()
                val decodedIndex = decoder.dequeueOutputBuffer(decoderInfo, CODEC_TIMEOUT_US)
                when {
                    decodedIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        progressGuard.markProgress()
                        val decodedFormat = decoder.outputFormat
                        pcmSampleRate = decodedFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        pcmChannels = decodedFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        pcmEncoding = if (decodedFormat.containsKey(MediaFormat.KEY_PCM_ENCODING))
                            decodedFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        else android.media.AudioFormat.ENCODING_PCM_16BIT

                        if (pcmSampleRate !in 8_000..192_000 || pcmChannels !in 1..2) {
                            throw IOException("تعداد کانال یا نرخ نمونه‌برداری صدای این ویدیو پشتیبانی نمی‌شود.")
                        }
                        val encoderFormat = MediaFormat.createAudioFormat(
                            MediaFormat.MIMETYPE_AUDIO_AAC, pcmSampleRate, pcmChannels
                        ).apply {
                            setInteger(MediaFormat.KEY_AAC_PROFILE, android.media.MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                            setInteger(MediaFormat.KEY_BIT_RATE, if (pcmChannels == 1) AAC_BITRATE_MONO else AAC_BITRATE_STEREO)
                            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
                        }
                        encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                        encoder!!.configure(encoderFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                        encoder!!.start()
                        encoderStarted = true
                    }
                    decodedIndex >= 0 -> {
                        progressGuard.markProgress()
                        val decoded = decoder.getOutputBuffer(decodedIndex)
                        if (decoderInfo.size > 0) {
                            if (encoder == null || pcmSampleRate == 0) {
                                decoder.releaseOutputBuffer(decodedIndex, false)
                                throw IOException("رمزگشای صوت قالب PCM را اعلام نکرد.")
                            }
                            if (decoded == null) {
                                decoder.releaseOutputBuffer(decodedIndex, false)
                                throw IOException("بافر PCM خروجی در دسترس نیست.")
                            }
                            val pcm = decoded.duplicate().apply {
                                position(decoderInfo.offset)
                                limit(decoderInfo.offset + decoderInfo.size)
                            }
                            val pcm16 = convertToPcm16(pcm, pcmEncoding)
                            feedPcmToEncoder(pcm16, decoderInfo.presentationTimeUs, pcmSampleRate, pcmChannels, encoder!!, ::drainEncoder, progressGuard)
                        }
                        val isEos = decoderInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        decoder.releaseOutputBuffer(decodedIndex, false)
                        if (isEos) {
                            decoderOutputEnded = true
                            if (!encoderInputEnded) {
                                queueEncoderEos(encoder!!, decoderInfo.presentationTimeUs, ::drainEncoder, progressGuard)
                                encoderInputEnded = true
                            }
                        }
                    }
                }
                if (decoderOutputEnded && encoderOutputEnded) break
                drainEncoder()
            }
            if (!muxerStarted || output.length() == 0L) {
                throw IOException("تبدیل صوت خروجی معتبری تولید نکرد.")
            }
            muxer!!.stop()
            muxerStarted = false
            if (output.length() > MAX_OUTPUT_BYTES) throw IOException("حجم صدای تبدیل‌شده بیشتر از ۲۰ مگابایت است.")
        } finally {
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            if (encoderStarted) runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            if (decoderStarted) runCatching { decoder.stop() }
            runCatching { decoder.release() }
        }
    }

    private fun feedPcmToEncoder(
        pcm16: ByteBuffer,
        presentationTimeUs: Long,
        sampleRate: Int,
        channels: Int,
        encoder: MediaCodec,
        drainEncoder: () -> Unit,
        progressGuard: CodecProgressGuard
    ) {
        val frameBytes = channels * 2
        var consumed = 0
        val total = pcm16.remaining()
        while (pcm16.hasRemaining()) {
            progressGuard.check("ورودی رمزگذار AAC")
            val inputIndex = encoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
            if (inputIndex < 0) {
                drainEncoder()
                continue
            }
            val input = encoder.getInputBuffer(inputIndex)
                ?: throw IOException("بافر ورودی رمزگذار AAC در دسترس نیست.")
            input.clear()
            val amount = minOf(input.remaining(), pcm16.remaining())
            val aligned = amount - (amount % frameBytes)
            if (aligned <= 0) throw IOException("ظرفیت بافر رمزگذار AAC برای یک فریم صوتی کافی نیست.")
            val oldLimit = pcm16.limit()
            pcm16.limit(pcm16.position() + aligned)
            input.put(pcm16)
            pcm16.limit(oldLimit)
            val pts = presentationTimeUs + (consumed.toLong() / frameBytes) * 1_000_000L / sampleRate
            encoder.queueInputBuffer(inputIndex, 0, aligned, pts, 0)
            progressGuard.markProgress()
            consumed += aligned
            drainEncoder()
        }
        if (total == 0) drainEncoder()
    }

    private fun queueEncoderEos(
        encoder: MediaCodec,
        endPresentationTimeUs: Long,
        drainEncoder: () -> Unit,
        progressGuard: CodecProgressGuard
    ) {
        while (true) {
            progressGuard.check("پایان رمزگذاری AAC")
            val inputIndex = encoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
            if (inputIndex >= 0) {
                encoder.queueInputBuffer(
                    inputIndex, 0, 0, endPresentationTimeUs.coerceAtLeast(0L), MediaCodec.BUFFER_FLAG_END_OF_STREAM
                )
                progressGuard.markProgress()
                return
            }
            drainEncoder()
        }
    }

    private fun convertToPcm16(source: ByteBuffer, encoding: Int): ByteBuffer {
        val input = source.slice().order(ByteOrder.nativeOrder())
        return when (encoding) {
            android.media.AudioFormat.ENCODING_PCM_16BIT -> input
            android.media.AudioFormat.ENCODING_PCM_FLOAT -> {
                if (input.remaining() % 4 != 0) throw IOException("دادهٔ PCM شناور ناقص است.")
                val output = ByteBuffer.allocateDirect(input.remaining() / 2).order(ByteOrder.nativeOrder())
                while (input.remaining() >= 4) {
                    val value = input.float.coerceIn(-1f, 1f)
                    val scaled = (value * if (value < 0f) 32768f else 32767f).toInt()
                    output.putShort(scaled.toShort())
                }
                output.flip()
                output
            }
            android.media.AudioFormat.ENCODING_PCM_8BIT -> {
                val output = ByteBuffer.allocateDirect(input.remaining() * 2).order(ByteOrder.nativeOrder())
                while (input.hasRemaining()) {
                    val unsigned = input.get().toInt() and 0xFF
                    output.putShort(((unsigned - 128) shl 8).toShort())
                }
                output.flip()
                output
            }
            else -> throw IOException("نوع نمونه‌برداری PCM این دستگاه پشتیبانی نمی‌شود.")
        }
    }
}
