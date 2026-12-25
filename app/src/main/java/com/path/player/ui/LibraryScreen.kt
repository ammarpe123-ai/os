package com.path.player.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyColumnItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.designsystem.LocalOsDensity
import com.path.player.designsystem.OsAppearance
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsSpacing
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsLibraryView
import com.path.player.designsystem.OsPalette
import com.path.player.library.ClassifiedLibraryVideo
import com.path.player.library.DuplicateDetector
import com.path.player.library.LibraryResultPaging
import com.path.player.library.LibraryVideo
import com.path.player.library.MediaTitleParser
import com.path.player.library.NextEpisodeSuggestion
import com.path.player.library.SeriesModel
import com.path.player.library.SeriesProgressResolver
import com.path.player.library.SeriesSeasonGroup
import com.path.player.ui.components.Aurora3Menu
import com.path.player.ui.components.Aurora3MenuItem
import com.path.player.ui.components.OsEmptyState
import com.path.player.ui.components.OsErrorCard
import com.path.player.ui.components.OsFilterChip
import com.path.player.ui.components.OsInputField
import com.path.player.ui.components.OsLoadingCard
import com.path.player.ui.components.OsMediaGridCard
import com.path.player.ui.components.OsMediaListRow
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsSelectionBar
import com.path.player.ui.aurora2.AuroraLibraryEmptyAction
import com.path.player.ui.aurora2.AuroraLibraryLayout
import com.path.player.ui.aurora2.AuroraLibraryModel
import com.path.player.ui.aurora2.AuroraHomeStat
import com.path.player.ui.aurora2.AuroraHomeStatKind
import com.path.player.ui.components.AuroraEmptyState
import com.path.player.ui.components.AuroraStatStrip
import com.path.player.ui.components.formatFileSize
import com.path.player.ui.components.progressFraction

@Composable
internal fun LibraryScreen(
    state: LibraryUiState,
    appearance: OsAppearance,
    onAppearanceChange: (OsAppearance) -> Unit,
    onPlay: (LibraryVideo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSetFavorite: (Set<String>, Boolean) -> Unit,
    onAddToPlaylist: (LibraryVideo) -> Unit,
    onAddVideosToPlaylist: (String, List<String>) -> Unit,
    onScanDevice: () -> Unit,
    onChooseFolder: () -> Unit,
    onRescanFolder: () -> Unit,
    onClearFolder: () -> Unit,
    onOpenFolders: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalOsDensity.current
    val padding = OsDimens.screenPadding(density)
    val gap = OsDimens.cardGap(density)

    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(LibraryFilter.ALL) }
    var sort by rememberSaveable { mutableStateOf(LibrarySort.NEWEST) }
    var direction by rememberSaveable { mutableStateOf(SortDirection.DESCENDING) }
    var visibleCount by remember(query, filter, sort, direction) { mutableIntStateOf(LibraryResultPaging.PAGE_SIZE) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedUris by remember { mutableStateOf(setOf<String>()) }
    var playlistPickerOpen by remember { mutableStateOf(false) }

    val classified = remember(state.videos) {
        state.videos.map { video ->
            // MediaTitleParser handles the common scene spellings; SeriesModel.refine adds
            // Persian/Arabic-digit markers it cannot read, so a Persian release name lands in the
            // series view instead of being misfiled as a movie.
            val parsed = MediaTitleParser.parse(video.displayName)
            ClassifiedLibraryVideo(video, SeriesModel.refine(parsed, video.displayName, video.relativePath))
        }
    }
    // Duplicates describe the whole library: gating this on the active filter made the
    // DUPLICATES chip read zero until the user had already selected that filter.
    val duplicateGroups = remember(state.videos) { DuplicateDetector.findGroups(state.videos) }
    val duplicateUris = remember(state.videos) { AuroraLibraryModel.duplicateUris(state.videos) }
    // Normalized search text is precomputed once per library snapshot; keystrokes reuse it.
    val browseIndex = remember(classified) { LibraryBrowseModel.index(classified) }
    val filtered = remember(browseIndex, query, filter, sort, direction, state.favorites, duplicateUris) {
        browseIndex.apply(
            query = query,
            filter = filter,
            sort = sort,
            direction = direction,
            favorites = state.favorites,
            duplicateUris = duplicateUris
        )
    }
    val seriesGroups = remember(filtered, filter) {
        if (filter == LibraryFilter.SERIES) SeriesModel.groupSeries(filtered) else emptyList()
    }
    val nextEpisode = remember(classified, state.history) {
        SeriesProgressResolver.suggestions(classified, state.history)
            .associateBy { it.seriesTitle.lowercase(java.util.Locale.ROOT) }
    }
    val progressByUri = remember(state.history) { state.history.associateBy { it.uri } }
    val isListView = appearance.libraryView == OsLibraryView.LIST
    val libraryUris = remember(state.videos) { state.videos.mapTo(HashSet()) { it.uri } }

    LaunchedEffect(libraryUris) {
        // A rescan can remove a selected file; a bulk favourite/playlist action must not carry
        // a URI that no longer resolves. The folder detail screen already enforces this.
        val pruned = LibraryBrowseModel.pruneSelection(selectedUris, libraryUris)
        if (pruned != selectedUris) selectedUris = pruned
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val layout = if (isListView) AuroraLibraryLayout.LIST else AuroraLibraryLayout.GRID
        val columns = AuroraLibraryModel.columns(maxWidth.value.toInt(), density, layout)
        val presentation = AuroraLibraryModel.presentation(
            totalCount = state.videos.size,
            resultCount = filtered.size,
            entries = classified,
            query = query,
            sort = sort,
            direction = direction,
            layout = layout,
            columns = columns,
            favorites = state.favorites,
            duplicateUris = duplicateUris,
            selectedCount = selectedUris.size,
            isScanning = state.isDeviceScanning,
            isIndexLoading = state.isDeviceIndexLoading,
            selectionMode = selectionMode,
            deviceAccessGranted = state.deviceAccessGranted,
            hasFolderSelected = state.folderSelected
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = padding, end = padding, top = 14.dp, bottom = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            if (state.videos.isNotEmpty()) {
                fullWidth {
                    AuroraStatStrip(
                        stats = listOf(
                            AuroraHomeStat(AuroraHomeStatKind.VIDEOS, OsNumbers.count(state.videos.size), "ویدیو"),
                            AuroraHomeStat(AuroraHomeStatKind.MOVIES, OsNumbers.count(presentation.kindCounts.movies), "فیلم"),
                            AuroraHomeStat(AuroraHomeStatKind.EPISODES, OsNumbers.count(presentation.kindCounts.episodes), "قسمت"),
                            AuroraHomeStat(AuroraHomeStatKind.FAVORITES, OsNumbers.count(state.favoriteVideos.size), "علاقه‌مندی")
                        )
                    )
                }
            }

            if (state.isDeviceIndexLoading) {
                fullWidth { OsLoadingCard("در حال بازیابی فهرست ذخیره‌شده…") }
            }
            if (state.deviceErrorMessage != null) {
                fullWidth { OsErrorCard(state.deviceErrorMessage, actionLabel = "تلاش دوباره", onAction = onScanDevice) }
            }
            if (state.folderErrorMessage != null) {
                fullWidth { OsErrorCard(state.folderErrorMessage, actionLabel = "بازخوانی پوشه", onAction = onRescanFolder) }
            }
            if (state.storageStatus != null) {
                fullWidth {
                    Text(state.storageStatus, color = OsPalette.accent, style = MaterialTheme.typography.bodySmall)
                }
            }

            if (presentation.emptyStateVisible) {
                fullWidth {
                    AuroraEmptyState(
                        icon = Icons.Outlined.VideoLibrary,
                        title = presentation.emptyTitle,
                        message = presentation.emptyMessage,
                        actionLabel = presentation.emptyAction,
                        onAction = {
                            when (presentation.emptyActionKind) {
                                AuroraLibraryEmptyAction.CHOOSE_FOLDER -> onChooseFolder()
                                AuroraLibraryEmptyAction.SCAN_DEVICE -> onScanDevice()
                                AuroraLibraryEmptyAction.NONE -> Unit
                            }
                        },
                        secondaryLabel = "مدیریت پوشه‌ها",
                        onSecondary = onOpenFolders
                    )
                }
            } else if (state.videos.isNotEmpty()) {
                fullWidth {
                    OsInputField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "جست‌وجو در نام فیلم و سریال",
                        leadingIcon = Icons.Outlined.Search,
                        trailing = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Outlined.Clear, contentDescription = "پاک‌کردن جست‌وجو", tint = OsPalette.textMuted)
                                }
                            }
                        } else null
                    )
                }
                fullWidth {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        presentation.chips.forEach { chip ->
                            OsFilterChip(
                                text = "${chip.label} • ${OsNumbers.count(chip.count)}",
                                selected = filter == chip.filter,
                                onClick = { filter = chip.filter; selectedUris = emptySet() }
                            )
                        }
                    }
                    if (filter == LibraryFilter.DUPLICATES) {
                        Text(
                            if (duplicateGroups.isEmpty()) {
                                "فایل تکراری پیدا نشد."
                            } else {
                                val reclaimable = duplicateGroups.sumOf { it.reclaimableBytes }
                                "${OsNumbers.count(duplicateGroups.size)} گروه تکراری • حدود ${formatFileSize(reclaimable)} قابل آزادسازی با حذف نسخه‌های اضافه"
                            },
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = OsSpacing.xs)
                        )
                        duplicateGroups.take(3).forEach { group ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        group.videos.first().displayName,
                                        color = OsPalette.textPrimary,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${OsNumbers.count(group.videos.size)} نسخه • ${formatFileSize(group.reclaimableBytes)} قابل آزادسازی",
                                        color = OsPalette.textMuted,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                TextButton(onClick = { onPlay(group.videos.first()) }) {
                                    Text("پخش", color = OsPalette.accent)
                                }
                            }
                        }
                        if (duplicateGroups.isNotEmpty()) {
                            Text(
                                "هیچ فایلی خودکار حذف نمی‌شود؛ فقط حجم و نام یکسان گزارش می‌شود.",
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
                fullWidth {
                    OsSpatialSurface(
                        shape = MaterialTheme.shapes.small,
                        depth = OsDepth.BASE,
                        color = OsPalette.surface.copy(alpha = if (OsPalette.isDark) 0.72f else 0.92f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                TextButton(onClick = { sortMenuOpen = true }) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.Sort,
                                        contentDescription = null,
                                        tint = OsPalette.auroraIce,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(presentation.sortLabel, color = OsPalette.textSecondary)
                                }
                                Aurora3Menu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                                    LibrarySort.entries.forEach { entry ->
                                        Aurora3MenuItem(
                                            text = entry.label,
                                            selected = entry == sort,
                                            onClick = {
                                                sort = entry
                                                sortMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = {
                                direction = if (direction == SortDirection.DESCENDING) {
                                    SortDirection.ASCENDING
                                } else {
                                    SortDirection.DESCENDING
                                }
                            }) {
                                Icon(
                                    if (direction == SortDirection.DESCENDING) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                                    contentDescription = "جهت ${presentation.directionLabel}",
                                    tint = OsPalette.textMuted
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                presentation.resultSummary,
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (presentation.selectionToggleVisible) {
                                IconButton(onClick = {
                                    selectionMode = !selectionMode
                                    if (!selectionMode) selectedUris = emptySet()
                                }) {
                                    Icon(
                                        Icons.Outlined.SelectAll,
                                        contentDescription = if (selectionMode) "خروج از حالت انتخاب" else "انتخاب چندگانه",
                                        tint = if (selectionMode) OsPalette.accent else OsPalette.textMuted
                                    )
                                }
                            }
                            IconButton(onClick = {
                                onAppearanceChange(
                                    appearance.copy(
                                        libraryView = if (isListView) OsLibraryView.GRID else OsLibraryView.LIST
                                    )
                                )
                            }) {
                                Icon(
                                    if (isListView) Icons.Outlined.GridView else Icons.AutoMirrored.Outlined.ViewList,
                                    contentDescription = if (isListView) "نمای شبکه‌ای" else "نمای فهرست",
                                    tint = OsPalette.accent
                                )
                            }
                        }
                    }
                }

                if (presentation.selectionBarVisible) {
                    fullWidth {
                        OsSelectionBar(
                            count = selectedUris.size,
                            onClose = { selectionMode = false; selectedUris = emptySet() }
                        ) {
                            IconButton(onClick = {
                                // Select exactly what this view renders. In series mode the rows are
                                // grouped seasons, so the flat page slice would also select videos
                                // the user cannot see.
                                selectedUris = if (filter == LibraryFilter.SERIES) {
                                    seriesGroups.take(visibleCount)
                                        .flatMap { group -> group.episodes }
                                        .map { it.video.uri }
                                        .toSet()
                                } else {
                                    filtered.take(visibleCount).map { it.video.uri }.toSet()
                                }
                            }) {
                                Icon(Icons.Outlined.SelectAll, contentDescription = "انتخاب همهٔ نتایج", tint = OsPalette.textPrimary)
                            }
                            IconButton(
                                onClick = { onSetFavorite(selectedUris, true) },
                                enabled = selectedUris.isNotEmpty()
                            ) {
                                Icon(Icons.Outlined.Favorite, contentDescription = "افزودن به علاقه‌مندی‌ها", tint = OsPalette.textPrimary)
                            }
                            IconButton(
                                onClick = { onSetFavorite(selectedUris, false) },
                                enabled = selectedUris.isNotEmpty()
                            ) {
                                Icon(Icons.Outlined.FavoriteBorder, contentDescription = "حذف از علاقه‌مندی‌ها", tint = OsPalette.textPrimary)
                            }
                            IconButton(
                                onClick = { playlistPickerOpen = true },
                                enabled = selectedUris.isNotEmpty() && state.playlists.isNotEmpty()
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, contentDescription = "افزودن به فهرست پخش", tint = OsPalette.textPrimary)
                            }
                        }
                    }
                }

                if (presentation.noResultsVisible) {
                    fullWidth {
                        AuroraEmptyState(
                            icon = Icons.Outlined.FilterList,
                            title = "نتیجه‌ای پیدا نشد",
                            message = AuroraLibraryModel.noResultsCopy(query),
                            actionLabel = "پاک‌کردن فیلترها",
                            onAction = {
                                query = ""
                                filter = LibraryFilter.ALL
                            }
                        )
                    }
                } else if (filter == LibraryFilter.SERIES) {
                    items(seriesGroups.take(visibleCount), key = { it.key }, span = { GridItemSpan(maxLineSpan) }) { group ->
                        SeriesGroupCard(
                            group = group,
                            nextSuggestion = nextEpisode[group.title.lowercase(java.util.Locale.ROOT)]
                                ?.takeIf { it.nextEpisode.parsed.season == group.season },
                            favorites = state.favorites,
                            progressByUri = progressByUri,
                            selectionMode = selectionMode,
                            selectedUris = selectedUris,
                            onToggleSelection = { uri -> selectedUris = LibraryBrowseModel.toggleSelection(selectedUris, uri) },
                            onPlay = onPlay,
                            onToggleFavorite = onToggleFavorite,
                            onAddToPlaylist = onAddToPlaylist
                        )
                    }
                    if (seriesGroups.size > visibleCount) {
                        fullWidth {
                            TextButton(
                                onClick = {
                                    visibleCount = LibraryResultPaging.nextVisibleCount(visibleCount, seriesGroups.size)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("نمایش فصل‌های بیشتر", color = OsPalette.accent) }
                        }
                    }
                } else if (isListView) {
                    items(filtered.take(visibleCount), key = { it.video.uri }, span = { GridItemSpan(maxLineSpan) }) { entry ->
                        val history = progressByUri[entry.video.uri]
                        OsMediaListRow(
                            video = entry.video,
                            progressFraction = history?.let { progressFraction(it.lastPositionMs, it.durationMs) } ?: 0f,
                            isFavorite = entry.video.uri in state.favorites,
                            onClick = { onPlay(entry.video) },
                            onToggleFavorite = { onToggleFavorite(entry.video.uri) },
                            onAddToPlaylist = { onAddToPlaylist(entry.video) },
                            trailingLabel = entry.parsed.episodeLabel(),
                            selectionMode = selectionMode,
                            isSelected = entry.video.uri in selectedUris,
                            onToggleSelection = { selectedUris = LibraryBrowseModel.toggleSelection(selectedUris, entry.video.uri) }
                        )
                    }
                    if (filtered.size > visibleCount) {
                        fullWidth {
                            TextButton(
                                onClick = { visibleCount = LibraryResultPaging.nextVisibleCount(visibleCount, filtered.size) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("نمایش نتایج بیشتر", color = OsPalette.accent) }
                        }
                    }
                } else {
                    items(filtered.take(visibleCount), key = { it.video.uri }) { entry ->
                        val history = progressByUri[entry.video.uri]
                        OsMediaGridCard(
                            video = entry.video,
                            progressFraction = history?.let { progressFraction(it.lastPositionMs, it.durationMs) } ?: 0f,
                            isFavorite = entry.video.uri in state.favorites,
                            onClick = { onPlay(entry.video) },
                            onToggleFavorite = { onToggleFavorite(entry.video.uri) },
                            onAddToPlaylist = { onAddToPlaylist(entry.video) },
                            selectionMode = selectionMode,
                            isSelected = entry.video.uri in selectedUris,
                            onToggleSelection = { selectedUris = LibraryBrowseModel.toggleSelection(selectedUris, entry.video.uri) },
                            badge = entry.parsed.episodeLabel()
                        )
                    }
                    if (filtered.size > visibleCount) {
                        fullWidth {
                            TextButton(
                                onClick = { visibleCount = LibraryResultPaging.nextVisibleCount(visibleCount, filtered.size) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("نمایش نتایج بیشتر", color = OsPalette.accent) }
                        }
                    }
                }
            }

            fullWidth {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = OsSpacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)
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
            fullWidth {
                Text(
                    "فایل‌های خصوصی برنامه و رسانه‌های ثبت‌نشده ممکن است در اسکن دستگاه دیده نشوند. برای دسترسی مستقیم، پوشه را انتخاب کن.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }

    if (playlistPickerOpen) {
        OsPlaylistPickerDialog(
            title = "افزودن ${OsNumbers.count(selectedUris.size)} ویدیو به فهرست",
            subtitle = null,
            playlists = state.playlists,
            onDismiss = { playlistPickerOpen = false },
            onSelect = { playlistId ->
                onAddVideosToPlaylist(playlistId, selectedUris.toList())
                playlistPickerOpen = false
                selectionMode = false
                selectedUris = emptySet()
            }
        )
    }
}

@Composable
private fun LibraryStatPill(label: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(OsPalette.surface.copy(alpha = 0.5f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(OsPalette.accent))
        Text(label, color = OsPalette.textPrimary, style = MaterialTheme.typography.labelSmall)
    }
}

/** Adds a full-line item to a LazyVerticalGrid without repeating the span lambda. */
private fun androidx.compose.foundation.lazy.grid.LazyGridScope.fullWidth(
    content: @Composable () -> Unit
) {
    item(span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
internal fun SeriesGroupCard(
    group: SeriesSeasonGroup,
    nextSuggestion: NextEpisodeSuggestion?,
    favorites: Set<String>,
    progressByUri: Map<String, MediaLibraryEntry>,
    selectionMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelection: (String) -> Unit,
    onPlay: (LibraryVideo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (LibraryVideo) -> Unit
) {
    var expanded by remember(group.key) { mutableStateOf(false) }
    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Column(Modifier.padding(OsSpacing.md), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        group.title,
                        color = OsPalette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "فصل ${OsNumbers.count(group.season)} • ${OsNumbers.count(group.episodes.size)} قسمت • ${if (expanded) "بستن" else "نمایش قسمت‌ها"}",
                        color = OsPalette.accent,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (nextSuggestion != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = OsPalette.accentContainer
                ) {
                    TextButton(
                        onClick = { onPlay(nextSuggestion.nextEpisode.video) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "ادامهٔ تماشا: قسمت ${OsBidiText.isolateLtr("${nextSuggestion.nextEpisode.parsed.episode}")}",
                            color = OsPalette.accent
                        )
                    }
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
                        trailingLabel = episode.parsed.episodeLabel(),
                        selectionMode = selectionMode,
                        isSelected = episode.video.uri in selectedUris,
                        onToggleSelection = { onToggleSelection(episode.video.uri) }
                    )
                }
            }
        }
    }
}

/**
 * Series-first browse surface for the library hub. Grouping comes from [SeriesModel]; files that
 * look episodic but cannot be resolved are counted and left out instead of being guessed.
 */
@Composable
internal fun SeriesOverviewScreen(
    state: LibraryUiState,
    onPlay: (LibraryVideo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (LibraryVideo) -> Unit,
    onScanDevice: () -> Unit,
    onRescanFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalOsDensity.current
    val padding = OsDimens.screenPadding(density)
    val gap = OsDimens.cardGap(density)
    val classified = remember(state.videos) {
        state.videos.map { video ->
            ClassifiedLibraryVideo(
                video,
                SeriesModel.refine(
                    MediaTitleParser.parse(video.displayName),
                    video.displayName,
                    video.relativePath
                )
            )
        }
    }
    val groups = remember(classified) { SeriesModel.groupSeries(classified) }
    val ambiguous = remember(classified) { SeriesModel.ambiguousEntries(classified) }
    val progressByUri = remember(state.history) { state.history.associateBy { it.uri } }
    val nextEpisode = remember(classified, state.history) {
        SeriesProgressResolver.suggestions(classified, state.history)
            .associateBy { it.seriesTitle.lowercase(java.util.Locale.ROOT) }
    }
    val seriesCount = remember(groups) { groups.map { it.title.lowercase(java.util.Locale.ROOT) }.distinct().size }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = padding, end = padding, top = 14.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        if (groups.isNotEmpty()) {
            item {
                AuroraStatStrip(
                    stats = listOf(
                        AuroraHomeStat(AuroraHomeStatKind.EPISODES, OsNumbers.count(seriesCount), "سریال"),
                        AuroraHomeStat(
                            AuroraHomeStatKind.VIDEOS,
                            OsNumbers.count(groups.sumOf { it.episodes.size }),
                            "قسمت"
                        )
                    )
                )
            }
        }
        if (state.isDeviceIndexLoading) {
            item { OsLoadingCard("در حال بازیابی فهرست ذخیره‌شده…") }
        }
        state.deviceErrorMessage?.let { message ->
            item { OsErrorCard(message, actionLabel = "تلاش دوباره", onAction = onScanDevice) }
        }
        state.folderErrorMessage?.let { message ->
            item { OsErrorCard(message, actionLabel = "بازخوانی پوشه", onAction = onRescanFolder) }
        }
        if (groups.isEmpty()) {
            item {
                AuroraEmptyState(
                    icon = Icons.Outlined.VideoLibrary,
                    title = "سریالی پیدا نشد",
                    message = "قسمت‌ها وقتی با الگوی S01E02 یا پوشهٔ فصل نام‌گذاری شده باشند اینجا گروه‌بندی می‌شوند. " +
                        "هیچ نام یا شماره‌ای حدس زده نمی‌شود."
                )
            }
        } else {
            lazyColumnItems(groups, key = { it.key }) { group ->
                SeriesGroupCard(
                    group = group,
                    nextSuggestion = nextEpisode[group.title.lowercase(java.util.Locale.ROOT)]
                        ?.takeIf { it.nextEpisode.parsed.season == group.season },
                    favorites = state.favorites,
                    progressByUri = progressByUri,
                    selectionMode = false,
                    selectedUris = emptySet(),
                    onToggleSelection = {},
                    onPlay = onPlay,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = onAddToPlaylist
                )
            }
        }
        if (ambiguous.isNotEmpty()) {
            item {
                Text(
                    "${OsNumbers.count(ambiguous.size)} فایل شبیه قسمت بود اما فصل یا قسمت آن روشن نبود؛ " +
                        "برای جلوگیری از گروه‌بندی اشتباه جدا ماند.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
