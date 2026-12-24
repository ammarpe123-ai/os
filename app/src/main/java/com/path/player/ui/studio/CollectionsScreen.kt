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
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsSpacing
import com.path.player.library.LibraryVideo
import com.path.player.studio.LocalMediaMetadata
import com.path.player.studio.SmartCollection
import com.path.player.studio.SmartCollectionRule
import com.path.player.studio.SmartCollections
import com.path.player.studio.StudioStore
import com.path.player.studio.formatTimestamp
import com.path.player.ui.LibraryUiState
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsStatusPill

@Composable
internal fun CollectionsScreen(
    state: LibraryUiState,
    metadata: Map<String, LocalMediaMetadata>,
    userCollections: List<SmartCollection>,
    store: StudioStore,
    onPlay: (LibraryVideo) -> Unit,
    onChanged: () -> Unit,
    onBack: () -> Unit
) {
    var selectedId by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    var newRule by remember { mutableStateOf(SmartCollectionRule.UNFINISHED) }
    var error by remember { mutableStateOf<String?>(null) }
    val allCollections = SmartCollections.builtIn + userCollections
    val selected = allCollections.firstOrNull { it.id == selectedId }
    val selectedVideos = remember(selected, state.videos, state.history, state.favorites, metadata) {
        selected?.let {
            SmartCollections.evaluate(
                it.rule,
                state.videos,
                state.history,
                state.favorites,
                metadata
            )
        } ?: emptyList()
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
        item { Os6PageHeader(eyebrow = OsIdentity.EYEBROW_STUDIO, title = "مجموعه‌های هوشمند", subtitle = "قواعد محلی روی کتابخانه، بدون هوش مصنوعی یا سرور", onBack = onBack) }
        if (state.videos.isEmpty()) {
            item { StudioEmpty("کتابخانه خالی است؛ ابتدا ویدیوها را اسکن کن.") }
        } else {
            item {
                StudioCard {
                    Text("مجموعه‌های آماده", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    allCollections.forEach { collection ->
                        val count = SmartCollections.evaluate(
                            collection.rule,
                            state.videos,
                            state.history,
                            state.favorites,
                            metadata
                        ).size
                        val isSelected = collection.id == selectedId
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .background(
                                    if (isSelected) OsPalette.accentContainer else OsPalette.surface,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedId = if (isSelected) null else collection.id }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Bookmarks, contentDescription = null, tint = OsPalette.accent)
                            Spacer(Modifier.width(OsSpacing.sm))
                            Column(Modifier.weight(1f)) {
                                Text(collection.name, color = OsPalette.textPrimary, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${count} ویدیو • ${ruleLabel(collection.rule)}",
                                    color = OsPalette.textMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (collection.id !in SmartCollections.builtIn.map { it.id }) {
                                TextButton(onClick = {
                                    store.deleteUserCollection(collection.id)
                                    if (selectedId == collection.id) selectedId = null
                                    onChanged()
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = OsPalette.error)
                                }
                            }
                            OsStatusPill(OsNumbers.count(count))
                        }
                    }
                }
            }
            if (selected != null) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            selected.name,
                            color = OsPalette.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${OsNumbers.count(selectedVideos.size)} مورد",
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                if (selectedVideos.isEmpty()) {
                    item { StudioEmpty("با قاعدهٔ فعلی، موردی پیدا نشد.") }
                } else {
                    items(selectedVideos, key = { it.uri }) { video ->
                        val history = state.history.firstOrNull { it.uri == video.uri }
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .background(OsPalette.card, RoundedCornerShape(14.dp))
                                .clickable { onPlay(video) }
                                .padding(OsSpacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OsSpacing.xxs)) {
                                Text(
                                    video.displayName,
                                    color = OsPalette.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    buildString {
                                        append(OsNumbers.size(video.sizeBytes))
                                        history?.let {
                                            append(" • ادامه از ")
                                            append(formatTimestamp(it.lastPositionMs))
                                        }
                                    },
                                    color = OsPalette.textMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text("پخش", color = OsPalette.accent, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            item {
                StudioCard {
                    Text("ساخت مجموعهٔ شخصی", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it.take(48) },
                        label = { Text("نام مجموعه") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmartCollectionRule.entries.forEach { rule ->
                            FilterChip(
                                selected = newRule == rule,
                                onClick = { newRule = rule },
                                label = { Text(ruleLabel(rule)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = OsPalette.accentContainer,
                                    selectedLabelColor = OsPalette.accent,
                                    labelColor = OsPalette.textSecondary
                                )
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val name = newName.trim()
                            if (name.isBlank()) {
                                error = "نام مجموعه نمی‌تواند خالی باشد."
                            } else if (allCollections.any { it.name.equals(name, ignoreCase = true) }) {
                                error = "مجموعه‌ای با این نام از قبل وجود دارد."
                            } else {
                                store.saveUserCollection(
                                    SmartCollection(
                                        id = "user-${System.currentTimeMillis()}",
                                        name = name,
                                        rule = newRule
                                    )
                                )
                                newName = ""
                                error = null
                                onChanged()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
                    ) { Text("ذخیرهٔ مجموعه") }
                }
            }
        }
        error?.let { message ->
            item { Text(message, color = OsPalette.error, style = MaterialTheme.typography.bodySmall) }
        }
        item {
            Text(
                "قواعد کاملاً محلی‌اند: ناتمام از تاریخچه، علاقه‌مندی از نشان‌ها، آموزشی از فرادادهٔ کاربر یا نام فایل، و فایل حجیم از حجم واقعی.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private fun ruleLabel(rule: SmartCollectionRule): String = when (rule) {
    SmartCollectionRule.UNFINISHED -> "ناتمام"
    SmartCollectionRule.FAVORITES -> "علاقه‌مندی"
    SmartCollectionRule.RECENTLY_ADDED -> "تازه"
    SmartCollectionRule.EDUCATIONAL -> "آموزشی"
    SmartCollectionRule.SERIES -> "سریال"
    SmartCollectionRule.MOVIES -> "فیلم"
    SmartCollectionRule.LARGE_FILES -> "حجیم"
}
