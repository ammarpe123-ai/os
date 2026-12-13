package com.path.player.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsPalette
import com.path.player.feature.player.formatPlaybackTime
import com.path.player.library.ClassifiedLibraryVideo
import com.path.player.library.LibraryResultPaging
import com.path.player.library.LibraryVideo
import com.path.player.library.MediaKind
import com.path.player.library.MediaLibraryGrouping
import com.path.player.library.MediaTitleParser
import com.path.player.library.SeriesProgressResolver
import com.path.player.library.normalizeLibrarySearchText
import com.path.player.ui.components.OsEmptyState
import com.path.player.ui.components.OsErrorCard
import com.path.player.ui.components.OsLoadingCard
import com.path.player.ui.components.OsMediaGridCard
import com.path.player.ui.components.OsMediaListRow
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsScreenHeader
import com.path.player.ui.components.progressFraction

private enum class LibraryFilter(val label: String) {
    ALL("همه"),
    MOVIES("فیلم‌ها"),
    SERIES("سریال‌ها"),
    FAVORITES("علاقه‌مندی‌ها")
}

private enum class LibrarySort(val label: String) {
    NEWEST("جدیدترین"),
    NAME("نام"),
    SIZE("حجم")
}

@Composable
internal fun LibraryScreen(
    state: LibraryUiState,
    onPlay: (LibraryVideo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (LibraryVideo) -> Unit,
    onScanDevice: () -> Unit,
    onChooseFolder: () -> Unit,
    onRescanFolder: () -> Unit,
    onClearFolder: () -> Unit,
    onOpenFolders: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }
    var sort by remember { mutableStateOf(LibrarySort.NEWEST) }
    var gridMode by remember { mutableStateOf(true) }
    var visibleCount by remember(query, filter, sort) { mutableIntStateOf(LibraryResultPaging.PAGE_SIZE) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    val classified = remember(state.videos) {
        state.videos.map { ClassifiedLibraryVideo(it, MediaTitleParser.parse(it.displayName)) }
    }
    val searchable = remember(classified) {
        classified.map { entry ->
            entry to normalizeLibrarySearchText("${entry.video.displayName} ${entry.parsed.title}")
        }
    }
    val normalizedQuery = remember(query) { normalizeLibrarySearchText(query) }
    val filtered = remember(searchable, normalizedQuery, filter, sort, state.favorites) {
        val matching = searchable
            .filter { (_, text) -> normalizedQuery.isBlank() || text.contains(normalizedQuery) }
            .map { it.first }
            .filter { entry ->
                when (filter) {
                    LibraryFilter.ALL -> true
                    LibraryFilter.MOVIES -> entry.parsed.kind == MediaKind.MOVIE
                    LibraryFilter.SERIES -> entry.parsed.kind == MediaKind.SERIES_EPISODE
                    LibraryFilter.FAVORITES -> entry.video.uri in state.favorites
                }
            }
        when (sort) {
            LibrarySort.NAME -> matching.sortedBy { it.parsed.title.lowercase(java.util.Locale.ROOT) }
            LibrarySort.SIZE -> matching.sortedByDescending { it.video.sizeBytes }
            LibrarySort.NEWEST -> matching.sortedByDescending { it.video.lastModified }
        }
    }
    val seriesGroups = remember(filtered, filter) {
        if (filter == LibraryFilter.SERIES) MediaLibraryGrouping.groupSeries(filtered) else emptyList()
    }
    val nextEpisode = remember(classified, state.history) {
        SeriesProgressResolver.suggestions(classified, state.history)
            .associateBy { it.seriesTitle.lowercase(java.util.Locale.ROOT) }
    }
    val progressByUri = remember(state.history) {
        state.history.associateBy { it.uri }
    }
    val moviesCount = classified.count { it.parsed.kind == MediaKind.MOVIE }
    val seriesCount = classified.count { it.parsed.kind == MediaKind.SERIES_EPISODE }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding,
            end = OsDimens.screenPadding,
            top = 18.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OsScreenHeader(
                title = "کتابخانه",
                subtitle = if (state.videos.isNotEmpty()) {
                    "${state.videos.size} ویدیو • $moviesCount فیلم • $seriesCount قسمت سریال"
                } else {
                    "همهٔ ویدیوهای در دسترس، در یک جا"
                }
            )
        }

        if (state.isDeviceIndexLoading) {
            item { OsLoadingCard("در حال بازیابی فهرست ذخیره‌شده…") }
        }

        if (state.deviceErrorMessage != null) {
            item { OsErrorCard(state.deviceErrorMessage, actionLabel = "تلاش دوباره", onAction = onScanDevice) }
        }
        if (state.folderErrorMessage != null) {
            item { OsErrorCard(state.folderErrorMessage, actionLabel = "بازخوانی پوشه", onAction = onRescanFolder) }
        }
        if (state.storageStatus != null) {
            item {
                Text(
                    state.storageStatus,
                    color = OsPalette.accent,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                )
            }
        }

        if (state.videos.isEmpty() && !state.isDeviceIndexLoading) {
            item {
                OsEmptyState(
                    icon = Icons.Outlined.VideoLibrary,
                    title = "کتابخانه خالی است",
                    message = if (state.deviceAccessGranted) {
                        "برای پیدا کردن ویدیوهای گوشی، اسکن رسانه را اجرا کن یا یک پوشه انتخاب کن."
                    } else {
                        "OS فقط به ویدیوهایی دسترسی دارد که خودت انتخاب می‌کنی. اجازهٔ رسانه بده یا یک پوشه انتخاب کن."
                    },
                    actionLabel = if (state.deviceAccessGranted) "اسکن ویدیوهای دستگاه" else "اجازه و اسکن دستگاه",
                    onAction = onScanDevice
                )
            }
            item {
                TextButton(onClick = onChooseFolder, modifier = Modifier.fillMaxWidth()) {
                    Text("انتخاب پوشه از حافظه", color = OsPalette.accent)
                }
            }
        } else if (state.videos.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = OsPalette.textMuted) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "پاک‌کردن جست‌وجو", tint = OsPalette.textMuted)
                            }
                        }
                    } else null,
                    placeholder = { Text("جست‌وجو در نام فیلم و سریال", color = OsPalette.textMuted) },
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OsPalette.accent,
                        unfocusedBorderColor = OsPalette.border,
                        focusedTextColor = OsPalette.textPrimary,
                        unfocusedTextColor = OsPalette.textPrimary,
                        cursorColor = OsPalette.accent
                    )
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    LibraryFilter.entries.forEach { entry ->
                        FilterChip(
                            selected = filter == entry,
                            onClick = { filter = entry },
                            label = { Text(entry.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = OsPalette.accentContainer,
                                selectedLabelColor = OsPalette.accent,
                                labelColor = OsPalette.textSecondary,
                                containerColor = Color.Transparent
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = filter == entry,
                                borderColor = OsPalette.border,
                                selectedBorderColor = OsPalette.accent.copy(alpha = 0.5f)
                            )
                        )
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        TextButton(onClick = { sortMenuOpen = true }) {
                            Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = null, tint = OsPalette.textMuted, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(sort.label, color = OsPalette.textSecondary)
                        }
                        DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                            LibrarySort.entries.forEach { entry ->
                                DropdownMenuItem(
                                    text = { Text(entry.label) },
                                    onClick = {
                                        sort = entry
                                        sortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${filtered.size} نتیجه",
                        color = OsPalette.textMuted,
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                    )
                    IconButton(onClick = { gridMode = !gridMode }) {
                        Icon(
                            if (gridMode) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                            contentDescription = if (gridMode) "نمای فهرست" else "نمای شبکه‌ای",
                            tint = OsPalette.accent
                        )
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    OsEmptyState(
                        icon = Icons.Outlined.FilterList,
                        title = "نتیجه‌ای پیدا نشد",
                        message = "جست‌وجو یا فیلتر را تغییر بده.",
                        actionLabel = "پاک‌کردن فیلترها",
                        onAction = {
                            query = ""
                            filter = LibraryFilter.ALL
                        }
                    )
                }
            } else if (filter == LibraryFilter.SERIES) {
                items(seriesGroups.take(visibleCount), key = { it.key }) { group ->
                    SeriesGroupCard(
                        group = group,
                        nextSuggestion = nextEpisode[group.title.lowercase(java.util.Locale.ROOT)]
                            ?.takeIf { it.nextEpisode.parsed.season == group.season },
                        favorites = state.favorites,
                        progressByUri = progressByUri,
                        onPlay = onPlay,
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = onAddToPlaylist
                    )
                }
                if (seriesGroups.size > visibleCount) {
                    item {
                        TextButton(
                            onClick = {
                                visibleCount = LibraryResultPaging.nextVisibleCount(visibleCount, seriesGroups.size)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("نمایش فصل‌های بیشتر", color = OsPalette.accent) }
                    }
                }
            } else if (gridMode) {
                val visible = filtered.take(visibleCount)
                items(visible.chunked(2), key = { pair -> pair.joinToString("|") { it.video.uri } }) { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { entry ->
                            val history = progressByUri[entry.video.uri]
                            OsMediaGridCard(
                                video = entry.video,
                                progressFraction = history?.let { progressFraction(it.lastPositionMs, it.durationMs) } ?: 0f,
                                isFavorite = entry.video.uri in state.favorites,
                                onClick = { onPlay(entry.video) },
                                onToggleFavorite = { onToggleFavorite(entry.video.uri) },
                                onAddToPlaylist = { onAddToPlaylist(entry.video) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (filtered.size > visibleCount) {
                    item {
                        TextButton(
                            onClick = { visibleCount = LibraryResultPaging.nextVisibleCount(visibleCount, filtered.size) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("نمایش نتایج بیشتر", color = OsPalette.accent) }
                    }
                }
            } else {
                items(filtered.take(visibleCount), key = { it.video.uri }) { entry ->
                    val history = progressByUri[entry.video.uri]
                    OsMediaListRow(
                        video = entry.video,
                        progressFraction = history?.let { progressFraction(it.lastPositionMs, it.durationMs) } ?: 0f,
                        isFavorite = entry.video.uri in state.favorites,
                        onClick = { onPlay(entry.video) },
                        onToggleFavorite = { onToggleFavorite(entry.video.uri) },
                        onAddToPlaylist = { onAddToPlaylist(entry.video) },
                        trailingLabel = entry.parsed.episodeLabel()
                    )
                }
                if (filtered.size > visibleCount) {
                    item {
                        TextButton(
                            onClick = { visibleCount = LibraryResultPaging.nextVisibleCount(visibleCount, filtered.size) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("نمایش نتایج بیشتر", color = OsPalette.accent) }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(onClick = onScanDevice) { Text("اسکن دوبارهٔ دستگاه", color = OsPalette.accent) }
                TextButton(onClick = onOpenFolders) { Text("مدیریت پوشه‌ها", color = OsPalette.accent) }
                if (state.folderSelected) {
                    TextButton(onClick = onClearFolder) {
                        Text("قطع دسترسی پوشه", color = OsPalette.error)
                    }
                }
            }
        }
        item {
            Text(
                "فایل‌های خصوصی برنامه و رسانه‌های ثبت‌نشده ممکن است در اسکن دستگاه دیده نشوند. برای دسترسی مستقیم، پوشه را انتخاب کن.",
                color = OsPalette.textMuted,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun SeriesGroupCard(
    group: com.path.player.library.SeriesSeasonGroup,
    nextSuggestion: com.path.player.library.NextEpisodeSuggestion?,
    favorites: Set<String>,
    progressByUri: Map<String, com.path.player.core.model.MediaLibraryEntry>,
    onPlay: (LibraryVideo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (LibraryVideo) -> Unit
) {
    var expanded by remember(group.key) { mutableStateOf(false) }
    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = OsPalette.card),
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(group.title, color = OsPalette.textPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "فصل ${group.season} • ${group.episodes.size} قسمت • ${if (expanded) "بستن" else "نمایش قسمت‌ها"}",
                        color = OsPalette.accent,
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (nextSuggestion != null) {
                androidx.compose.material3.FilledTonalButton(
                    onClick = { onPlay(nextSuggestion.nextEpisode.video) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("ادامهٔ تماشا: قسمت ${nextSuggestion.nextEpisode.parsed.episode}")
                }
            }
            if (expanded) {
                group.episodes.forEach { episode ->
                    val history = progressByUri[episode.video.uri]
                    OsMediaListRow(
                        video = episode.video,
                        progressFraction = history?.let { progressFraction(it.lastPositionMs, it.durationMs) } ?: 0f,
                        isFavorite = episode.video.uri in favorites,
                        onClick = { onPlay(episode.video) },
                        onToggleFavorite = { onToggleFavorite(episode.video.uri) },
                        onAddToPlaylist = { onAddToPlaylist(episode.video) },
                        trailingLabel = episode.parsed.episodeLabel()
                    )
                }
            }
        }
    }
}
