package com.path.player.ui.studio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.path.player.core.io.CacheLeaseRegistry
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSecureWindow
import com.path.player.designsystem.OsSpacing
import com.path.player.designsystem.OsWindowPrivacy
import com.path.player.feature.player.HdrToneMappingPolicy
import com.path.player.library.LibraryVideo
import com.path.player.plugin.InstalledPlugin
import com.path.player.plugin.PluginBundleReader
import com.path.player.plugin.PluginRegistry
import com.path.player.plugin.PluginSandbox
import com.path.player.services.TranscodeCapabilities
import com.path.player.services.TranslationEngineAvailability
import com.path.player.services.TranslationEngineCatalog
import com.path.player.services.VideoTranscoder
import com.path.player.studio.TranscodeCapability
import com.path.player.studio.TranscodeRequest
import com.path.player.studio.TranscodeVideoCodec
import com.path.player.studio.VideoTranscript
import com.path.player.studio.vision.FrameSampler
import com.path.player.studio.vision.OnDeviceVisionQa
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.diarization.DiarizationOptions
import com.path.player.subtitles.diarization.DiarizationService
import com.path.player.sync.LocalSyncClient
import com.path.player.sync.LocalSyncHost
import com.path.player.sync.PairingSecret
import com.path.player.sync.RemoteCommand
import com.path.player.sync.RemoteCommandType
import com.path.player.sync.SyncDiscovery
import com.path.player.sync.SyncPrivacy
import com.path.player.sync.SyncSettingsSnapshot
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsSectionCard
import com.path.player.ui.components.OsStatusPill
import java.io.File
import java.io.IOException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Consolidated surface for the advanced OS 4.0 engines. Each section calls a real runtime; nothing
 * here fabricates a result. Features that need an installed model or a physical device state that
 * truthfully instead of pretending.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun AdvancedEnginesScreen(
    videos: List<LibraryVideo>,
    selectedVideo: LibraryVideo?,
    onSelectVideo: (LibraryVideo) -> Unit,
    transcripts: Map<String, VideoTranscript>,
    onRemoteCommand: (RemoteCommand) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember(selectedVideo) { mutableStateOf(selectedVideo) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Os6PageHeader(
                eyebrow = OsIdentity.EYEBROW_STUDIO,
                title = "موتورهای پیشرفتهٔ OS 4.1",
                subtitle = "تشخیص گوینده، پرسش تصویری، تبدیل ویدیو، همگام‌سازی، افزونه و نگاشت تن — وضعیت واقعی هر یک",
                onBack = onBack
            )
        }
        item {
            OsStatusPill("موتورهای پیشرفتهٔ OS 4.1")
        }
        item { Text("ویدیوی کاری", color = OsPalette.textPrimary) }
        itemsIndexed(videos.take(40), key = { index, video -> video.uri.toString() + "#" + index }) { _, video ->
            OutlinedButton(
                onClick = { selected = video; onSelectVideo(video) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    (if (selected?.uri == video.uri) "◉ " else "○ ") + video.displayName,
                    color = OsPalette.textPrimary
                )
            }
        }

        item { DiarizationCard(context, selected, transcripts) }
        item { VisionQaCard(context, selected) }
        item { TranscodeCard(context, selected) }
        item { SyncCard(context, onRemoteCommand) }
        item { PluginCard(context) }
        item { HdrStatusCard(context, selected) }
        item { EmbeddingStatusCard() }
        item { TranslationEnginesCard() }
    }
}

@Composable
private fun DiarizationCard(
    context: Context,
    video: LibraryVideo?,
    transcripts: Map<String, VideoTranscript>
) {
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    OsSectionCard(
        title = "تفکیک گویندگان (Diarization)",
        subtitle = "MFCC + خوشه‌بندی هویتی روی صدای واقعی؛ برچسب «نامشخص» به‌جای حدس."
    ) {
        Text("بر پایهٔ زیرنویس ذخیره‌شده و پنجره‌های ۱٫۵ ثانیه‌ای صدا.", color = OsPalette.textMuted)
        Text(
            "این خوشه‌بندی آکوستیک است و هویت واقعی گوینده را نمی‌شناسد؛ برچسب‌ها نسبی‌اند و ممکن است با تغییر صدا اشتباه شوند.",
            color = OsPalette.textMuted
        )
        Button(
            onClick = {
                val target = video ?: run { error = "ابتدا یک ویدیو انتخاب کن."; return@Button }
                val transcript = transcripts[target.uri]
                    ?: run { error = "برای این ویدیو زیرنویس/رونوشت ذخیره نشده است."; return@Button }
                running = true; error = null; status = null
                scope.launch {
                    try {
                        val cues = transcript.cues.map { SubtitleCue(it.startMs, it.endMs, it.text) }
                        val result = DiarizationService.analyze(
                            context = context,
                            uri = Uri.parse(target.uri),
                            cues = cues,
                            options = DiarizationOptions()
                        )
                        status = buildString {
                            append("گویندگان شناسایی‌شده: ${result.report.speakerCount}\n")
                            append("بخش‌های نامشخص: ${result.report.unknownSegments}\n")
                            if (result.truncated) append("توجه: تحلیل برای کنترل حافظه محدود شد.\n")
                            append("نمونهٔ نسبت‌دهی دیالوگ‌ها:\n")
                            result.cueSpeakers.take(12).forEachIndexed { index, speaker ->
                                val cue = transcript.cues.getOrNull(index) ?: return@forEachIndexed
                                append("• ${cue.text.take(40)} → ")
                                append(if (speaker < 0) "نامشخص" else "گویندهٔ ${speaker + 1}")
                                append("\n")
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        error = failure.message ?: "تحلیل گویندگان ناموفق بود."
                    } finally {
                        running = false
                    }
                }
            },
            enabled = !running,
            colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
        ) { Text(if (running) "در حال تحلیل…" else "تحلیل گویندگان") }
        status?.let { Text(it, color = OsPalette.success) }
        error?.let { Text(it, color = OsPalette.error) }
    }
}

@Composable
private fun VisionQaCard(context: Context, video: LibraryVideo?) {
    val scope = rememberCoroutineScope()
    var question by remember { mutableStateOf("") }
    var translatePersianQuery by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf<String?>(null) }
    var disclaimer by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    OsSectionCard(
        title = "پرسش تصویری از ویدیو",
        subtitle = "استخراج فریم واقعی + برچسب/متن روی‌دستگاه؛ پاسخ فقط به فریم‌های بررسی‌شده ارجاع می‌دهد."
    ) {
        OutlinedTextField(
            value = question,
            onValueChange = { question = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("پرسش (فارسی یا انگلیسی)") },
            singleLine = true
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Checkbox(
                checked = translatePersianQuery,
                onCheckedChange = { translatePersianQuery = it }
            )
            Text(
                "ترجمهٔ پرسش فارسی برای تطبیق با برچسب‌های انگلیسی (مدل جداگانه در اولین استفاده از Google دانلود می‌شود؛ فقط روی Wi-Fi. متن پرسش ارسال نمی‌شود.)",
                color = OsPalette.textMuted,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
        }
        Button(
            onClick = {
                val target = video ?: run { error = "ابتدا یک ویدیو انتخاب کن."; return@Button }
                if (question.isBlank()) { error = "پرسش را بنویس."; return@Button }
                running = true; error = null; answer = null; disclaimer = null
                scope.launch {
                    try {
                        val uri = Uri.parse(target.uri)
                        val duration = withContext(Dispatchers.IO) { FrameSampler.durationMs(context, uri) }
                        val timestamps = FrameSampler.evenTimestamps(duration, 6)
                        if (timestamps.isEmpty()) { error = "مدت ویدیو قابل خواندن نبود."; return@launch }
                        val result = OnDeviceVisionQa.answer(
                            context = context,
                            source = uri,
                            question = question,
                            timestampsMs = timestamps,
                            allowPersianQueryTranslation = translatePersianQuery
                        )
                        answer = result.answerText
                        disclaimer = result.disclaimer
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        error = failure.message ?: "تحلیل تصویری ناموفق بود."
                    } finally {
                        running = false
                    }
                }
            },
            enabled = !running,
            colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
        ) { Text(if (running) "در حال بررسی فریم‌ها…" else "پرسش از تصویر") }
        answer?.let { Text(it, color = OsPalette.textPrimary) }
        disclaimer?.let { Text(it, color = OsPalette.textMuted) }
        error?.let { Text(it, color = OsPalette.error) }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TranscodeCard(context: Context, video: LibraryVideo?) {
    val scope = rememberCoroutineScope()
    var presetIndex by remember { mutableStateOf(0) }
    var running by remember { mutableStateOf(false) }
    var choosingOutput by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var result by remember { mutableStateOf<String?>(null) }
    var warnings by remember { mutableStateOf<List<String>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var activeJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var capability by remember { mutableStateOf<TranscodeCapability?>(null) }
    LaunchedEffect(Unit) {
        capability = withContext(Dispatchers.IO) { TranscodeCapabilities.probe() }
    }
    val presets = listOf(
        "H.264 • 720p" to (TranscodeVideoCodec.H264 to 1280),
        "H.264 • 1080p" to (TranscodeVideoCodec.H264 to 1920),
        "HEVC • حفظ رزولوشن" to (TranscodeVideoCodec.HEVC to null)
    )
    var pendingVideo by remember { mutableStateOf<LibraryVideo?>(null) }
    var pendingRequest by remember { mutableStateOf<TranscodeRequest?>(null) }
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { outputUri ->
        choosingOutput = false
        val target = pendingVideo
        val request = pendingRequest
        pendingVideo = null
        pendingRequest = null
        if (outputUri == null || target == null || request == null) {
            running = false
            if (outputUri == null) error = "ذخیرهٔ خروجی لغو شد."
            return@rememberLauncherForActivityResult
        }
        running = true
        progress = 0f
        activeJob = scope.launch {
            var temp: File? = null
            var partialOutput: Uri? = null
            try {
                val tempFile = File(context.cacheDir, "transcode-${System.currentTimeMillis()}.mp4")
                temp = tempFile
                CacheLeaseRegistry.acquire(tempFile)
                val transcoded = VideoTranscoder.transcode(
                    context = context,
                    source = Uri.parse(target.uri),
                    request = request,
                    output = tempFile,
                    capability = capability ?: error("بررسی رمزگذار دستگاه هنوز تمام نشده است."),
                    onProgress = { progress = it }
                )
                partialOutput = outputUri
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(outputUri)?.use { out ->
                        tempFile.inputStream().use { it.copyTo(out) }
                    } ?: throw IllegalStateException("نوشتن فایل خروجی ممکن نشد.")
                }
                partialOutput = null
                result = "خروجی ساخته شد: ${transcoded.width}×${transcoded.height}، " +
                    "${transcoded.sizeBytes / 1024 / 1024} مگابایت، کدک ${transcoded.videoMime}، " +
                    "نرخ بیت درخواستی ${transcoded.requestedVideoBitrateKbps} کیلوبیت/ثانیه"
                warnings = transcoded.warnings
            } catch (cancelled: CancellationException) {
                error = "تبدیل ویدیو لغو شد."
                throw cancelled
            } catch (failure: Exception) {
                error = failure.message ?: "تبدیل ویدیو ناموفق بود."
            } finally {
                partialOutput?.let { uri ->
                    withContext(NonCancellable + Dispatchers.IO) {
                        runCatching { context.contentResolver.delete(uri, null, null) }
                    }
                }
                temp?.let { file ->
                    CacheLeaseRegistry.release(file)
                    withContext(NonCancellable + Dispatchers.IO) { file.delete() }
                }
                running = false
                activeJob = null
            }
        }
    }
    OsSectionCard(
        title = "تبدیل و فشرده‌سازی ویدیو",
        subtitle = "رمزگشایی و رمزگذاری واقعی با Media3 Transformer (نه فقط remux)."
    ) {
        presets.forEachIndexed { index, (label, _) ->
            OutlinedButton(
                onClick = { presetIndex = index },
                modifier = Modifier.fillMaxWidth()
            ) { Text((if (presetIndex == index) "◉ " else "○ ") + label, color = OsPalette.textPrimary) }
        }
        Button(
            onClick = {
                if (running || choosingOutput || activeJob?.isActive == true) return@Button
                val target = video ?: run { error = "ابتدا یک ویدیو انتخاب کن."; return@Button }
                val activeCapability = capability ?: run {
                    error = "بررسی رمزگذار دستگاه هنوز تمام نشده است."
                    return@Button
                }
                val (codec, longEdge) = presets[presetIndex].second
                scope.launch {
                    val meta = withContext(Dispatchers.IO) {
                        readMetadata(context, Uri.parse(target.uri))
                    }
                    if (meta == null) {
                        error = "فرادادهٔ ویدیو قابل خواندن نبود."
                        return@launch
                    }
                    val request = runCatching {
                        TranscodeRequest(
                            sourceDurationMs = meta.durationMs,
                            sourceWidth = meta.width,
                            sourceHeight = meta.height,
                            videoCodec = codec,
                            targetLongEdge = longEdge
                        )
                    }.getOrElse {
                        error = it.message
                        return@launch
                    }
                    if (!activeCapability.isSupported(request)) {
                        error = "این دستگاه رمزگذار ${codec.label} را ارائه نمی‌دهد."
                        return@launch
                    }
                    pendingVideo = target
                    pendingRequest = request
                    choosingOutput = true
                    progress = 0f
                    result = null
                    warnings = emptyList()
                    error = null
                    runCatching {
                        createDocument.launch("${target.displayName.substringBeforeLast('.')}-${codec.extension}.mp4")
                    }.onFailure {
                        choosingOutput = false
                        pendingVideo = null
                        pendingRequest = null
                        error = it.message ?: "انتخاب مقصد خروجی ممکن نشد."
                    }
                }
            },
            enabled = !running && !choosingOutput,
            colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
        ) {
            Text(
                when {
                    running -> "در حال تبدیل… ${(progress * 100).toInt()}٪"
                    choosingOutput -> "در حال انتخاب مقصد…"
                    else -> "شروع تبدیل"
                }
            )
        }
        if (running) {
            OutlinedButton(
                onClick = {
                    activeJob?.cancel()
                    activeJob = null
                    pendingVideo = null
                    pendingRequest = null
                    running = false
                    progress = 0f
                    error = "تبدیل ویدیو لغو شد."
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("لغو تبدیل", color = OsPalette.textPrimary) }
        }
        Text(
            "رمزگذارهای این دستگاه: ${capability?.videoCodecs?.joinToString { it.label } ?: "در حال بررسی…"}",
            color = OsPalette.textMuted
        )
        result?.let { Text(it, color = OsPalette.success) }
        warnings.forEach { Text(it, color = OsPalette.textMuted) }
        error?.let { Text(it, color = OsPalette.error) }
    }
}

@Composable
private fun SyncCard(context: Context, onRemoteCommand: (RemoteCommand) -> Unit) {
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf<LocalSyncHost?>(null) }
    var discovery by remember { mutableStateOf<SyncDiscovery?>(null) }
    var secret by remember { mutableStateOf<PairingSecret?>(null) }
    var port by remember { mutableStateOf(0) }
    var lastCommand by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    var joinAddress by remember { mutableStateOf("") }
    var joinPort by remember { mutableStateOf("") }
    var joinSecret by remember { mutableStateOf("") }
    var client by remember { mutableStateOf<LocalSyncClient?>(null) }
    var joinStatus by remember { mutableStateOf<String?>(null) }

    val currentHost by rememberUpdatedState(host)
    val currentDiscovery by rememberUpdatedState(discovery)
    val currentClient by rememberUpdatedState(client)
    // The pairing key (and its confirmation code) is a real secret: block screenshots, screen
    // recording and casting for exactly as long as it is on screen.
    OsSecureWindow(
        enabled = OsWindowPrivacy.shouldSecure(
            vaultSurfaceVisible = false,
            pairingSecretVisible = SyncPrivacy.secretVisible(secret != null, joinSecret),
            vaultMediaActive = false
        )
    )

    DisposableEffect(Unit) {
        onDispose {
            runCatching { currentClient?.close() }
            runCatching { currentDiscovery?.close() }
            runCatching { currentHost?.close() }
        }
    }

    OsSectionCard(
        title = "همگام‌سازی و کنترل دستگاه دوم",
        subtitle = "جفت‌سازی با کلید مشترک، کانال AES-256-GCM و فرمان‌های محدود در شبکهٔ محلی."
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
            Button(
                onClick = {
                    val newSecret = PairingSecret.generate()
                    val deviceId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
                        ?: "os-device"
                    val newHost = LocalSyncHost(
                        secret = newSecret,
                        deviceId = deviceId,
                        deviceName = "OS Player",
                        initialState = {
                            SyncSettingsSnapshot(
                                version = System.currentTimeMillis(),
                                updatedAtMs = System.currentTimeMillis(),
                                payload = "{}"
                            )
                        },
                        onCommand = {
                            scope.launch { lastCommand = it.type.label() }
                            onRemoteCommand(it)
                        },
                        onState = { }
                    )
                    var newDiscovery: SyncDiscovery? = null
                    try {
                        port = newHost.start()
                        host = newHost
                        secret = newSecret
                        newDiscovery = SyncDiscovery(context, serviceResolved = {})
                        newDiscovery.register(port, "OS Player")
                        discovery = newDiscovery
                    } catch (failure: Exception) {
                        error = failure.message ?: "راه‌اندازی میزبان ناموفق بود."
                        runCatching { newDiscovery?.close() }
                        newHost.close()
                        host = null
                        secret = null
                        port = 0
                    }
                },
                enabled = host == null,
                colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
            ) { Text("شروع میزبان") }
            OutlinedButton(
                onClick = {
                    host?.close(); host = null
                    discovery?.close(); discovery = null
                    secret = null; port = 0
                },
                enabled = host != null
            ) { Text("توقف", color = OsPalette.textPrimary) }
        }
        if (host != null) {
            Text("پورت: $port", color = OsPalette.textPrimary)
            secret?.let {
                Text("کد تأیید جفت‌سازی: ${it.displayCode()}", color = OsPalette.success)
                Text("کلید جفت‌سازی (فقط برای دستگاه دوم):", color = OsPalette.textMuted)
                Text(it.exportBase64(), color = OsPalette.textPrimary)
            }
            lastCommand?.let { Text("آخرین فرمان دریافتی: $it", color = OsPalette.textMuted) }
        }

        Text("اتصال به میزبان", color = OsPalette.textPrimary)
        OutlinedTextField(joinAddress, { joinAddress = it }, label = { Text("نشانی میزبان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(joinPort, { joinPort = it }, label = { Text("پورت") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(joinSecret, { joinSecret = it }, label = { Text("کلید جفت‌سازی") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
            Button(
                onClick = {
                    scope.launch {
                        var newClient: LocalSyncClient? = null
                        try {
                            val parsedSecret = PairingSecret.importBase64(joinSecret.trim())
                            val connecting = LocalSyncClient(
                                secret = parsedSecret,
                                deviceId = "os-remote-${System.currentTimeMillis()}",
                                deviceName = "OS Remote",
                                hostAddress = joinAddress.trim(),
                                port = joinPort.trim().toInt()
                            )
                            newClient = connecting
                            withContext(Dispatchers.IO) { connecting.connect() }
                            // Leaving the screen cancels this scope; do not publish a
                            // connected client after disposal or its socket would leak.
                            coroutineContext.ensureActive()
                            client = connecting
                            // The parsed key lives inside the established channel; drop the copy
                            // held in the text field so the secret is no longer on screen.
                            joinSecret = ""
                            joinStatus = "متصل شد"
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            joinStatus = failure.message ?: "اتصال ناموفق بود."
                        } finally {
                            val pending = newClient
                            if (pending != null && client !== pending) {
                                runCatching { pending.close() }
                            }
                        }
                    }
                },
                enabled = client == null,
                colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
            ) { Text("اتصال") }
            OutlinedButton(onClick = { client?.close(); client = null; joinStatus = null }) {
                Text("قطع", color = OsPalette.textPrimary)
            }
        }
        joinStatus?.let { Text(it, color = OsPalette.textMuted) }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                RemoteCommandType.PLAY to "پخش",
                RemoteCommandType.PAUSE to "توقف",
                RemoteCommandType.SEEK_TO to "جلو",
                RemoteCommandType.NEXT to "بعدی"
            ).forEach { (type, label) ->
                OutlinedButton(
                    onClick = {
                        val active = client ?: return@OutlinedButton
                        val value = if (type == RemoteCommandType.SEEK_TO) 30_000.0 else null
                        scope.launch(Dispatchers.IO) {
                            runCatching { active.sendCommand(RemoteCommand(type, value)) }
                        }
                    },
                    enabled = client != null
                ) { Text(label, color = OsPalette.textPrimary) }
            }
        }
        error?.let { Text(it, color = OsPalette.error) }
    }
}

@Composable
private fun PluginCard(context: Context) {
    val scope = rememberCoroutineScope()
    val preferences = remember { context.getSharedPreferences("os_plugins", Context.MODE_PRIVATE) }
    var trustedKeys by remember {
        mutableStateOf(preferences.getString("trusted_keys", "").orEmpty().split(',').filter { it.isNotBlank() }.toSet())
    }
    var keyInput by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    val registry = remember(trustedKeys) {
        PluginRegistry(File(context.filesDir, "os_plugins/registry.json"), trustedKeys)
    }
    var plugins by remember(registry) { mutableStateOf(emptyList<InstalledPlugin>()) }
    var loadError by remember(registry) { mutableStateOf<String?>(null) }
    var registryUnreadable by remember(registry) { mutableStateOf(false) }
    fun refresh() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                Triple(registry.installed(), registry.loadError(), registry.isRegistryUnreadable())
            }
            plugins = loaded.first
            loadError = loaded.second
            registryUnreadable = loaded.third
        }
    }
    LaunchedEffect(registry) { refresh() }

    val openDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw IOException("بستهٔ افزونه باز نشد.")
                    val bundle = input.use { PluginBundleReader.read(it) }
                    if (bundle.isBlank()) throw IOException("بستهٔ افزونه خالی است.")
                    val json = JSONObject(bundle)
                    registry.install(
                        manifestBytes = json.getString("manifest").toByteArray(),
                        signatureBase64 = json.getString("signature"),
                        publicKeyBase64 = json.getString("publicKey")
                    )
                    "افزونه نصب شد؛ برای اجرا باید فعال شود."
                }
            }
            result.onSuccess { text ->
                message = text
                refresh()
            }.onFailure { failure ->
                message = failure.message ?: "نصب افزونه ناموفق بود."
            }
        }
    }

    OsSectionCard(
        title = "افزونه‌ها (Plugin System)",
        subtitle = "مانیفست نسخه‌دار، مجوز محدود، امضای ECDSA و اجرای قاعدهٔ محدود بدون کد دلخواه درون‌فرایندی."
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                label = { Text("کلید عمومی مورد اعتماد (Base64)") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Button(onClick = {
                val key = keyInput.trim()
                if (key.isNotBlank()) {
                    val updated = trustedKeys + key
                    trustedKeys = updated
                    preferences.edit().putString("trusted_keys", updated.joinToString(",")).apply()
                    keyInput = ""
                    message = "کلید به فهرست اعتماد افزوده شد."
                }
            }, colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)) {
                Text("افزودن")
            }
        }
        Button(onClick = { openDocument.launch(arrayOf("application/json", "*/*")) }) {
            Text("نصب بستهٔ امضاشده (.json)", color = OsPalette.onAccent)
        }
        Text("افزونه‌های نصب‌شده: ${plugins.size}", color = OsPalette.textPrimary)
        plugins.forEach { plugin ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${plugin.manifest.name} (${plugin.manifest.version})",
                    color = OsPalette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            registry.setEnabled(plugin.manifest.id, !plugin.isEnabled)
                        }
                        refresh()
                    }
                }) { Text(if (plugin.isEnabled) "غیرفعال" else "فعال", color = OsPalette.textPrimary) }
                OutlinedButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { registry.remove(plugin.manifest.id) }
                        refresh()
                    }
                }) {
                    Text("حذف", color = OsPalette.error)
                }
            }
        }
        message?.let { Text(it, color = OsPalette.textMuted) }
        loadError?.let { Text("فهرست افزونه‌ها خوانده نشد: $it", color = OsPalette.error) }
        if (registryUnreadable) {
            OutlinedButton(onClick = {
                scope.launch {
                    val backup = withContext(Dispatchers.IO) { registry.recoverCorruptRegistry() }
                    message = if (backup != null) {
                        "فایل خراب به ${backup.name} منتقل شد؛ از آن نسخه می‌توانی بازیابی کنی."
                    } else {
                        "انتقال فایل خراب ناموفق بود؛ هیچ داده‌ای حذف نشد."
                    }
                    refresh()
                }
            }) { Text("پشتیبان‌گیری از فایل خراب و شروع دوباره", color = OsPalette.textPrimary) }
        }
        Text(
            "اجرای افزونه فقط به قواعد جایگزینی محدود است؛ کد دلخواه اجرا نمی‌شود " +
                "(${PluginSandbox.MAX_INPUT_CHARS} نویسه سقف ورودی). " +
                "در این نسخه قواعد به‌طور خودکار روی زیرنویس پخش اعمال نمی‌شوند.",
            color = OsPalette.textMuted
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun HdrStatusCard(context: Context, video: LibraryVideo?) {
    val scope = rememberCoroutineScope()
    var decision by remember(video) { mutableStateOf<String?>(null) }
    OsSectionCard(
        title = "نگاشت تن HDR",
        subtitle = "تصمیم واقعی بر پایهٔ HDR بودن منبع و توان نمایشگر؛ بدون ادعای پشتیبانی عمومی."
    ) {
        Button(onClick = {
            val target = video ?: run { decision = "ابتدا یک ویدیو انتخاب کن."; return@Button }
            val uri = Uri.parse(target.uri)
            scope.launch {
                val (isHdr, displayHdr) = withContext(Dispatchers.IO) {
                    val sourceHdr = runCatching { VideoTranscoder.isHdrSource(context, uri) }
                        .getOrDefault(false)
                    val displaySupportsHdr = runCatching {
                        val manager = context.getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager
                        val display = manager?.getDisplay(android.view.Display.DEFAULT_DISPLAY)
                        display?.hdrCapabilities?.supportedHdrTypes?.isNotEmpty() == true
                    }.getOrDefault(false)
                    sourceHdr to displaySupportsHdr
                }
                val result = HdrToneMappingPolicy.decide(
                    sourceIsHdr = isHdr,
                    displayHdrSupported = displayHdr,
                    apiLevel = android.os.Build.VERSION.SDK_INT,
                    codecToneMapSupported = false
                )
                decision = "${result.strategy.label}\n${result.reason}"
            }
        }, colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)) {
            Text("بررسی وضعیت HDR")
        }
        decision?.let { Text(it, color = OsPalette.textPrimary) }
    }
}

@Composable
private fun EmbeddingStatusCard() {
    OsSectionCard(
        title = "جست‌وجوی معنایی برداری",
        subtitle = "موتور ONNX واقعی و آزمون‌شده است، اما در این نسخه به جست‌وجوی زنده متصل نیست."
    ) {
        Text(
            "مدل embedding و فایل واژگان همراه برنامه نیستند و مسیر نصب/اتصال درون‌برنامه‌ای ندارند؛ " +
                "بنابراین حالت برداری در این ساخت اجرا نمی‌شود. جست‌وجوی زنده فقط واژگانی (BM25) با برچسب صریح است؛ " +
                "هیچ نتیجهٔ «معنایی» جعلی نمایش داده نمی‌شود.",
            color = OsPalette.textMuted
        )
    }
}

@Composable
private fun TranslationEnginesCard() {
    OsSectionCard(
        title = "موتورهای ترجمه",
        subtitle = "وضعیت واقعی موتور فعال و نامزدهای بررسی‌شده؛ هیچ موتور نصب‌نشده‌ای فعال نشان داده نمی‌شود."
    ) {
        TranslationEngineCatalog.all.forEach { spec ->
            val label = when (spec.availability) {
                TranslationEngineAvailability.READY -> "فعال"
                TranslationEngineAvailability.OPTIONAL_DOWNLOAD_NOT_INTEGRATED -> "نامزد؛ نصب و اتصال ندارد"
                TranslationEngineAvailability.LICENSE_BLOCKED -> "مسدود؛ مجوز غیرتجاری"
                TranslationEngineAvailability.UNVERIFIED -> "تأییدنشده"
            }
            Text(
                "${spec.displayName}: $label",
                color = if (spec.availability == TranslationEngineAvailability.READY) {
                    OsPalette.success
                } else {
                    OsPalette.warning
                }
            )
            spec.license?.let { Text("مجوز: $it", color = OsPalette.textMuted) }
            Text(spec.notes, color = OsPalette.textMuted)
        }
    }
}

private fun RemoteCommandType.label(): String = when (this) {
    RemoteCommandType.PLAY -> "پخش"
    RemoteCommandType.PAUSE -> "توقف"
    RemoteCommandType.SEEK_TO -> "جابه‌جایی"
    RemoteCommandType.SET_VOLUME -> "صدا"
    RemoteCommandType.SET_SPEED -> "سرعت"
    RemoteCommandType.NEXT -> "بعدی"
    RemoteCommandType.PREVIOUS -> "قبلی"
    RemoteCommandType.STOP -> "پایان"
}

private data class MediaMeta(val durationMs: Long, val width: Int, val height: Int)

private fun readMetadata(context: Context, uri: Uri): MediaMeta? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: return null
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
        if (duration <= 0L || width <= 0 || height <= 0) null else MediaMeta(duration, width, height)
    } catch (error: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}
