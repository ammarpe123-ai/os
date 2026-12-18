package com.path.player.ui.studio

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsNumbers
import com.path.player.library.LibraryVideo
import com.path.player.studio.ChapterDetector
import com.path.player.studio.DetectedChapter
import com.path.player.studio.SemanticTranscriptIndex
import com.path.player.studio.TranscriptHit
import com.path.player.studio.TranscriptSearchIndex
import com.path.player.studio.VideoTranscript
import com.path.player.studio.formatTimestamp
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { StudioSubHeader("جست‌وجو در ویدیو", "جست‌وجوی واقعی در متن زیرنویس و پرش به زمان", onBack) }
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                item { StudioEmpty("در حال جست‌وجو…") }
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
                            .padding(12.dp),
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
    var chapters by remember(transcript) { mutableStateOf<List<DetectedChapter>>(emptyList()) }
    LaunchedEffect(transcript, gapSeconds) {
        chapters = if (transcript == null) {
            emptyList()
        } else {
            withContext(Dispatchers.Default) {
                ChapterDetector.detectFromSubtitleGaps(
                    transcript.cues,
                    minGapMs = gapSeconds * 1_000L
                )
            }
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { StudioSubHeader("فصل‌بندی پایه", "بازه‌های مبتنی بر فاصلهٔ زمانی زیرنویس، نه درک معنایی", onBack) }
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
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Outlined.Segment, contentDescription = null, tint = OsPalette.accent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${OsNumbers.count(chapters.size)} بازه پیدا شد",
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
            if (chapters.isEmpty()) {
                item { StudioEmpty("با این آستانه، بازه‌ای پیدا نشد. آستانه را کمتر کن.") }
            } else {
                items(chapters, key = { it.index }) { chapter ->
                    ChapterRow(
                        chapter = chapter,
                        onClick = {
                            videoByUri[selectedUri]?.let { video -> onJumpTo(video, chapter.startMs) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChapterRow(chapter: DetectedChapter, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(OsPalette.card, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            OsNumbers.count(chapter.index),
            color = OsPalette.accent,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.width(24.dp)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(chapter.title, color = OsPalette.textPrimary, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${formatTimestamp(chapter.startMs)}${chapter.endMs?.let { " → ${formatTimestamp(it)}" } ?: ""}",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall
            )
        }
        Text("پرش", color = OsPalette.accent, style = MaterialTheme.typography.labelMedium)
    }
}
