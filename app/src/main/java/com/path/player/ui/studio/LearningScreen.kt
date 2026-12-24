package com.path.player.ui.studio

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpacing
import com.path.player.library.LibraryVideo
import com.path.player.studio.LearningMode
import com.path.player.studio.VideoTranscript
import com.path.player.studio.formatTimestamp
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsStatusPill

/**
 * Learning Mode: flashcards and multiple-choice questions derived deterministically from
 * the existing transcript. Nothing is generated beyond the transcript text.
 */
@Composable
internal fun LearningScreen(
    videos: List<LibraryVideo>,
    transcripts: Map<String, VideoTranscript>,
    onJumpTo: (LibraryVideo, Long) -> Unit,
    onBack: () -> Unit
) {
    val videoByUri = remember(videos) { videos.associateBy { it.uri } }
    var selectedUri by remember { mutableStateOf(transcripts.keys.firstOrNull().orEmpty()) }
    var revealed by remember { mutableStateOf(emptySet<Int>()) }
    var answers by remember { mutableStateOf(emptyMap<Int, Int>()) }
    val transcript = transcripts[selectedUri]
    val deck = remember(transcript) { transcript?.let { LearningMode.build(it) } }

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
                title = "حالت یادگیری",
                subtitle = "کارت مرور و پرسش، فقط از متن زیرنویس موجود",
                onBack = onBack
            )
        }
        if (transcripts.isEmpty()) {
            item {
                StudioEmpty("برای ساخت کارت مرور، ابتدا یک زیرنویس یا رونویسی ذخیره کن.")
            }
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
                                    revealed = emptySet()
                                    answers = emptyMap()
                                }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)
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
            val currentDeck = deck
            if (currentDeck == null || currentDeck.isEmpty) {
                item { StudioEmpty(currentDeck?.summary ?: "متنی برای ساخت کارت انتخاب نشده است.") }
            } else {
                item {
                    Text(
                        currentDeck.summary,
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (currentDeck.keyTerms.isNotEmpty()) {
                    item {
                        StudioCard {
                            Text("واژه‌های کلیدی", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                            Text(
                                currentDeck.keyTerms.take(10).joinToString(" • "),
                                color = OsPalette.accent,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
                item { OsSectionHeader("کارت‌های مرور", eyebrow = "فلش‌کارت‌ها") }
                currentDeck.flashcards.forEachIndexed { index, card ->
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(OsPalette.card, RoundedCornerShape(14.dp))
                                .clickable {
                                    revealed = if (index in revealed) revealed - index else revealed + index
                                }
                                .padding(OsSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "${formatTimestamp(card.startMs)} • ${card.prompt}",
                                color = OsPalette.textPrimary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (index in revealed) {
                                Text(
                                    "پاسخ: ${card.answer}",
                                    color = OsPalette.accent,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            } else {
                                Text(
                                    "برای دیدن پاسخ، ضربه بزن",
                                    color = OsPalette.textMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
                if (currentDeck.quiz.isNotEmpty()) {
                    item { OsSectionHeader("پرسش‌ها", eyebrow = "آزمون") }
                    currentDeck.quiz.forEachIndexed { questionIndex, question ->
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(OsPalette.card, RoundedCornerShape(14.dp))
                                    .padding(OsSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    question.prompt,
                                    color = OsPalette.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                question.options.forEachIndexed { optionIndex, option ->
                                    val selected = answers[questionIndex]
                                    val isCorrect = optionIndex == question.correctIndex
                                    val background = when {
                                        selected == null -> OsPalette.surface
                                        selected == optionIndex && isCorrect -> OsPalette.success.copy(alpha = 0.18f)
                                        selected == optionIndex -> OsPalette.error.copy(alpha = 0.18f)
                                        isCorrect -> OsPalette.success.copy(alpha = 0.10f)
                                        else -> OsPalette.surface
                                    }
                                    Text(
                                        option,
                                        color = OsPalette.textPrimary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(background, RoundedCornerShape(10.dp))
                                            .clickable { answers = answers + (questionIndex to optionIndex) }
                                            .padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
