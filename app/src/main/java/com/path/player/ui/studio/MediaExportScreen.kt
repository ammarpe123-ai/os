package com.path.player.ui.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.path.player.core.io.CacheLeaseRegistry
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpacing
import com.path.player.library.LibraryVideo
import com.path.player.services.MediaExportProbe
import com.path.player.services.MediaExportSourceInfo
import com.path.player.services.MediaTrimExporter
import com.path.player.studio.MediaExportMode
import com.path.player.studio.MediaExportPlanner
import com.path.player.studio.MediaExportRequest
import com.path.player.studio.formatTimestamp
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsInlineTone
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsStatusPill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Real lossless trim and audio export. The source is remuxed with MediaExtractor/MediaMuxer;
 * nothing is re-encoded and no conversion is promised when the codecs do not fit MP4.
 */
@Composable
internal fun MediaExportScreen(
    videos: List<LibraryVideo>,
    onPlay: (LibraryVideo) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(videos.firstOrNull()) }
    var info by remember { mutableStateOf<MediaExportSourceInfo?>(null) }
    var probeError by remember { mutableStateOf<String?>(null) }
    var startMs by remember { mutableLongStateOf(0L) }
    var endMs by remember { mutableLongStateOf(0L) }
    var mode by remember { mutableStateOf(MediaExportMode.VIDEO_AND_AUDIO) }
    var exporting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<MediaTrimExporter.ExportResult?>(null) }
    DisposableEffect(result?.file) {
        val leased = result?.file
        onDispose { leased?.let(CacheLeaseRegistry::release) }
    }
    var pendingSave by remember { mutableStateOf<File?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    val videoKey = selected?.uri
    LaunchedEffect(videoKey) {
        info = null
        probeError = null
        result = null
        error = null
        notice = null
        startMs = 0L
        endMs = 0L
        val video = selected ?: return@LaunchedEffect
        runCatching {
            withContext(Dispatchers.IO) { MediaExportProbe.probe(context, video.uri.toUri()) }
        }.onSuccess { source ->
            info = source
            endMs = source.durationMs
            mode = when {
                !source.hasVideo && source.hasAudio -> MediaExportMode.AUDIO_ONLY
                source.hasVideo -> MediaExportMode.VIDEO_AND_AUDIO
                else -> MediaExportMode.VIDEO_AND_AUDIO
            }
        }.onFailure { failure ->
            probeError = failure.message ?: "خواندن اطلاعات ویدیو ناموفق بود."
        }
    }

    fun saveTo(uri: Uri?) {
        val file = pendingSave
        pendingSave = null
        if (uri == null || file == null) return
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
                        file.inputStream().use { input -> input.copyTo(output) }
                    } ?: throw IllegalStateException("فایل مقصد باز نشد.")
                }
                notice = "خروجی در دستگاه ذخیره شد."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = failure.message ?: "ذخیرهٔ خروجی ناموفق بود."
            }
        }
    }

    val videoSave = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { saveTo(it) }
    val audioSave = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mp4")) { saveTo(it) }

    val sourceInfo = info
    val plan = sourceInfo?.let { source ->
        runCatching {
            MediaExportPlanner.plan(MediaExportRequest(source.durationMs, startMs, endMs, mode))
        }.getOrNull()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding,
            end = OsDimens.screenPadding,
            top = 8.dp,
            bottom = 110.dp
        ),
        verticalArrangement = Arrangement.spacedBy(OsSpacing.md)
    ) {
        item {
            Os6PageHeader(
                eyebrow = OsIdentity.EYEBROW_STUDIO,
                title = "برش و خروجی رسانه",
                subtitle = "برش بدون کدگذاری مجدد و استخراج صدا با موتور واقعی دستگاه",
                onBack = onBack
            )
        }
        item {
            StudioCard {
                Text("انتخاب ویدیو", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                VideoSelector(
                    videos = videos,
                    selected = selected,
                    onSelect = { selected = it }
                )
            }
        }
        if (videos.isEmpty()) {
            item { StudioEmpty("برای برش، ابتدا ویدیویی در کتابخانه اسکن کن.") }
        } else if (probeError != null) {
            item { StudioEmpty(probeError ?: "اطلاعات ویدیو در دسترس نیست.", tone = OsInlineTone.ERROR) }
        } else if (sourceInfo == null) {
            item { StudioEmpty("در حال خواندن ترک‌های واقعی فایل…", tone = OsInlineTone.LOADING) }
        } else {
            item {
                StudioCard {
                    Text("مشخصات منبع", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "مدت: ${OsBidiText.isolateLtr(formatTimestamp(sourceInfo.durationMs))}",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "ویدیو: ${sourceInfo.videoMime ?: "ندارد"} • صدا: ${sourceInfo.audioMime ?: "ندارد"}",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!sourceInfo.hasAudio) {
                        Text(
                            "این فایل مسیر صوتی ندارد؛ استخراج صدا غیرفعال است.",
                            color = OsPalette.warning,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
            item { OsSectionHeader("بازهٔ برش", eyebrow = "زمان") }
            item {
                StudioCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "شروع: ${OsBidiText.isolateLtr(formatTimestamp(startMs))}",
                            color = OsPalette.accent,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "پایان: ${OsBidiText.isolateLtr(formatTimestamp(endMs))}",
                            color = OsPalette.accent,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Slider(
                        value = startMs.toFloat(),
                        onValueChange = { value ->
                            val candidate = value.toLong().coerceIn(0L, endMs)
                            startMs = candidate
                        },
                        valueRange = 0f..sourceInfo.durationMs.coerceAtLeast(1L).toFloat()
                    )
                    Slider(
                        value = endMs.toFloat(),
                        onValueChange = { value ->
                            val candidate = value.toLong().coerceIn(startMs, sourceInfo.durationMs)
                            endMs = candidate
                        },
                        valueRange = 0f..sourceInfo.durationMs.coerceAtLeast(1L).toFloat()
                    )
                    Text(
                        "مدت خروجی: ${OsBidiText.isolateLtr(formatTimestamp(plan?.durationMs ?: 0L))}",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "برش بدون کدگذاری مجدد است. شروع ویدیو به کلیدفریم قبلی می‌چسبد؛ " +
                            "اگر کدک منبع در ظرف MP4 جا نشود، خروجی ساخته نمی‌شود و خطای روشن می‌گیری.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            item { OsSectionHeader("نوع خروجی", eyebrow = "حالت") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                    OutlinedButton(
                        onClick = { mode = MediaExportMode.VIDEO_AND_AUDIO },
                        enabled = sourceInfo.hasVideo
                    ) {
                        Text(
                            "ویدیو + صدا",
                            color = if (mode == MediaExportMode.VIDEO_AND_AUDIO) OsPalette.accent else OsPalette.textMuted
                        )
                    }
                    OutlinedButton(
                        onClick = { mode = MediaExportMode.AUDIO_ONLY },
                        enabled = sourceInfo.hasAudio
                    ) {
                        Text(
                            "فقط صدا",
                            color = if (mode == MediaExportMode.AUDIO_ONLY) OsPalette.accent else OsPalette.textMuted
                        )
                    }
                }
            }
            item {
                Button(
                    onClick = {
                        val activePlan = plan ?: return@Button
                        val video = selected ?: return@Button
                        error = null
                        notice = null
                        exporting = true
                        scope.launch {
                            var output: File? = null
                            try {
                                val extension = if (activePlan.isAudioOnly) "m4a" else "mp4"
                                val target = File(context.cacheDir, "os-export-${System.currentTimeMillis()}.$extension")
                                output = target
                                CacheLeaseRegistry.acquire(target)
                                val exported = withContext(Dispatchers.IO) {
                                    MediaTrimExporter.export(context, video.uri.toUri(), activePlan, target)
                                }
                                result = exported
                                mode = activePlan.mode
                            } catch (cancelled: CancellationException) {
                                output?.let { file ->
                                    CacheLeaseRegistry.release(file)
                                    file.delete()
                                }
                                throw cancelled
                            } catch (failure: Exception) {
                                output?.let { file ->
                                    CacheLeaseRegistry.release(file)
                                    file.delete()
                                }
                                error = failure.message ?: "برش ناموفق بود."
                            } finally {
                                exporting = false
                            }
                        }
                    },
                    enabled = plan != null && !exporting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (exporting) "در حال برش…" else "برش و ساخت فایل خروجی")
                }
            }
            error?.let { message ->
                item {
                    Text(message, color = OsPalette.error, style = MaterialTheme.typography.bodySmall)
                }
            }
            notice?.let { message ->
                item { Text(message, color = OsPalette.success, style = MaterialTheme.typography.bodySmall) }
            }
            result?.let { exported ->
                item {
                    StudioCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                            OsStatusPill("خروجی آماده")
                            OsStatusPill(if (exported.hasAudio) "با صدا" else "بدون صدا")
                        }
                        Text(
                            exported.file.name,
                            color = OsPalette.textPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "حجم: ${OsNumbers.size(exported.file.length())} • " +
                                "مدت: ${OsBidiText.isolateLtr(formatTimestamp(exported.durationMs))} • " +
                                "شروع واقعی: ${OsBidiText.isolateLtr(formatTimestamp(exported.startSnappedMs))}",
                            color = OsPalette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (exported.startSnappedMs + 500L < startMs) {
                            Text(
                                "شروع ویدیو ${OsNumbers.count((startMs - exported.startSnappedMs) / 1000)} ثانیه " +
                                    "زودتر از نقطهٔ انتخابی است، چون برش باید از کلیدفریم شروع شود.",
                                color = OsPalette.warning,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                            OutlinedButton(
                                onClick = {
                                    onPlay(
                                        LibraryVideo(
                                            uri = Uri.fromFile(exported.file).toString(),
                                            displayName = exported.file.name,
                                            sizeBytes = exported.file.length(),
                                            lastModified = exported.file.lastModified()
                                        )
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("پخش خروجی") }
                            OutlinedButton(
                                onClick = {
                                    pendingSave = exported.file
                                    val suggested = exported.file.name
                                    if (exported.file.extension.equals("m4a", ignoreCase = true)) {
                                        audioSave.launch(suggested)
                                    } else {
                                        videoSave.launch(suggested)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("ذخیره در دستگاه") }
                        }
                        OutlinedButton(
                            onClick = {
                                exported.file.delete()
                                result = null
                                notice = "فایل موقت حذف شد."
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("حذف فایل موقت") }
                    }
                }
            }
        }
        item {
            Text(
                "خروجی در حافظهٔ موقت برنامه ساخته می‌شود و تا وقتی خودت ذخیره نکنی جایی منتشر نمی‌شود. " +
                    "این ابزار ویدیو را دوباره کدگذاری نمی‌کند؛ تبدیل کدک در این نسخه ادعا نمی‌شود.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
