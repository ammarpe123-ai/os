package com.path.player.ui.studio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpacing
import com.path.player.library.LibraryVideo
import com.path.player.studio.StudioStore
import com.path.player.studio.SubtitleStudioEditor
import com.path.player.studio.TranscriptProvenance
import com.path.player.studio.TranscriptSource
import com.path.player.studio.VideoTranscript
import com.path.player.studio.formatTimestamp
import com.path.player.subtitles.GlossaryEntry
import com.path.player.subtitles.SpeakerTurnSegmentation
import com.path.player.subtitles.SubtitleAttachmentStore
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.SubtitleIssue
import com.path.player.subtitles.SubtitleIssueKind
import com.path.player.subtitles.SubtitleIssueSeverity
import com.path.player.subtitles.SubtitleMerger
import com.path.player.subtitles.SubtitleQuality
import com.path.player.subtitles.SubtitleQualityFixer
import com.path.player.subtitles.SubtitleQualityReport
import com.path.player.subtitles.SubtitleRepairRevisions
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsStatusPill
import com.path.player.ui.os6.SubtitleRepairKind
import com.path.player.ui.os6.SubtitleRepairState
import com.path.player.ui.os6.SubtitleWorkspaceModel
import com.path.player.ui.os6.SubtitleWorkspaceSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Subtitle quality, glossary and pause-based speaker turns, plus a real two-file merge. All
 * analysis is computed from the stored cue text and timing on the device.
 */
@Composable
internal fun SubtitleQualityScreen(
    videos: List<LibraryVideo>,
    transcripts: Map<String, VideoTranscript>,
    store: StudioStore,
    onChanged: () -> Unit,
    onJumpTo: (LibraryVideo, Long) -> Unit,
    onBack: () -> Unit,
    /** Inside the workspace the parent owns the header. */
    embedded: Boolean = false,
    initialSelectedUri: String? = null,
    /** When provided, safe repairs are recorded in the real attachment revision store. */
    revisionStore: SubtitleAttachmentStore? = null,
    onRevisionChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val videoByUri = remember(videos) { videos.associateBy { it.uri } }
    var selectedUri by remember(initialSelectedUri) {
        mutableStateOf(
            initialSelectedUri?.takeIf { transcripts.containsKey(it) }
                ?: transcripts.keys.firstOrNull().orEmpty()
        )
    }
    var severityFilter by remember { mutableStateOf<SubtitleIssueSeverity?>(null) }
    var mergeOffsetDraft by remember { mutableStateOf("0") }
    var mergeError by remember { mutableStateOf<String?>(null) }
    var mergeNotice by remember { mutableStateOf<String?>(null) }
    var fixNotice by remember { mutableStateOf<String?>(null) }
    var fixError by remember { mutableStateOf<String?>(null) }
    var revisionVersion by remember { mutableIntStateOf(0) }
    var repairState by remember(selectedUri) { mutableStateOf<SubtitleRepairState?>(null) }

    val transcript = transcripts[selectedUri]
    val cues = remember(transcript) { transcript?.toSubtitleCues().orEmpty() }
    val report = remember(cues) { SubtitleQuality.analyze(cues) }
    val glossary = remember(cues) { com.path.player.subtitles.SubtitleGlossary.build(cues) }
    val turns = remember(cues) { SpeakerTurnSegmentation.segment(cues) }
    val video = videoByUri[selectedUri]
    val attached = remember(selectedUri, revisionVersion, revisionStore) {
        revisionStore?.let { selectedUri.takeIf(String::isNotBlank)?.let(it::load) }
    }
    val revisionCount = remember(selectedUri, revisionVersion, revisionStore) {
        revisionStore?.versions(selectedUri)?.size ?: 0
    }
    val revisionSnapshot = SubtitleWorkspaceSnapshot(
        mediaUri = transcript?.mediaUri,
        cueCount = cues.size,
        transcriptAvailable = transcript != null,
        attachedFileName = attached?.displayName,
        attachmentTimingShifted = (attached?.appliedOffsetMs ?: 0) != 0,
        revisionCount = revisionCount,
        repair = repairState
    )
    val revisionNotice = if (revisionStore != null) SubtitleWorkspaceModel.revisionNotice(revisionSnapshot) else null

    fun transcriptWith(target: VideoTranscript, updatedCues: List<SubtitleCue>): VideoTranscript = VideoTranscript(
        mediaUri = target.mediaUri,
        languageTag = target.languageTag,
        cues = TranscriptProvenance.merge(target.cues, updatedCues),
        source = target.source,
        updatedAtMs = System.currentTimeMillis(),
        providerId = target.providerId,
        modelId = target.modelId,
        translatedFrom = target.translatedFrom,
        translationProviderId = target.translationProviderId,
        sourceLanguageTag = target.sourceLanguageTag,
        detectionEvidence = target.detectionEvidence
    )

    suspend fun recordRepair(
        target: VideoTranscript,
        currentCues: List<SubtitleCue>,
        repairedCues: List<SubtitleCue>,
        kind: SubtitleRepairKind
    ): SubtitleRepairState? {
        val revision = revisionStore?.takeIf { revisionSnapshot.canRecordRevision }?.let { storeForRevision ->
            withContext(Dispatchers.IO) {
                SubtitleRepairRevisions.commit(storeForRevision, target.mediaUri, currentCues, repairedCues)
            }
        }
        if (revision == null) return null
        revisionVersion++
        onRevisionChanged()
        return SubtitleRepairState(kind = kind, undone = false, versionId = revision.id)
    }

    fun repairNotice(state: SubtitleRepairState?, base: String): String = when {
        state != null -> "$base نسخهٔ قبلی برای واگرد ثبت شد."
        revisionStore == null -> base
        else -> "$base نسخه‌ای برای واگرد ثبت نشد."
    }

    fun jumpTo(timeMs: Long) {
        video?.let { onJumpTo(it, timeMs) }
    }

    val mergeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val target = transcript
        mergeError = null
        mergeNotice = null
        if (target == null) {
            mergeError = "ابتدا یک متن را انتخاب کن."
            return@rememberLauncherForActivityResult
        }
        val offset = mergeOffsetDraft.trim().toLongOrNull()
        if (offset == null || offset !in -86_400_000L..86_400_000L) {
            mergeError = "جابه‌جایی زمانی باید عددی بین منفی و مثبت یک روز باشد."
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) { readBoundedSubtitleText(context, uri) }
                val isVtt = uri.lastPathSegment.orEmpty().lowercase(Locale.ROOT).endsWith(".vtt") ||
                    text.trimStart().startsWith("WEBVTT", ignoreCase = true)
                val addition = withContext(Dispatchers.Default) {
                    if (isVtt) SubtitleStudioEditor.parseVtt(text) else SubtitleStudioEditor.parseSrt(text)
                }
                val merged = SubtitleMerger.merge(target.toSubtitleCues(), addition, offset)
                val updated = VideoTranscript(
                    mediaUri = target.mediaUri,
                    languageTag = target.languageTag,
                    cues = TranscriptProvenance.merge(target.cues, merged),
                    source = target.source,
                    updatedAtMs = System.currentTimeMillis(),
                    providerId = target.providerId,
                    modelId = target.modelId,
                    translatedFrom = target.translatedFrom,
                    translationProviderId = target.translationProviderId,
                    sourceLanguageTag = target.sourceLanguageTag,
                    detectionEvidence = target.detectionEvidence
                )
                withContext(Dispatchers.IO) { store.saveTranscript(updated) }
                mergeNotice = "${OsNumbers.count(addition.size)} دیالوگ از فایل دوم ادغام شد؛ " +
                    "مجموع ${OsNumbers.count(merged.size)} دیالوگ."
                onChanged()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mergeError = failure.message ?: "ادغام زیرنویس دوم ناموفق بود."
            }
        }
    }

    val filteredIssues = remember(report, severityFilter) {
        severityFilter?.let { severity -> report.issues.filter { it.severity == severity } }
            ?: report.issues
    }
    val filteredTotal = severityFilter?.let { report.severityCounts[it] ?: 0 }
        ?: report.totalIssueCount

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
        if (!embedded) {
            item {
                Os6PageHeader(
                    eyebrow = OsIdentity.EYEBROW_STUDIO,
                    title = "کیفیت زیرنویس و واژه‌نامه",
                    subtitle = "سنجش خوانایی، واژه‌های پرتکرار و نوبت گفتار از متن موجود",
                    onBack = onBack
                )
            }
        }
        if (transcripts.isEmpty()) {
            item { StudioEmpty("برای تحلیل، ابتدا یک زیرنویس یا رونویسی ذخیره کن.") }
        } else {
            item {
                StudioCard {
                    Text("انتخاب متن", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    transcripts.keys.forEach { uri ->
                        val isSelected = uri == selectedUri
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .background(
                                    if (isSelected) OsPalette.accentContainer else OsPalette.surface,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    selectedUri = uri
                                    severityFilter = null
                                    mergeError = null
                                    mergeNotice = null
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    videoByUri[uri]?.displayName ?: uri.takeLast(60),
                                    color = OsPalette.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${OsNumbers.count(transcripts[uri]?.cues?.size ?: 0)} دیالوگ",
                                    color = OsPalette.textMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (isSelected) OsStatusPill("انتخاب‌شده")
                        }
                    }
                }
            }
            if (transcript != null) {
                item { QualitySummaryCard(report) }
                item {
                    StudioCard {
                        Text(
                            "این اعداد از متن و زمان‌بندی همان زیرنویس محاسبه می‌شوند. " +
                                "هیچ مدل زبانی یا تشخیص خودکار گفتار در این تحلیل دخالت ندارد.",
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                item { OsSectionHeader("اصلاح امن", eyebrow = "تعمیر") }
                item {
                    StudioCard {
                        Text(
                            "این دو اصلاح متن را بازنویسی نمی‌کنند: «حذف تکراری» فقط ردیف‌های کاملاً یکسان را برمی‌دارد و " +
                                "«رفع هم‌پوشانی» تنها زمانی جابه‌جا می‌کند که کاربر همین دکمه را بزند. " +
                                "تغییرات بلافاصله در همان متن ذخیره می‌شوند.",
                            color = OsPalette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        revisionNotice?.let { message ->
                            Text(message, color = OsPalette.textMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                val target = transcript
                                fixError = null
                                fixNotice = null
                                scope.launch {
                                    try {
                                        val currentCues = target.toSubtitleCues()
                                        val fixed = SubtitleQualityFixer.removeDuplicateCues(currentCues)
                                        withContext(Dispatchers.IO) {
                                            store.saveTranscript(transcriptWith(target, fixed.cues))
                                        }
                                        val state = recordRepair(
                                            target,
                                            currentCues,
                                            fixed.cues,
                                            SubtitleRepairKind.DEDUPLICATE
                                        )
                                        repairState = state
                                        fixNotice = repairNotice(
                                            state,
                                            "تعداد ${OsNumbers.count(fixed.removed)} ردیف تکراری حذف شد."
                                        )
                                        onChanged()
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (failure: Exception) {
                                        fixError = failure.message ?: "حذف ردیف‌های تکراری ناموفق بود."
                                    }
                                }
                            },
                            enabled = report.count(SubtitleIssueKind.DUPLICATE_TEXT) > 0,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("حذف ردیف‌های تکراری (${OsNumbers.count(report.count(SubtitleIssueKind.DUPLICATE_TEXT))})")
                        }
                        OutlinedButton(
                            onClick = {
                                val target = transcript
                                fixError = null
                                fixNotice = null
                                scope.launch {
                                    try {
                                        val currentCues = target.toSubtitleCues()
                                        val fixed = SubtitleQualityFixer.resolveOverlaps(currentCues)
                                        withContext(Dispatchers.IO) {
                                            store.saveTranscript(transcriptWith(target, fixed.cues))
                                        }
                                        val state = recordRepair(
                                            target,
                                            currentCues,
                                            fixed.cues,
                                            SubtitleRepairKind.RESOLVE_OVERLAPS
                                        )
                                        repairState = state
                                        val base = "تعداد ${OsNumbers.count(fixed.resolved)} هم‌پوشانی اصلاح شد" +
                                            if (fixed.unresolved > 0) {
                                                "؛ ${OsNumbers.count(fixed.unresolved)} مورد نیازمند تصمیم دستی است."
                                            } else {
                                                "."
                                            }
                                        fixNotice = repairNotice(state, base)
                                        onChanged()
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (failure: Exception) {
                                        fixError = failure.message ?: "اصلاح هم‌پوشانی ناموفق بود."
                                    }
                                }
                            },
                            enabled = report.count(SubtitleIssueKind.OVERLAP) > 0,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("اصلاح هم‌پوشانی‌ها (${OsNumbers.count(report.count(SubtitleIssueKind.OVERLAP))})")
                        }
                        val lastRepair = repairState
                        if (lastRepair != null && revisionStore != null) {
                            OutlinedButton(
                                onClick = {
                                    val target = transcript
                                    fixError = null
                                    fixNotice = null
                                    scope.launch {
                                        try {
                                            val restored = withContext(Dispatchers.IO) {
                                                SubtitleRepairRevisions.restoreLatest(revisionStore, target.mediaUri)
                                            }
                                            if (restored == null) {
                                                fixError = "نسخهٔ قبلی برای واگرد پیدا نشد."
                                            } else {
                                                withContext(Dispatchers.IO) {
                                                    store.saveTranscript(transcriptWith(target, restored.cues))
                                                }
                                                val undone = !lastRepair.undone
                                                repairState = lastRepair.copy(
                                                    undone = undone,
                                                    versionId = restored.replacedByVersionId
                                                )
                                                revisionVersion++
                                                fixNotice = if (undone) {
                                                    "نسخهٔ قبلی دقیقاً بازیابی شد؛ متن و زمان‌بندی مطابق نسخهٔ پیش از اصلاح است."
                                                } else {
                                                    "اصلاح دوباره اعمال شد؛ متن و زمان‌بندی نسخهٔ اصلاح‌شده است."
                                                }
                                                onChanged()
                                                onRevisionChanged()
                                            }
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (failure: Exception) {
                                            fixError = failure.message ?: "واگرد اصلاح ناموفق بود."
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(lastRepair.actionLabel)
                            }
                            Text(
                                "${lastRepair.statusLabel} • ${lastRepair.kind.label}" +
                                    if (lastRepair.kind.changesTiming) {
                                        " (این اصلاح زمان‌بندی را تغییر می‌دهد و فقط با انتخاب تو اجرا شد)"
                                    } else {
                                        " (زمان‌بندی دیالوگ‌های باقی‌مانده تغییر نکرد)"
                                    },
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        fixError?.let { message ->
                            Text(message, color = OsPalette.error, style = MaterialTheme.typography.bodySmall)
                        }
                        fixNotice?.let { message ->
                            Text(message, color = OsPalette.success, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item { OsSectionHeader("مشکلات قابل اندازه‌گیری", eyebrow = "بررسی") }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                        SeverityChip("همه", severityFilter == null) { severityFilter = null }
                        SeverityChip("خطا", severityFilter == SubtitleIssueSeverity.ERROR) {
                            severityFilter = SubtitleIssueSeverity.ERROR
                        }
                        SeverityChip("هشدار", severityFilter == SubtitleIssueSeverity.WARNING) {
                            severityFilter = SubtitleIssueSeverity.WARNING
                        }
                        SeverityChip("اطلاع", severityFilter == SubtitleIssueSeverity.INFO) {
                            severityFilter = SubtitleIssueSeverity.INFO
                        }
                    }
                }
                if (filteredTotal == 0) {
                    item { StudioEmpty("در این دسته، مشکل قابل اندازه‌گیری پیدا نشد.") }
                } else {
                    item {
                        Text(
                            "${OsNumbers.count(filteredTotal)} مورد • برای پرش، روی هر ردیف بزن",
                            color = OsPalette.accent,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    items(filteredIssues.take(200), key = { "${it.kind}-${it.cueIndex}" }) { issue ->
                        IssueRow(issue) { jumpTo(issue.startMs) }
                    }
                    if (filteredTotal > filteredIssues.take(200).size) {
                        item {
                            Text(
                                "فقط ${OsNumbers.count(filteredIssues.take(200).size)} مورد اول نمایش داده شد؛ " +
                                    "مجموع ${OsNumbers.count(filteredTotal)} مورد.",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
                item { OsSectionHeader("واژه‌نامه استخراجی", eyebrow = "واژه‌ها") }
                if (glossary.isEmpty()) {
                    item {
                        StudioEmpty(
                            "واژهٔ پرتکرار معناداری پیدا نشد. واژه‌نامه فقط از واژه‌های واقعی متن ساخته می‌شود " +
                                "و تعریف ساختگی ندارد."
                        )
                    }
                } else {
                    item {
                        Text(
                            "واژه‌ها و عبارت‌های دوکلمه‌ای که دست‌کم دو بار در متن آمده‌اند؛ متن زمینه، همان دیالوگ واقعی است.",
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    items(glossary, key = { it.normalizedTerm }) { entry ->
                        GlossaryRow(entry) { jumpTo(entry.occurrences.firstOrNull()?.startMs ?: 0L) }
                    }
                }
                item { OsSectionHeader("نوبت‌های گفتار", eyebrow = "زمان‌بندی") }
                item {
                    StudioCard {
                        Text(
                            if (turns.isEmpty) {
                                "برای تقسیم نوبت، دیالوگ کافی وجود ندارد."
                            } else {
                                "${OsNumbers.count(turns.turns.size)} نوبت با ${OsNumbers.count(turns.speakerCount)} برچسب جایگاهی. " +
                                    "تقسیم فقط از سکوت‌های بلندتر از ${formatDecimal(turns.pauseThresholdMs / 1000.0, 1)} ثانیه انجام شده است."
                            },
                            color = OsPalette.textPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "این تقسیم، تشخیص هویت گوینده نیست: برنامه مدل اثر انگشت صدا ندارد و نمی‌تواند بگوید چه کسی صحبت می‌کند. " +
                                "برچسب‌ها فقط ترتیب نوبت‌ها را نشان می‌دهند.",
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                turns.turns.take(60).forEachIndexed { index, turn ->
                    item(key = "turn-$index") {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .background(OsPalette.card, RoundedCornerShape(14.dp))
                                .clickable { jumpTo(turn.startMs) }
                                .padding(OsSpacing.md),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OsStatusPill("گویندهٔ ${OsNumbers.count(turn.speakerIndex + 1)}")
                            Text(
                                OsBidiText.isolateLtr(
                                    "${formatTimestamp(turn.startMs)} → ${formatTimestamp(turn.endMs)}"
                                ),
                                color = OsPalette.accent,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${OsNumbers.count(turn.cueIndices.size)} دیالوگ",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
                item { OsSectionHeader("ادغام زیرنویس دوم", eyebrow = "ابزار") }
                item {
                    StudioCard {
                        Text(
                            "یک فایل SRT یا VTT دوم را با جابه‌جایی زمانی دلخواه به همین متن اضافه کن. " +
                                "زیرنویس‌های هم‌زمان (مثلاً دوزبانه) حفظ می‌شوند و فقط ردیف‌های کاملاً یکسان حذف می‌شوند.",
                            color = OsPalette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = mergeOffsetDraft,
                            onValueChange = { mergeOffsetDraft = it.filter { character -> character.isDigit() || character == '-' } },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("جابه‌جایی فایل دوم (میلی‌ثانیه)") },
                            supportingText = { Text("مثبت = دیرتر، منفی = زودتر") }
                        )
                        OutlinedButton(
                            onClick = { mergeLauncher.launch(arrayOf("text/*", "application/x-subrip")) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("انتخاب فایل دوم و ادغام") }
                        mergeError?.let { message ->
                            Text(message, color = OsPalette.error, style = MaterialTheme.typography.bodySmall)
                        }
                        mergeNotice?.let { message ->
                            Text(message, color = OsPalette.success, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QualitySummaryCard(report: SubtitleQualityReport) {
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                OsNumbers.percent(report.readabilityScore),
                color = if (report.readabilityScore >= 75) OsPalette.success else OsPalette.warning,
                style = MaterialTheme.typography.headlineSmall
            )
            Column(Modifier.weight(1f)) {
                Text("امتیاز خوانایی", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text(
                    "امتیاز از تعداد خطاها، هشدارها و اطلاع‌ها کم می‌شود؛ معیار مقایسه است، نه نمرهٔ رسمی.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.md)) {
            QualityMetric("دیالوگ", OsNumbers.count(report.cueCount), Modifier.weight(1f))
            QualityMetric("میانگین نویسه/ثانیه", formatDecimal(report.averageCharactersPerSecond, 1), Modifier.weight(1f))
            QualityMetric("بیشینه", formatDecimal(report.maxCharactersPerSecond, 1), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.md)) {
            QualityMetric("خطا", OsNumbers.count(report.errorCount), Modifier.weight(1f))
            QualityMetric("هشدار", OsNumbers.count(report.warningCount), Modifier.weight(1f))
            QualityMetric("اطلاع", OsNumbers.count(report.infoCount), Modifier.weight(1f))
        }
    }
}

@Composable
private fun QualityMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, color = OsPalette.accent, style = MaterialTheme.typography.titleMedium)
        Text(label, color = OsPalette.textMuted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SeverityChip(label: String, selected: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
        Text(
            label,
            color = if (selected) OsPalette.accent else OsPalette.textMuted,
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
private fun IssueRow(issue: SubtitleIssue, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(OsPalette.card, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(OsSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                issueKindLabel(issue.kind),
                color = when (issue.severity) {
                    SubtitleIssueSeverity.ERROR -> OsPalette.error
                    SubtitleIssueSeverity.WARNING -> OsPalette.warning
                    SubtitleIssueSeverity.INFO -> OsPalette.textSecondary
                },
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                issueDetail(issue),
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall
            )
        }
        Text(
            OsBidiText.isolateLtr(formatTimestamp(issue.startMs)),
            color = OsPalette.accent,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun GlossaryRow(entry: GlossaryEntry, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(OsPalette.card, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(OsSpacing.md),
        verticalArrangement = Arrangement.spacedBy(OsSpacing.xs)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(entry.term, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
            OsStatusPill("${OsNumbers.count(entry.frequency)} بار")
        }
        entry.occurrences.firstOrNull()?.let { occurrence ->
            Text(
                "${OsBidiText.isolateLtr(formatTimestamp(occurrence.startMs))} • ${occurrence.context}",
                color = OsPalette.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun issueKindLabel(kind: SubtitleIssueKind): String = when (kind) {
    SubtitleIssueKind.OVERLAP -> "همپوشانی زمانی"
    SubtitleIssueKind.LONG_GAP -> "سکوت طولانی بین دیالوگ‌ها"
    SubtitleIssueKind.TOO_SHORT -> "مدت کوتاه‌تر از حد"
    SubtitleIssueKind.TOO_LONG -> "مدت بلندتر از حد"
    SubtitleIssueKind.TOO_FAST -> "سرعت خواندن بیش از حد"
    SubtitleIssueKind.TOO_SLOW -> "سرعت خواندن بسیار کم"
    SubtitleIssueKind.LINE_TOO_LONG -> "خط بلندتر از حد"
    SubtitleIssueKind.TOO_MANY_LINES -> "تعداد خط بیش از حد"
    SubtitleIssueKind.DUPLICATE_TEXT -> "متن تکراری پشت‌سرهم"
    SubtitleIssueKind.EMPTY_TEXT -> "متن خالی"
}

private fun issueDetail(issue: SubtitleIssue): String = when (issue.kind) {
    SubtitleIssueKind.OVERLAP -> "همپوشانی ${formatDecimal(issue.measured / 1000.0, 1)} ثانیه"
    SubtitleIssueKind.LONG_GAP -> "فاصلهٔ ${formatDecimal(issue.measured / 1000.0, 1)} ثانیه"
    SubtitleIssueKind.TOO_SHORT -> "مدت ${formatDecimal(issue.measured / 1000.0, 1)} ثانیه؛ حد ${formatDecimal(issue.threshold / 1000.0, 1)}"
    SubtitleIssueKind.TOO_LONG -> "مدت ${formatDecimal(issue.measured / 1000.0, 1)} ثانیه؛ حد ${formatDecimal(issue.threshold / 1000.0, 1)}"
    SubtitleIssueKind.TOO_FAST, SubtitleIssueKind.TOO_SLOW ->
        "${formatDecimal(issue.measured, 1)} نویسه/ثانیه؛ حد ${formatDecimal(issue.threshold, 1)}"
    SubtitleIssueKind.LINE_TOO_LONG ->
        "${OsNumbers.count(issue.measured.toInt())} نویسه در خط؛ حد ${OsNumbers.count(issue.threshold.toInt())}"
    SubtitleIssueKind.TOO_MANY_LINES ->
        "${OsNumbers.count(issue.measured.toInt())} خط؛ حد ${OsNumbers.count(issue.threshold.toInt())}"
    SubtitleIssueKind.DUPLICATE_TEXT -> "متن این دیالوگ با دیالوگ قبلی یکسان است"
    SubtitleIssueKind.EMPTY_TEXT -> "این دیالوگ متنی ندارد"
}

private fun formatDecimal(value: Double, digits: Int): String =
    OsNumbers.toPersian(String.format(Locale.US, "%.${digits}f", value)).replace('.', '٫')
