package com.path.player.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpacing
import com.path.player.library.LibraryVideo
import com.path.player.studio.LocalMediaKind
import com.path.player.studio.LocalMediaMetadata
import com.path.player.studio.LocalMetadataRules
import com.path.player.studio.StudioStore
import com.path.player.studio.TitleSource
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsStatusPill

@Composable
internal fun MetadataScreen(
    videos: List<LibraryVideo>,
    selectedVideo: LibraryVideo?,
    onSelectVideo: (LibraryVideo) -> Unit,
    store: StudioStore,
    metadata: Map<String, LocalMediaMetadata>,
    onChanged: () -> Unit,
    onBack: () -> Unit
) {
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val existing = selectedVideo?.let { metadata[it.uri] }
    val parsed = selectedVideo?.let { LocalMetadataRules.resolve(it, existing) }

    var title by remember(selectedVideo?.uri, existing?.updatedAtMs) { mutableStateOf(existing?.userTitle.orEmpty()) }
    var kind by remember(selectedVideo?.uri, existing?.updatedAtMs) { mutableStateOf(existing?.kind) }
    var year by remember(selectedVideo?.uri, existing?.updatedAtMs) { mutableStateOf(existing?.year?.toString().orEmpty()) }
    var genre by remember(selectedVideo?.uri, existing?.updatedAtMs) { mutableStateOf(existing?.genre.orEmpty()) }
    var cast by remember(selectedVideo?.uri, existing?.updatedAtMs) { mutableStateOf(existing?.cast.orEmpty()) }
    var season by remember(selectedVideo?.uri, existing?.updatedAtMs) { mutableStateOf(existing?.season?.toString().orEmpty()) }
    var episode by remember(selectedVideo?.uri, existing?.updatedAtMs) { mutableStateOf(existing?.episode?.toString().orEmpty()) }
    var collection by remember(selectedVideo?.uri, existing?.updatedAtMs) { mutableStateOf(existing?.collection.orEmpty()) }
    var notes by remember(selectedVideo?.uri, existing?.updatedAtMs) { mutableStateOf(existing?.notes.orEmpty()) }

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
        item { Os6PageHeader(eyebrow = OsIdentity.EYEBROW_STUDIO, title = "فرادادهٔ محلی", subtitle = "فقط اطلاعاتی که خودت وارد می‌کنی؛ بدون منبع آنلاین", onBack = onBack) }
        item {
            StudioCard {
                VideoSelector(videos, selectedVideo, onSelectVideo)
                parsed?.let {
                    Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                        OsStatusPill(
                            text = if (it.titleSource == TitleSource.USER) "عنوان کاربر" else "از نام فایل",
                            positive = it.titleSource == TitleSource.USER
                        )
                        OsStatusPill(
                            text = when (it.kind) {
                                LocalMediaKind.MOVIE -> "فیلم"
                                LocalMediaKind.SERIES_EPISODE -> "قسمت سریال"
                                LocalMediaKind.EDUCATIONAL -> "آموزشی/مستند"
                                LocalMediaKind.OTHER -> "سایر"
                            },
                            positive = true
                        )
                    }
                    Text(
                        "تشخیص فعلی: ${it.title}${it.year?.let { year -> " • $year" } ?: ""}",
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        if (selectedVideo == null) {
            item { StudioEmpty("ابتدا یک ویدیو انتخاب کن.") }
        } else {
            item {
                StudioCard {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("عنوان (ورودی کاربر)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("نوع محتوا", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LocalMediaKind.entries.forEach { entry ->
                            FilterChip(
                                selected = kind == entry,
                                onClick = { kind = if (kind == entry) null else entry },
                                label = {
                                    Text(
                                        when (entry) {
                                            LocalMediaKind.MOVIE -> "فیلم"
                                            LocalMediaKind.SERIES_EPISODE -> "سریال"
                                            LocalMediaKind.EDUCATIONAL -> "آموزشی"
                                            LocalMediaKind.OTHER -> "سایر"
                                        }
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = OsPalette.accentContainer,
                                    selectedLabelColor = OsPalette.accent,
                                    labelColor = OsPalette.textSecondary
                                )
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                        OutlinedTextField(
                            value = year,
                            onValueChange = { year = it.filter(Char::isDigit).take(4) },
                            label = { Text("سال") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = genre,
                            onValueChange = { genre = it.take(200) },
                            label = { Text("ژانر") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                        OutlinedTextField(
                            value = season,
                            onValueChange = { season = it.filter(Char::isDigit).take(3) },
                            label = { Text("فصل") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = episode,
                            onValueChange = { episode = it.filter(Char::isDigit).take(4) },
                            label = { Text("قسمت") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = cast,
                        onValueChange = { cast = it.take(1_000) },
                        label = { Text("بازیگران (اختیاری)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = collection,
                        onValueChange = { collection = it.take(120) },
                        label = { Text("مجموعه/کالکشن") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(2_000) },
                        label = { Text("یادداشت شخصی") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                        Button(
                            onClick = {
                                val record = LocalMediaMetadata(
                                    mediaUri = selectedVideo.uri,
                                    userTitle = title.trim().takeIf { it.isNotBlank() },
                                    kind = kind,
                                    year = year.toIntOrNull(),
                                    genre = genre.trim().takeIf { it.isNotBlank() },
                                    cast = cast.trim().takeIf { it.isNotBlank() },
                                    season = season.toIntOrNull(),
                                    episode = episode.toIntOrNull(),
                                    collection = collection.trim().takeIf { it.isNotBlank() },
                                    notes = notes.trim().takeIf { it.isNotBlank() },
                                    updatedAtMs = System.currentTimeMillis()
                                )
                                val problems = LocalMetadataRules.validate(record)
                                if (problems.isNotEmpty()) {
                                    error = problems.joinToString(" ")
                                } else {
                                    runCatching { store.saveMetadata(record) }
                                        .onSuccess {
                                            error = null
                                            notice = "فراداده ذخیره شد."
                                            onChanged()
                                        }
                                        .onFailure { error = it.message }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
                        ) { Text("ذخیرهٔ فراداده") }
                        OutlinedButton(
                            onClick = {
                                store.deleteMetadata(selectedVideo.uri)
                                title = ""
                                kind = null
                                year = ""
                                genre = ""
                                cast = ""
                                season = ""
                                episode = ""
                                collection = ""
                                notes = ""
                                notice = "ویرایش‌های کاربر حذف شد؛ تشخیص نام فایل دوباره اعمال می‌شود."
                                onChanged()
                            }
                        ) { Text("پاک‌کردن ویرایش‌ها") }
                    }
                }
            }
        }
        error?.let { item { Text(it, color = OsPalette.error, style = MaterialTheme.typography.bodySmall) } }
        notice?.let { item { Text(it, color = OsPalette.success, style = MaterialTheme.typography.bodySmall) } }
        item {
            Text(
                "OS هیچ فراداده‌ای را از اینترنت دریافت نمی‌کند. سال، ژانر، بازیگران و مجموعه فقط وقتی منبع «کاربر» نشان می‌دهند که خودت ذخیره کرده باشی.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
