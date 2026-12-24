package com.path.player.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpacing
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.subtitles.TranslationGlossaryStore
import com.path.player.subtitles.TranslationTerm

/**
 * Local terminology memory editor. Every entry is stored on this device only and is applied
 * when translating subtitles; it never leaves the app and is not synced.
 *
 * When a concrete source/target pair is supplied, new entries are scoped to that pair. Existing
 * unscoped entries keep applying to every pair, so old glossaries remain valid.
 */
@Composable
internal fun TranslationGlossaryEditor(
    modifier: Modifier = Modifier,
    store: TranslationGlossaryStore? = null,
    sourceLanguageTag: String? = null,
    targetLanguageTag: String? = null
) {
    val context = LocalContext.current
    val activeStore = store ?: remember(context) { TranslationGlossaryStore.create(context) }
    var glossary by remember(activeStore) { mutableStateOf(activeStore.load()) }
    var source by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    val sourceTag = TranslationTerm.normalizeTag(sourceLanguageTag)
    val targetTag = TranslationTerm.normalizeTag(targetLanguageTag)
    val pairLabel = if (sourceTag != null && targetTag != null) "$sourceTag→$targetTag" else null

    OsSpatialSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        depth = OsDepth.BASE,
        color = OsPalette.surface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(OsSpacing.md),
            verticalArrangement = Arrangement.spacedBy(OsSpacing.sm)
        ) {
            Text(
                "واژه‌نامهٔ ترجمه (فقط روی این دستگاه)",
                color = OsPalette.textPrimary,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                "نام آدم‌ها، مکان‌ها و اصطلاحات ثابت را اینجا تعیین کن. اگر ترجمهٔ مدل واژهٔ تعیین‌شده را " +
                    "کنار بگذارد، آن دیالوگ به‌جای نمایش نام اشتباه با متن اصلی و هشدار نگه داشته می‌شود." +
                    (pairLabel?.let { " واژه‌های تازه برای جفت‌زبان $it ثبت می‌شوند." } ?: ""),
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = source,
                    onValueChange = { source = it; message = null },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("متن مبدأ") }
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it; message = null },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("ترجمهٔ ثابت") }
                )
            }
            OutlinedButton(
                onClick = {
                    val entry = TranslationTerm(
                        source = source,
                        target = target,
                        sourceLanguageTag = sourceTag,
                        targetLanguageTag = targetTag
                    )
                    if (entry.normalized() == null) {
                        message = "هر دو مقدار لازم است و باید کوتاه‌تر از ۸۰ نویسه و متفاوت باشند."
                    } else {
                        glossary = activeStore.add(entry)
                        source = ""
                        target = ""
                        message = if (glossary.conflicts.isEmpty()) {
                            "ذخیره شد."
                        } else {
                            "ذخیره شد؛ ${glossary.conflicts.size} تعارض واژه گزارش شد و اولین معنی نگه داشته شد."
                        }
                    }
                },
                enabled = source.isNotBlank() && target.isNotBlank()
            ) { Text("افزودن به واژه‌نامه") }
            message?.let {
                Text(it, color = OsPalette.textMuted, style = MaterialTheme.typography.labelSmall)
            }
            if (glossary.conflicts.isNotEmpty()) {
                Text(
                    "تعارض: ${glossary.conflicts.first().source} برای " +
                        "${glossary.conflicts.first().pairLabel} دو ترجمه دارد؛ " +
                        "«${glossary.conflicts.first().keptTarget}» نگه داشته شد.",
                    color = OsPalette.warning,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            if (glossary.entries.isNotEmpty()) {
                glossary.entries.take(5).forEach { entry ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${entry.source} ← ${entry.target}" +
                                (entry.sourceLanguageTag?.let { " ($it→${entry.targetLanguageTag ?: "?"})" } ?: ""),
                            color = OsPalette.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            glossary = activeStore.remove(
                                entry.source,
                                entry.sourceLanguageTag,
                                entry.targetLanguageTag
                            )
                        }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "حذف واژهٔ ${entry.source}",
                                tint = OsPalette.error
                            )
                        }
                    }
                }
                if (glossary.entries.size > 5) {
                    Text(
                        "و ${glossary.entries.size - 5} واژهٔ دیگر…",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
