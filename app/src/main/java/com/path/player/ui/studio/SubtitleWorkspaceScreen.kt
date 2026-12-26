package com.path.player.ui.studio

import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpacing
import com.path.player.library.LibraryVideo
import com.path.player.services.OsSubtitleTranslationPanel
import com.path.player.studio.StudioStore
import com.path.player.studio.SubtitleStudioEditor
import com.path.player.studio.VideoTranscript
import com.path.player.subtitles.AttachedSubtitle
import com.path.player.subtitles.SubtitleAttachmentStore
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.SubtitleFormat
import com.path.player.subtitles.toUri
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsFilterChip
import com.path.player.ui.components.OsStatusPill
import com.path.player.ui.os6.SubtitleWorkspaceSnapshot
import com.path.player.ui.os6.SubtitleWorkspaceTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * One read of the attachment store for the selected media: the current attachment plus how many
 * revisions are retained. Loaded off the main thread.
 */
private data class AttachmentSnapshot(
    val attached: AttachedSubtitle?,
    val revisionCount: Int
)

/**
 * The single subtitle workspace: source, translation, quality and export.
 *
 * Each section embeds the existing surface instead of reimplementing it. Translation is
 * [OsSubtitleTranslationPanel], quality is [SubtitleQualityScreen], export is
 * [SubtitleExportPanel] and source is [SubtitleStudioScreen]. The workspace only decides
 * which surface is visible and records attachment revisions so a quality repair is undoable.
 */
@Composable
internal fun SubtitleWorkspaceScreen(
    videos: List<LibraryVideo>,
    selectedVideo: LibraryVideo?,
    onSelectVideo: (LibraryVideo) -> Unit,
    transcripts: Map<String, VideoTranscript>,
    store: StudioStore,
    onChanged: () -> Unit,
    onJumpTo: (LibraryVideo, Long) -> Unit,
    onAttachSubtitle: suspend (mediaUri: String, fileName: String, bytes: ByteArray) -> Result<Unit>,
    onBack: () -> Unit,
    initialTab: SubtitleWorkspaceTab = SubtitleWorkspaceTab.SOURCE
) {
    val context = LocalContext.current
    val attachmentStore = remember(context) { SubtitleAttachmentStore.create(context) }
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var revisionVersion by remember { mutableIntStateOf(0) }
    val mediaUri = selectedVideo?.uri
    val transcript = mediaUri?.let { transcripts[it] }
    // The attachment index and its revision list both live on disk. Load them off the main thread
    // so opening the workspace never blocks the first frame on file IO.
    val attachments by produceState<AttachmentSnapshot?>(null, mediaUri, revisionVersion) {
        value = withContext(Dispatchers.IO) {
            val uri = mediaUri ?: return@withContext AttachmentSnapshot(null, 0)
            AttachmentSnapshot(attachmentStore.load(uri), attachmentStore.versions(uri).size)
        }
    }
    val attached = attachments?.attached
    val revisionCount = attachments?.revisionCount ?: 0
    var attachedCues by remember(mediaUri) { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    LaunchedEffect(attached?.file?.absolutePath, attached?.updatedAtMs) {
        attachedCues = withContext(Dispatchers.IO) {
            attached?.let(::parseAttachedCues).orEmpty()
        }
    }
    val workingCues = remember(transcript, attachedCues) {
        transcript?.toSubtitleCues()?.takeIf { it.isNotEmpty() } ?: attachedCues
    }
    val snapshot = SubtitleWorkspaceSnapshot(
        mediaUri = mediaUri,
        cueCount = workingCues.size,
        transcriptAvailable = transcript != null,
        attachedFileName = attached?.displayName,
        attachmentTimingShifted = (attached?.appliedOffsetMs ?: 0) != 0,
        revisionCount = revisionCount
    )
    val qualityUri = mediaUri?.takeIf { transcripts.containsKey(it) }
        ?: transcripts.keys.firstOrNull()

    fun refreshAttachments() {
        revisionVersion++
        onChanged()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Os6PageHeader(
            eyebrow = OsIdentity.EYEBROW_STUDIO,
            title = "کارگاه زیرنویس",
            subtitle = "منبع، ترجمه، کیفیت و خروجی در یک جریان؛ زمان‌بندی فقط با انتخاب تو تغییر می‌کند.",
            onBack = onBack,
            actions = {
                OsStatusPill(
                    text = snapshot.statusText,
                    positive = snapshot.hasSource
                )
            }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = OsDimens.screenPadding, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SubtitleWorkspaceTab.entries.forEach { section ->
                OsFilterChip(
                    text = section.label,
                    selected = tab == section,
                    onClick = { tab = section }
                )
            }
        }
        Text(
            snapshot.tabHint(tab),
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = OsDimens.screenPadding)
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                SubtitleWorkspaceTab.SOURCE -> SubtitleStudioScreen(
                    videos = videos,
                    selectedVideo = selectedVideo,
                    onSelectVideo = onSelectVideo,
                    store = store,
                    onChanged = { refreshAttachments() },
                    onJumpTo = onJumpTo,
                    onAttachSubtitle = { uri, fileName, bytes ->
                        onAttachSubtitle(uri, fileName, bytes).also { result ->
                            if (result.isSuccess) refreshAttachments()
                        }
                    },
                    onBack = onBack,
                    embedded = true,
                    showExportCard = false
                )
                SubtitleWorkspaceTab.TRANSLATION -> SubtitleWorkspaceTranslationTab(
                    video = selectedVideo,
                    transcript = transcript,
                    attached = attached,
                    snapshot = snapshot,
                    onAttachSubtitle = onAttachSubtitle,
                    onAttached = { refreshAttachments() }
                )
                SubtitleWorkspaceTab.QUALITY -> SubtitleQualityScreen(
                    videos = videos,
                    transcripts = transcripts,
                    store = store,
                    onChanged = onChanged,
                    onJumpTo = onJumpTo,
                    onBack = onBack,
                    embedded = true,
                    initialSelectedUri = qualityUri,
                    revisionStore = attachmentStore,
                    onRevisionChanged = { revisionVersion++ }
                )
                SubtitleWorkspaceTab.EXPORT -> SubtitleWorkspaceExportTab(
                    video = selectedVideo,
                    cues = workingCues,
                    snapshot = snapshot,
                    onAttachSubtitle = onAttachSubtitle,
                    onAttached = { refreshAttachments() }
                )
            }
        }
    }
}

@Composable
private fun SubtitleWorkspaceTranslationTab(
    video: LibraryVideo?,
    transcript: VideoTranscript?,
    attached: AttachedSubtitle?,
    snapshot: SubtitleWorkspaceSnapshot,
    onAttachSubtitle: suspend (mediaUri: String, fileName: String, bytes: ByteArray) -> Result<Unit>,
    onAttached: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceUri by remember(video?.uri) { mutableStateOf<Uri?>(null) }
    var sourceError by remember(video?.uri) { mutableStateOf<String?>(null) }
    var notice by remember(video?.uri) { mutableStateOf<String?>(null) }
    var error by remember(video?.uri) { mutableStateOf<String?>(null) }

    LaunchedEffect(video?.uri, transcript?.updatedAtMs, attached?.file?.absolutePath) {
        sourceUri = null
        sourceError = null
        val target = video ?: return@LaunchedEffect
        val prepared = withContext(Dispatchers.IO) {
            val current = attached
            if (current != null) {
                current.toUri()
            } else {
                val cues = transcript?.toSubtitleCues().orEmpty()
                if (cues.isEmpty()) {
                    null
                } else {
                    val directory = File(context.cacheDir, "subtitle-workspace").apply { mkdirs() }
                    val name = "workspace-${Integer.toHexString(target.uri.hashCode())}.srt"
                    val file = File(directory, name)
                    file.writeText(SubtitleStudioEditor.exportSrt(cues))
                    Uri.fromFile(file)
                }
            }
        }
        sourceUri = prepared
        if (prepared == null) {
            sourceError = "برای ترجمه، ابتدا از بخش منبع یک زیرنویس بساز یا فایل SRT/VTT را وارد کن."
        }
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
            StudioCard {
                Text(
                    "منبع ترجمه: ${snapshot.sourceKind.label}",
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    if (attached != null) {
                        "فایل متصل «${attached.displayName}» به موتور ترجمه داده می‌شود. " +
                            "خروجی ترجمه به‌عنوان نسخهٔ جدید همان رسانه ذخیره می‌شود و فایل اصلی رسانه تغییر نمی‌کند."
                    } else {
                        "رونویسی ذخیره‌شده به یک فایل SRT موقت در حافظهٔ خصوصی برنامه تبدیل می‌شود. " +
                            "خروجی ترجمه جداگانه ذخیره می‌شود و فایل اصلی رسانه تغییر نمی‌کند."
                    },
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                sourceError?.let {
                    Text(it, color = OsPalette.warning, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            OsSubtitleTranslationPanel(
                sourceUri = sourceUri,
                onSave = { fileName, bytes ->
                    val target = video
                    if (target == null) {
                        error = "ابتدا یک ویدیو انتخاب کن."
                    } else {
                        scope.launch {
                            notice = null
                            error = null
                            onAttachSubtitle(target.uri, fileName, bytes)
                                .onSuccess {
                                    notice = "زیرنویس ترجمه‌شده به همین ویدیو متصل شد و یک نسخهٔ جدید ثبت شد."
                                    onAttached()
                                }
                                .onFailure {
                                    error = it.message ?: "ذخیرهٔ زیرنویس ترجمه‌شده ناموفق بود."
                                }
                        }
                    }
                }
            )
        }
        error?.let { item { Text(it, color = OsPalette.error, style = MaterialTheme.typography.bodySmall) } }
        notice?.let { item { Text(it, color = OsPalette.success, style = MaterialTheme.typography.bodySmall) } }
        item {
            Text(
                "ترجمهٔ دوزبانه از همین بخش با همان موتور ساخته می‌شود. هیچ مدل عصبی جدیدی در این نسخه " +
                    "یکپارچه یا دانلود نمی‌شود؛ متن هر دیالوگ فقط به موتور فعال (ML Kit یا سرور شخصی) می‌رود.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun SubtitleWorkspaceExportTab(
    video: LibraryVideo?,
    cues: List<SubtitleCue>,
    snapshot: SubtitleWorkspaceSnapshot,
    onAttachSubtitle: suspend (mediaUri: String, fileName: String, bytes: ByteArray) -> Result<Unit>,
    onAttached: () -> Unit
) {
    var notice by remember(video?.uri) { mutableStateOf<String?>(null) }
    var error by remember(video?.uri) { mutableStateOf<String?>(null) }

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
            StudioCard {
                Text(
                    "سند کاری: ${snapshot.sourceKind.label}",
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    snapshot.statusText,
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    "خروجی فقط از روی همین سند ساخته می‌شود و زمان‌بندی را جابه‌جا نمی‌کند. " +
                        "جابه‌جایی زمانی فقط از کنترل صریح در بخش منبع انجام می‌شود.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            SubtitleExportPanel(
                video = video,
                cues = cues,
                canExport = snapshot.canExport,
                onAttachSubtitle = onAttachSubtitle,
                onNotice = {
                    notice = it
                    onAttached()
                },
                onError = { error = it }
            )
        }
        error?.let { item { Text(it, color = OsPalette.error, style = MaterialTheme.typography.bodySmall) } }
        notice?.let { item { Text(it, color = OsPalette.success, style = MaterialTheme.typography.bodySmall) } }
    }
}

private fun parseAttachedCues(attached: AttachedSubtitle): List<SubtitleCue>? {
    val text = runCatching { attached.file.readText() }.getOrNull() ?: return null
    return runCatching {
        when (attached.format) {
            SubtitleFormat.SRT -> SubtitleStudioEditor.parseSrt(text)
            SubtitleFormat.WEBVTT -> SubtitleStudioEditor.parseVtt(text)
            null -> SubtitleStudioEditor.parseSrt(text)
        }
    }.getOrNull()
}
