package com.path.player.services

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.annotation.OptIn
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.path.player.feature.player.HdrToneMapStrategy
import com.path.player.studio.TranscodeCapability
import com.path.player.studio.TranscodeOutputPolicy
import com.path.player.studio.TranscodeRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

data class TranscodeResult(
    val file: File,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val videoMime: String,
    val hasAudio: Boolean,
    val sizeBytes: Long,
    val toneMapped: Boolean,
    val requestedVideoBitrateKbps: Int,
    val requestedAudioBitrateKbps: Int,
    val actualVideoBitrateKbps: Int? = null,
    val actualAudioBitrateKbps: Int? = null,
    val warnings: List<String> = emptyList()
)

/**
 * Real decode → effect → encode → mux transcoding through Media3 Transformer.
 *
 * Unlike [MediaTrimExporter] (lossless remux), this pipeline re-encodes samples, so it can change
 * the video codec (for example HEVC → H.264 for older players), change resolution, and tone-map
 * HDR to SDR. It is a genuine transcode: the encoder is the platform MediaCodec encoder that
 * Transformer selects, and unsupported combinations surface as a clear Persian error instead of a
 * silent remux. Everything here runs on a real device; the pure policy lives in
 * [com.path.player.studio.TranscodeRequest] and is JVM-tested.
 */
@UnstableApi
object VideoTranscoder {

    suspend fun transcode(
        context: Context,
        source: Uri,
        request: TranscodeRequest,
        output: File,
        capability: TranscodeCapability,
        hdrStrategy: HdrToneMapStrategy = HdrToneMapStrategy.TONE_MAP_OPENGL,
        onProgress: (Float) -> Unit = {}
    ): TranscodeResult = withContext(Dispatchers.Main) {
        if (!capability.isSupported(request)) {
            throw IOException(unsupportedMessage(request, capability))
        }
        // Transformer requires a Looper thread to start, but file and MediaExtractor work must
        // stay off the main thread. Never delete a pre-existing file: it may not belong to us.
        withContext(Dispatchers.IO) {
            if (output.exists()) {
                throw IOException("فایل خروجی از قبل وجود دارد و برای جلوگیری از حذف داده بازنویسی نمی‌شود.")
            }
            output.parentFile?.mkdirs()
        }

        val completion = CompletableDeferred<ExportResult>()
        val transformer = buildTransformer(context, request, completion)
        val composition = buildComposition(source, request, hdrStrategy)
        val progressJob = startProgressPump(transformer, onProgress)
        val toneMapRequested = request.toneMapHdrToSdr &&
            hdrStrategy in setOf(
                HdrToneMapStrategy.TONE_MAP_MEDIACODEC,
                HdrToneMapStrategy.TONE_MAP_OPENGL,
                HdrToneMapStrategy.SDR_FALLBACK
            )
        val toneMapApplied = toneMapRequested &&
            withContext(Dispatchers.IO) { isHdrSource(context, source) }
        try {
            transformer.start(composition, output.absolutePath)
            val result = completion.await()
            progressJob.cancel()
            onProgress(1f)
            val validated = withContext(Dispatchers.IO) {
                validateOutput(context, output, request, result, toneMapApplied)
            }
            val outputStillHdr = toneMapApplied && withContext(Dispatchers.IO) {
                isHdrSource(context, Uri.fromFile(output))
            }
            val warnings = buildList {
                val (requestedWidth, requestedHeight) = request.outputDimensions()
                if (validated.width != requestedWidth || validated.height != requestedHeight) {
                    add(
                        "رزولوشن خروجی ${validated.width}×${validated.height} با درخواست " +
                            "${requestedWidth}×${requestedHeight} متفاوت است؛ رمزگذار دستگاه آن را تغییر داد."
                    )
                }
                if (validated.videoMime != request.videoCodec.mime) {
                    add(
                        "کدک خروجی ${validated.videoMime} با درخواست ${request.videoCodec.mime} متفاوت است؛ " +
                            "رمزگذار دستگاه کدک دیگری انتخاب کرد."
                    )
                }
                if (!TranscodeOutputPolicy.durationWithinTolerance(validated.durationMs, request.outputDurationMs)) {
                    add(
                        "مدت خروجی ${validated.durationMs} میلی‌ثانیه با برش درخواستی ${request.outputDurationMs} " +
                            "میلی‌ثانیه در محدودهٔ مجاز نیست؛ برش دقیقاً اعمال نشده است."
                    )
                }
                val actualVideo = validated.actualVideoBitrateKbps
                if (actualVideo != null && actualVideo > 0 &&
                    kotlin.math.abs(actualVideo - request.videoBitrateKbps) >
                    (request.videoBitrateKbps * 0.3).toInt()
                ) {
                    add(
                        "نرخ بیت ویدیوی خروجی حدود ${actualVideo} کیلوبیت/ثانیه است، نه " +
                            "${request.videoBitrateKbps}؛ رمزگذار دستگاه آن را محدود کرد."
                    )
                }
                val actualAudio = validated.actualAudioBitrateKbps
                if (request.keepsAudio && actualAudio != null && actualAudio > 0 &&
                    kotlin.math.abs(actualAudio - request.audioBitrateKbps) >
                    (request.audioBitrateKbps * 0.3).toInt()
                ) {
                    add(
                        "نرخ بیت صدای خروجی حدود ${actualAudio} کیلوبیت/ثانیه است، نه " +
                            "${request.audioBitrateKbps}؛ رمزگذار دستگاه آن را محدود کرد."
                    )
                }
                if (request.toneMapHdrToSdr && !toneMapApplied) {
                    add("منبع HDR نبود یا مسیر نگاشت تن انتخاب نشد؛ فایل بدون نگاشت تن ساخته شد.")
                } else if (outputStillHdr) {
                    add("خروجی هنوز نشانه‌های HDR دارد؛ نگاشت تن کامل اعمال نشد.")
                }
            }
            validated.copy(
                warnings = warnings,
                toneMapped = TranscodeOutputPolicy.effectiveToneMapped(validated.toneMapped, outputStillHdr)
            )
        } catch (cancelled: CancellationException) {
            transformer.cancel()
            progressJob.cancel()
            withContext(NonCancellable + Dispatchers.IO) { output.delete() }
            throw cancelled
        } catch (error: Throwable) {
            progressJob.cancel()
            withContext(NonCancellable + Dispatchers.IO) { output.delete() }
            if (error is IOException) throw error
            throw IOException(describeFailure(error), error)
        }
    }

    private fun buildTransformer(
        context: Context,
        request: TranscodeRequest,
        completion: CompletableDeferred<ExportResult>
    ): Transformer {
        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                completion.complete(exportResult)
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException
            ) {
                completion.completeExceptionally(exportException)
            }
        }
        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                    .setBitrate(request.videoBitrateKbps * 1_000)
                    .build()
            )
            .apply {
                if (request.keepsAudio) {
                    setRequestedAudioEncoderSettings(
                        AudioEncoderSettings.Builder()
                            .setBitrate(request.audioBitrateKbps * 1_000)
                            .build()
                    )
                }
            }
            .build()
        return Transformer.Builder(context)
            .setVideoMimeType(request.videoCodec.mime)
            .apply { if (request.keepsAudio) setAudioMimeType(request.audioCodec.mime) }
            .setEncoderFactory(encoderFactory)
            .addListener(listener)
            .build()
    }

    /** Maps the pure HDR decision to the concrete Media3 Transformer HDR mode. */
    @OptIn(ExperimentalApi::class)
    fun transformerHdrMode(strategy: HdrToneMapStrategy): Int = when (strategy) {
        HdrToneMapStrategy.TONE_MAP_MEDIACODEC -> Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_MEDIACODEC
        HdrToneMapStrategy.TONE_MAP_OPENGL -> Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL
        HdrToneMapStrategy.SDR_FALLBACK -> Composition.HDR_MODE_EXPERIMENTAL_FORCE_INTERPRET_HDR_AS_SDR
        HdrToneMapStrategy.NONE_SDR, HdrToneMapStrategy.PASSTHROUGH_HDR -> Composition.HDR_MODE_KEEP_HDR
    }

    private fun buildComposition(
        source: Uri,
        request: TranscodeRequest,
        hdrStrategy: HdrToneMapStrategy
    ): Composition {
        val (targetWidth, targetHeight) = request.outputDimensions()
        val videoEffects = mutableListOf<Effect>()
        // Only scale when the user actually asked for a smaller long edge.
        if (request.targetLongEdge != null) {
            videoEffects += Presentation.createForWidthAndHeight(
                targetWidth,
                targetHeight,
                Presentation.LAYOUT_SCALE_TO_FIT
            )
        }
        val audioProcessors = emptyList<AudioProcessor>()
        val edited = EditedMediaItem.Builder(
            MediaItem.Builder()
                .setUri(source)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(request.trimStartMs)
                        .apply {
                            request.trimEndMs?.let { setEndPositionMs(it) }
                        }
                        .build()
                )
                .build()
        )
            .setRemoveAudio(request.removeAudio)
            .setEffects(Effects(audioProcessors, videoEffects))
            .build()

        val sequence = EditedMediaItemSequence.Builder(edited).build()
        val hdrMode = if (request.toneMapHdrToSdr) {
            transformerHdrMode(hdrStrategy)
        } else {
            Composition.HDR_MODE_KEEP_HDR
        }
        return Composition.Builder(sequence)
            .setHdrMode(hdrMode)
            .build()
    }

    private fun CoroutineScope.startProgressPump(
        transformer: Transformer,
        onProgress: (Float) -> Unit
    ): Job = launch {
        val holder = ProgressHolder()
        while (true) {
            val state = runCatching { transformer.getProgress(holder) }.getOrNull()
            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                onProgress((holder.progress / 100f).coerceIn(0f, 1f))
            }
            ensureActive()
            delay(250)
        }
    }

    private fun validateOutput(
        context: Context,
        output: File,
        request: TranscodeRequest,
        exportResult: ExportResult,
        toneMapped: Boolean
    ): TranscodeResult {
        if (!output.isFile || output.length() <= 0L) {
            throw IOException("فایل خروجی ساخته نشد.")
        }
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(output.absolutePath)
            var width = 0
            var height = 0
            var videoMime: String? = null
            var videoBitrate: Int? = null
            var audioBitrate: Int? = null
            var hasAudio = false
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") && videoMime == null) {
                    videoMime = mime
                    width = format.optInt(MediaFormat.KEY_WIDTH)
                    height = format.optInt(MediaFormat.KEY_HEIGHT)
                    videoBitrate = format.optInt(MediaFormat.KEY_BIT_RATE).takeIf { it > 0 }
                }
                if (mime.startsWith("audio/")) {
                    hasAudio = true
                    if (audioBitrate == null) {
                        audioBitrate = format.optInt(MediaFormat.KEY_BIT_RATE).takeIf { it > 0 }
                    }
                }
            }
            if (videoMime == null) throw IOException("خروجی هیچ جریان ویدیویی معتبری ندارد.")
            if (!request.removeAudio && !hasAudio) throw IOException("خروجی جریان صدا را از دست داد.")
            if (TranscodeOutputPolicy.hasUnexpectedAudio(request.removeAudio, hasAudio)) {
                throw IOException("خروجی با وجود درخواست حذف صدا هنوز جریان صدا دارد؛ خروجی معتبر نیست.")
            }
            val durationMs = readDurationMs(context, Uri.fromFile(output))
                .takeIf { it > 0 } ?: exportResult.durationMs
            if (durationMs <= 0) throw IOException("مدت خروجی قابل خواندن نیست.")
            return TranscodeResult(
                file = output,
                durationMs = durationMs,
                width = width,
                height = height,
                videoMime = videoMime,
                hasAudio = hasAudio,
                sizeBytes = output.length(),
                toneMapped = toneMapped,
                requestedVideoBitrateKbps = request.videoBitrateKbps,
                requestedAudioBitrateKbps = request.audioBitrateKbps,
                actualVideoBitrateKbps = videoBitrate?.div(1_000),
                actualAudioBitrateKbps = audioBitrate?.div(1_000)
            )
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun readDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (error: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun MediaFormat.optInt(key: String): Int =
        if (containsKey(key)) runCatching { getInteger(key) }.getOrDefault(0) else 0

    private fun unsupportedMessage(request: TranscodeRequest, capability: TranscodeCapability): String {
        if (!capability.supports(request.videoCodec)) {
            return "این دستگاه کدگذار ${request.videoCodec.label} ندارد؛ کدک دیگری انتخاب کن."
        }
        if (!request.removeAudio && !capability.supports(request.audioCodec)) {
            return "این دستگاه کدگذار ${request.audioCodec.label} ندارد؛ صدای خروجی را حذف کن یا کدک دیگری برگزین."
        }
        return "این ترکیب کدک/ظرف روی این دستگاه پشتیبانی نمی‌شود."
    }

    private fun describeFailure(error: Throwable): String {
        val export = error as? ExportException
        val codeName = export?.let { ExportException.getErrorCodeName(it.errorCode) } ?: ""
        return when {
            codeName.contains("ENCODER", ignoreCase = true) ->
                "کدگذار دستگاه نتوانست این ترکیب را پردازش کند. کدک یا ابعاد دیگری را امتحان کن."
            codeName.contains("DECODER", ignoreCase = true) ->
                "رمزگشای دستگاه نتوانست فایل منبع را بخواند."
            codeName.contains("MUX", ignoreCase = true) ->
                "نوشتن ظرف خروجی شکست خورد؛ فضای ذخیره‌سازی را بررسی کن."
            else -> "تبدیل ناموفق بود: ${export?.message ?: error.message ?: "خطای ناشناخته"}"
        }
    }

    /** True when the file carries an HDR transfer characteristic that benefits from tone mapping. */
    fun isHdrSource(context: Context, source: Uri): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, source)
            val transfer = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER
            )?.toIntOrNull()
            transfer == android.media.MediaFormat.COLOR_TRANSFER_ST2084 ||
                transfer == android.media.MediaFormat.COLOR_TRANSFER_HLG
        } catch (error: Exception) {
            false
        } finally {
            runCatching { retriever.release() }
        }
    }
}
