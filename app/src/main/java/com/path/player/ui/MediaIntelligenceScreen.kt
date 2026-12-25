package com.path.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.core.model.MediaIdentity
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.designsystem.LocalOsDensity
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsRadius
import com.path.player.designsystem.OsSpacing
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.library.LibraryVideo
import com.path.player.studio.VideoTranscript
import com.path.player.ui.components.AuroraNotice
import com.path.player.ui.components.AuroraNoticeTone
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.Os6StatusPill
import com.path.player.ui.components.OsEmptyState
import com.path.player.ui.components.OsInputField
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.Os6PillTone
import com.path.player.ui.os6.IntelligenceDialogueHit
import com.path.player.ui.os6.IntelligenceTitleHit
import com.path.player.ui.os6.MediaIntelligenceIndex

/**
 * Search across what the app already knows: library titles and stored transcript dialogue.
 *
 * Everything rendered comes from [MediaIntelligenceIndex]; the screen states how many items
 * actually have transcripts and never implies a semantic model. Dialogue rows seek to their real
 * cue time; rows whose media is missing are shown but cannot be played.
 */
@Composable
internal fun MediaIntelligenceScreen(
    videos: List<LibraryVideo>,
    transcripts: Map<String, VideoTranscript>,
    history: List<MediaLibraryEntry>,
    onBack: () -> Unit,
    onPlay: (LibraryVideo) -> Unit,
    onPlayAt: (String, Long) -> Unit,
    loadingTranscripts: Boolean = false,
    modifier: Modifier = Modifier
) {
    val density = LocalOsDensity.current
    val padding = OsDimens.screenPadding(density)
    val gap = OsDimens.sectionGap(density)

    var query by rememberSaveable { mutableStateOf("") }
    val watchedUris = remember(history) { history.map { it.uri }.toSet() }
    val videosByUri = remember(videos) { videos.associateBy { MediaIdentity.normalize(it.uri) } }
    // Build the lexical index once per (library, transcript) snapshot; a keystroke only re-runs
    // the cheap query, never the Arabic/Persian folding of every cue.
    val index = remember(videos, transcripts) { MediaIntelligenceIndex.build(videos, transcripts) }
    val result = remember(index, query, watchedUris) { index.query(query, watchedUris) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = padding, end = padding, top = 14.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        item {
            Os6PageHeader(
                eyebrow = OsIdentity.EYEBROW_INTELLIGENCE,
                title = "جست‌وجوی رسانه",
                subtitle = "نام فیلم و دیالوگ‌های ذخیره‌شده را با هم بگرد؛ همه‌چیز روی دستگاه می‌ماند.",
                onBack = onBack
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                OsInputField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "نام فیلم، سریال یا جمله‌ای از دیالوگ",
                    leadingIcon = Icons.Outlined.Search,
                    trailing = if (query.isNotEmpty()) {
                        {
                            androidx.compose.material3.IconButton(onClick = { query = "" }) {
                                Icon(
                                    Icons.Outlined.Clear,
                                    contentDescription = "پاک‌کردن جست‌وجو",
                                    tint = OsPalette.textMuted
                                )
                            }
                        }
                    } else null
                )
                Os6StatusPill(
                    text = when {
                        // The first transcript read is still running, so neither "N videos"
                        // nor "nothing stored" is known yet. State neither.
                        loadingTranscripts && !result.canSearchDialogue ->
                            "در حال خواندن متن‌های ذخیره‌شده…"
                        result.canSearchDialogue ->
                            "${OsNumbers.count(result.searchableTranscriptCount)} ویدیو دارای متن برای جست‌وجوی دیالوگ"
                        else -> "هنوز متنی ذخیره نشده؛ فقط نام‌ها جست‌وجو می‌شوند"
                    },
                    icon = Icons.Outlined.Subtitles,
                    tone = if (result.canSearchDialogue) Os6PillTone.SUCCESS else Os6PillTone.NEUTRAL
                )
            }
        }

        if (!result.hasQuery) {
            if (loadingTranscripts && result.transcriptSummaries.isEmpty()) {
                // Never claim "no transcripts" while the first disk read is still running.
                item {
                    AuroraNotice(
                        title = "در حال خواندن متن‌ها",
                        message = "متن‌های ذخیره‌شده از حافظهٔ دستگاه خوانده می‌شوند؛ چند لحظه صبر کن.",
                        tone = AuroraNoticeTone.INFO
                    )
                }
            } else if (result.transcriptSummaries.isEmpty()) {
                item {
                    OsEmptyState(
                        icon = Icons.Outlined.Subtitles,
                        title = "دیالوگی برای جست‌وجو نیست",
                        message = "برای ساخت متن، ویدیو را باز کن و از ابزارهای زیرنویس، رونویسی را اجرا کن. " +
                            "پس از ذخیره، جمله‌های همان ویدیو اینجا قابل جست‌وجو می‌شوند.",
                        actionLabel = null,
                        onAction = null
                    )
                }
            } else {
                item {
                    OsSectionHeader(
                        title = "ویدیوهای دارای متن",
                        eyebrow = "کاوش در دیالوگ",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                items(result.transcriptSummaries, key = { it.mediaUri }) { summary ->
                    val video = videosByUri[MediaIdentity.normalize(summary.mediaUri)]
                    TranscriptSummaryRow(
                        title = summary.mediaTitle ?: "ویدیوی خارج از کتابخانه",
                        cueCount = summary.cueCount,
                        languageTag = summary.languageTag,
                        playable = summary.playable && video != null,
                        onPlay = { video?.let(onPlay) }
                    )
                }
            }
            return@LazyColumn
        }

        if (result.isEmpty) {
            item {
                // A query typed while the first disk read is still running must not be answered
                // with "nothing matched": the dialogue side is simply not loaded yet.
                if (loadingTranscripts) {
                    AuroraNotice(
                        title = "در حال خواندن متن‌ها",
                        message = "متن‌های ذخیره‌شده از حافظهٔ دستگاه خوانده می‌شوند؛ نتیجهٔ دیالوگ کمی بعد کامل می‌شود.",
                        tone = AuroraNoticeTone.INFO
                    )
                } else {
                    AuroraNotice(
                        title = "چیزی پیدا نشد",
                        message = if (result.canSearchDialogue) {
                            "هیچ نام یا دیالوگی با «${result.query}» هم‌خوان نبود. جست‌وجو واژه‌به‌واژه است و مترادف‌ها را نمی‌فهمد."
                        } else {
                            "هیچ نامی با «${result.query}» هم‌خوان نبود. برای جست‌وجوی دیالوگ، اول متن ویدیو را ذخیره کن."
                        },
                        tone = AuroraNoticeTone.INFO
                    )
                }
            }
            return@LazyColumn
        }

        if (result.titleHits.isNotEmpty()) {
            item {
                OsSectionHeader(
                    title = "نام‌ها",
                    eyebrow = "${OsNumbers.count(result.titleHits.size)} نتیجه",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            items(result.titleHits, key = { "title-${it.uri}" }) { hit ->
                TitleHitRow(
                    hit = hit,
                    onPlay = { videosByUri[MediaIdentity.normalize(hit.uri)]?.let(onPlay) }
                )
            }
        }

        if (result.dialogueHits.isNotEmpty()) {
            item {
                OsSectionHeader(
                    title = "در دیالوگ",
                    eyebrow = "${OsNumbers.count(result.dialogueHits.size)} جمله",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            // Cue identity, not the timing pair: two cues of one transcript may share identical
            // start/end times after an import or merge, and a duplicated LazyColumn key crashes.
            items(
                result.dialogueHits,
                key = { "cue-${it.cueId ?: "${it.mediaUri}-${it.startMs}-${it.endMs}"}" }
            ) { hit ->
                DialogueHitRow(
                    hit = hit,
                    onSeek = { onPlayAt(hit.mediaUri, hit.startMs) }
                )
            }
        }
    }
}

@Composable
private fun TitleHitRow(hit: IntelligenceTitleHit, onPlay: () -> Unit) {
    OsSpatialSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OsRadius.sm))
            .clickable(role = Role.Button, onClick = onPlay),
        shape = RoundedCornerShape(OsRadius.sm),
        depth = OsDepth.BASE,
        color = OsPalette.surface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OsSpacing.md)
        ) {
            Icon(Icons.Outlined.Movie, contentDescription = null, tint = OsPalette.auroraIce, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OsSpacing.xxs)) {
                Text(
                    hit.title,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    hit.subtitle,
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (hit.watched) {
                Os6StatusPill("دیده‌شده", tone = Os6PillTone.NEUTRAL)
            }
        }
    }
}

@Composable
private fun DialogueHitRow(hit: IntelligenceDialogueHit, onSeek: () -> Unit) {
    val clickableModifier = if (hit.playable) {
        Modifier.clickable(role = Role.Button, onClick = onSeek)
    } else {
        Modifier
    }
    OsSpatialSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OsRadius.sm))
            .then(clickableModifier),
        shape = RoundedCornerShape(OsRadius.sm),
        depth = OsDepth.BASE,
        color = OsPalette.surface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(13.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(OsSpacing.md)
        ) {
            Text(
                OsBidiText.clock(hit.startMs),
                color = OsPalette.auroraIce,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    hit.text,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Forum,
                        contentDescription = null,
                        tint = OsPalette.textMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(OsSpacing.xs))
                    Text(
                        hit.mediaTitle ?: "ویدیوی خارج از کتابخانه",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!hit.playable) {
                    Text(
                        "این رسانه دیگر در کتابخانه نیست؛ فقط متن آن باقی مانده است.",
                        color = OsPalette.warning,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun TranscriptSummaryRow(
    title: String,
    cueCount: Int,
    languageTag: String,
    playable: Boolean,
    onPlay: () -> Unit
) {
    val modifier = if (playable) {
        Modifier.clickable(role = Role.Button, onClick = onPlay)
    } else {
        Modifier
    }
    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(OsRadius.sm)).then(modifier),
        shape = RoundedCornerShape(OsRadius.sm),
        depth = OsDepth.BASE,
        color = OsPalette.surface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OsSpacing.md)
        ) {
            Icon(Icons.Outlined.Subtitles, contentDescription = null, tint = OsPalette.auroraIce, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OsSpacing.xxs)) {
                Text(
                    title,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    OsBidiText.metadata("${OsNumbers.count(cueCount)} جمله", languageTag, if (playable) "قابل پخش" else "بدون فایل"),
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
