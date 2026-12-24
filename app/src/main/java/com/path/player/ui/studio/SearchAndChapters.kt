package com.path.player.ui.studio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsSpacing
import com.path.player.ui.components.Aurora3Dialog
import com.path.player.ui.components.Os6PageHeader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.automirrored.outlined.Segment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsNumbers
import com.path.player.feature.player.ChapterEditResult
import com.path.player.feature.player.ChapterEditor
import com.path.player.feature.player.ChapterPlan
import com.path.player.feature.player.EditableChapter
import com.path.player.library.LibraryVideo
import com.path.player.studio.SemanticTranscriptIndex
import com.path.player.studio.TranscriptHit
import com.path.player.studio.TranscriptSearchIndex
import com.path.player.studio.VideoTranscript
import com.path.player.studio.formatTimestamp
import com.path.player.ui.components.OsDialogTone
import com.path.player.ui.components.OsInlineTone
import com.path.player.ui.components.OsInputField
import com.path.player.ui.components.OsStatusPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun TranscriptSearchScreen(
    videos: List<LibraryVideo>,
    transcripts: Map<String, VideoTranscript>,
    onJumpTo: (LibraryVideo, Long) -> Unit,
    onBack: () -> Unit
) {
    val videoByUri = remember(videos) { videos.associateBy { it.uri } }
    var selectedUri by remember {
        mutableStateOf(transcripts.keys.firstOrNull() ?: "")
    }
    var query by remember { mutableStateOf("") }
    var semanticRanking by remember { mutableStateOf(false) }
    val transcript = transcripts[selectedUri]
    var index by remember(transcript) { mutableStateOf<TranscriptSearchIndex?>(null) }
    var semanticIndex by remember(transcript) { mutableStateOf<SemanticTranscriptIndex?>(null) }
    var hits by remember { mutableStateOf<List<TranscriptHit>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(transcript) {
        index = null
        semanticIndex = null
        if (transcript != null) {
            val built = withContext(Dispatchers.Default) {
                TranscriptSearchIndex(transcript) to SemanticTranscriptIndex(transcript)
            }
            index = built.first
            semanticIndex = built.second
        }
    }

    LaunchedEffect(index, semanticIndex, query, semanticRanking) {
        if (query.isBlank()) {
            hits = emptyList()
            searching = false
            return@LaunchedEffect
        }
        val active = if (semanticRanking) semanticIndex else index
        if (active == null) {
            hits = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        hits = withContext(Dispatchers.Default) {
            if (semanticRanking) {
                (active as SemanticTranscriptIndex).search(query).map {
                    TranscriptHit(it.cueIndex, it.startMs, it.endMs, it.text, (it.score * 100).toInt())
                }
            } else {
                (active as TranscriptSearchIndex).search(query)
            }
        }
        searching = false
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
        item { Os6PageHeader(eyebrow = OsIdentity.EYEBROW_STUDIO, title = "جست‌وجو در ویدیو", subtitle = "جست‌وجوی واقعی در متن زیرنویس و پرش به زمان", onBack = onBack) }
        if (transcripts.isEmpty()) {
            item {
                StudioEmpty(
                    "هیچ زیرنویسی ذخیره نشده است. از AI Studio یا Subtitle Studio یک SRT/VTT وارد کن."
                )
            }
        } else {
            item {
                StudioCard {
                    Text("انتخاب متن", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    transcripts.keys.forEach { uri ->
                        val video = videoByUri[uri]
                        val isSelected = uri == selectedUri
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .background(
                                    if (isSelected) OsPalette.accentContainer else OsPalette.surface,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedUri = uri; query = "" }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    video?.displayName ?: uri.takeLast(60),
                                    color = OsPalette.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${transcripts[uri]?.cues?.size ?: 0} دیالوگ • ${transcripts[uri]?.source?.name ?: "واردشده"}",
                                    color = OsPalette.textMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (isSelected) OsStatusPill("انتخاب‌شده")
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                    OutlinedButton(
                        onClick = { semanticRanking = false },
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            contentColor = if (!semanticRanking) OsPalette.accent else OsPalette.textMuted
                        )
                    ) { Text("تطبیق دقیق") }
                    OutlinedButton(
                        onClick = { semanticRanking = true },
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            contentColor = if (semanticRanking) OsPalette.accent else OsPalette.textMuted
                        )
                    ) { Text("رتبه‌بندی واژگانی") }
                }
                Text(
                    "رتبه‌بندی واژگانی با BM25 و تحمل یک نویسه اختلاف است؛ مدل برداری همراه برنامه نیست و این جست‌وجو «معنایی برداری» نیست.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.ManageSearch, contentDescription = null, tint = OsPalette.accent) },
                    label = { Text("عبارت را وارد کن") },
                    placeholder = { Text("مثلاً: نام شخصیت یا موضوع") }
                )
            }
            if (query.isBlank()) {
                item { StudioEmpty("برای جست‌وجو، حداقل یک عبارت بنویس.") }
            } else if (searching) {
                item { StudioEmpty("در حال جست‌وجو…", tone = OsInlineTone.LOADING) }
            } else if (hits.isEmpty()) {
                item { StudioEmpty("در این متن، نتیجه‌ای برای «$query» پیدا نشد.") }
            } else {
                item { Text("${OsNumbers.count(hits.size)} نتیجه", color = OsPalette.accent, style = MaterialTheme.typography.bodySmall) }
                items(hits, key = { it.cueIndex }) { hit ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(OsPalette.card, RoundedCornerShape(14.dp))
                            .clickable {
                                videoByUri[selectedUri]?.let { video -> onJumpTo(video, hit.startMs) }
                            }
                            .padding(OsSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                "${formatTimestamp(hit.startMs)} → ${formatTimestamp(hit.endMs)}",
                                color = OsPalette.accent,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(hit.text, color = OsPalette.textPrimary, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text("پرش", color = OsPalette.accent, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChapterScreen(
    videos: List<LibraryVideo>,
    transcripts: Map<String, VideoTranscript>,
    onJumpTo: (LibraryVideo, Long) -> Unit,
    onBack: () -> Unit
) {
    val videoByUri = remember(videos) { videos.associateBy { it.uri } }
    var selectedUri by remember { mutableStateOf(transcripts.keys.firstOrNull() ?: "") }
    var gapSeconds by remember { mutableIntStateOf(6) }
    val transcript = transcripts[selectedUri]
    val cues = remember(transcript) { transcript?.toSubtitleCues().orEmpty() }
    // Chapters are an editable, cue-aligned plan. A transcript or gap change rebuilds the plan from
    // the source cues, so a stale boundary can never be applied to different timing.
    var plan by remember(transcript, gapSeconds) { mutableStateOf<ChapterPlan?>(null) }
    var renameIndex by remember(transcript, gapSeconds) { mutableStateOf<Int?>(null) }
    var renameDraft by remember(transcript, gapSeconds) { mutableStateOf("") }
    var notice by remember(transcript, gapSeconds) { mutableStateOf<String?>(null) }
    LaunchedEffect(transcript, gapSeconds) {
        plan = if (transcript == null || !transcript.isUsable) {
            null
        } else {
            withContext(Dispatchers.Default) {
                ChapterEditor.fromCues(cues, gapMs = gapSeconds * 1_000L)
            }
        }
    }

    val activePlan = plan
    val chapters = activePlan?.chapters.orEmpty()
    val pendingRename = renameIndex
    if (activePlan != null && pendingRename != null && pendingRename in activePlan.chapters.indices) {
        Aurora3Dialog(
            title = "تغییر نام فصل",
            onDismiss = { renameIndex = null },
            confirmLabel = "ذخیره",
            confirmEnabled = renameDraft.isNotBlank(),
            onConfirm = {
                when (val result = ChapterEditor.rename(activePlan, pendingRename, renameDraft)) {
                    is ChapterEditResult.Edited -> {
                        plan = result.plan
                        notice = "نام فصل ثبت شد؛ زمان cueها تغییر نکرد."
                        renameIndex = null
                    }
                    is ChapterEditResult.Rejected -> notice = result.issue.message
                }
            },
            dismissLabel = "انصراف",
            content = {
                OsInputField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = "نام فصل",
                    isError = renameDraft.isBlank(),
                    supportingText = if (renameDraft.isBlank()) "نام فصل نمی‌تواند خالی باشد." else null
                )
            }
        )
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
        item { Os6PageHeader(eyebrow = OsIdentity.EYEBROW_STUDIO, title = "فصل‌بندی پایه", subtitle = "بازه‌های مبتنی بر فاصلهٔ زمانی زیرنویس، نه درک معنایی", onBack = onBack) }
        if (transcripts.isEmpty()) {
            item { StudioEmpty("برای فصل‌بندی، ابتدا یک زیرنویس زمان‌بندی‌شده وارد کن.") }
        } else {
            item {
                StudioCard {
                    Text("متن مرجع", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    transcripts.keys.forEach { uri ->
                        val isSelected = uri == selectedUri
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .background(
                                    if (isSelected) OsPalette.accentContainer else OsPalette.surface,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedUri = uri }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                videoByUri[uri]?.displayName ?: uri.takeLast(60),
                                color = OsPalette.textPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) OsStatusPill("انتخاب‌شده")
                        }
                    }
                }
            }
            item {
                StudioCard {
                    Text("حداقل فاصلهٔ سکوت: ${OsNumbers.count(gapSeconds)} ثانیه", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = gapSeconds.toFloat(),
                        onValueChange = { gapSeconds = it.toInt() },
                        valueRange = 2f..30f,
                        steps = 27
                    )
                    Text(
                        "این روش فقط از شکاف زمانی بین دیالوگ‌ها استفاده می‌کند. فصل معنایی یا تشخیص صحنهٔ تصویری ادعا نمی‌شود.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "تغییر نام و تقسیم فقط روی مرز cueهای واقعی انجام می‌شود و زمان زیرنویس را تغییر نمی‌دهد؛ ویرایش‌ها تا بستن همین صفحه می‌مانند.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Outlined.Segment, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(OsSpacing.sm))
                    Text(
                        "${OsNumbers.count(chapters.size)} بازه پیدا شد",
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
            notice?.let { message ->
                item {
                    Text(
                        message,
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            if (activePlan == null) {
                item { StudioEmpty("در حال ساخت فصل‌ها از زمان‌بندی زیرنویس…", tone = OsInlineTone.LOADING) }
            } else if (chapters.isEmpty()) {
                item { StudioEmpty("با این آستانه، بازه‌ای پیدا نشد. آستانه را کمتر کن.") }
            } else {
                items(chapters.size, key = { chapters[it].firstCueIndex }) { index ->
                    val currentPlan = activePlan ?: return@items
                    val chapter = chapters[index]
                    val boundaries = ChapterEditor.splitBoundaries(currentPlan, index)
                    val splitAt = boundaries.getOrNull(boundaries.size / 2)
                    val splitHint = splitAt
                        ?.let { currentPlan.cueStarts.getOrNull(it) }
                        ?.let { "تقسیم در ${formatTimestamp(it)}" }
                    ChapterRow(
                        chapter = chapter,
                        index = index,
                        onJump = {
                            videoByUri[selectedUri]?.let { video -> onJumpTo(video, chapter.startMs) }
                        },
                        onRename = {
                            renameIndex = index
                            renameDraft = chapter.title
                        },
                        splitLabel = splitHint,
                        onSplit = {
                            if (splitAt == null) {
                                notice = "این فصل فقط یک cue دارد و تقسیم نمی‌شود."
                            } else {
                                when (val result = ChapterEditor.split(currentPlan, cues, index, splitAt)) {
                                    is ChapterEditResult.Edited -> {
                                        plan = result.plan
                                        notice = "فصل روی cue ${OsNumbers.count(splitAt + 1)} تقسیم شد."
                                    }
                                    is ChapterEditResult.Rejected -> notice = result.issue.message
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChapterRow(
    chapter: EditableChapter,
    index: Int,
    onJump: () -> Unit,
    onRename: () -> Unit,
    splitLabel: String?,
    onSplit: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(OsPalette.card, RoundedCornerShape(14.dp))
            .padding(OsSpacing.md),
        verticalArrangement = Arrangement.spacedBy(OsSpacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onJump),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                OsNumbers.count(index + 1),
                color = OsPalette.accent,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.width(24.dp)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OsSpacing.xxs)) {
                Text(chapter.title, color = OsPalette.textPrimary, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "${formatTimestamp(chapter.startMs)} → ${formatTimestamp(chapter.endMs)}",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Text("پرش", color = OsPalette.accent, style = MaterialTheme.typography.labelMedium)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onRename) {
                Text("تغییر نام", color = OsPalette.accent, style = MaterialTheme.typography.labelMedium)
            }
            TextButton(onClick = onSplit, enabled = splitLabel != null) {
                Text(
                    splitLabel ?: "تقسیم",
                    color = if (splitLabel != null) OsPalette.accent else OsPalette.textMuted,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}
