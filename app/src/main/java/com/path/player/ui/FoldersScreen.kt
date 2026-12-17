package com.path.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.LocalOsDensity
import com.path.player.designsystem.OsAppearance
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsLibraryView
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.library.LibraryVideo
import com.path.player.ui.components.OsEmptyState
import com.path.player.ui.components.OsErrorCard
import com.path.player.ui.components.OsLoadingCard
import com.path.player.ui.components.OsMediaGridCard
import com.path.player.ui.components.OsMediaListRow
import com.path.player.ui.components.OsSectionCard
import com.path.player.ui.components.OsSelectionBar
import com.path.player.ui.components.OsStatusPill
import com.path.player.ui.components.OsTopBar
import com.path.player.ui.components.formatFileSize
import com.path.player.ui.components.progressFraction

@Composable
internal fun FoldersScreen(
    state: LibraryUiState,
    appearance: OsAppearance,
    onAppearanceChange: (OsAppearance) -> Unit,
    onScanDevice: () -> Unit,
    onChooseFolder: () -> Unit,
    onRescanFolder: () -> Unit,
    onClearFolder: () -> Unit,
    onPlay: (LibraryVideo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSetFavorite: (Set<String>, Boolean) -> Unit,
    onAddToPlaylist: (LibraryVideo) -> Unit,
    onAddVideosToPlaylist: (String, List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalOsDensity.current
    val padding = OsDimens.screenPadding(density)
    val gap = OsDimens.cardGap(density)
    val historyByUri = remember(state.history) { state.history.associateBy { it.uri } }

    var selectedFolderKey by rememberSaveable { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf(FolderSort.NAME) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedUris by remember { mutableStateOf(setOf<String>()) }
    var playlistPickerOpen by remember { mutableStateOf(false) }

    val sortedFolders = remember(state.videos, appearance.showHiddenFolders, sort) {
        FolderBrowseModel.sort(
            FolderBrowseModel.group(state.videos, appearance.showHiddenFolders),
            sort
        )
    }
    val allVideosEntry = remember(state.videos) { FolderBrowseModel.allVideosEntry(state.videos) }
    val detail = if (selectedFolderKey == FolderBrowseModel.ALL_VIDEOS_KEY) {
        allVideosEntry
    } else {
        sortedFolders.firstOrNull { it.key == selectedFolderKey }
    }
    val isListView = appearance.libraryView == OsLibraryView.LIST

    LaunchedEffect(selectedFolderKey, sortedFolders) {
        if (selectedFolderKey != null &&
            selectedFolderKey != FolderBrowseModel.ALL_VIDEOS_KEY &&
            detail == null
        ) {
            selectedFolderKey = null
        }
    }

    BackHandler(enabled = selectedFolderKey != null) { selectedFolderKey = null }

    // A selection belongs to one folder; navigating elsewhere must not carry stale URIs
    // into a bulk action against a different folder.
    LaunchedEffect(selectedFolderKey) {
        selectionMode = false
        selectedUris = emptySet()
        playlistPickerOpen = false
    }
    val detailUris = detail?.videos?.mapTo(HashSet()) { it.uri }.orEmpty()
    LaunchedEffect(detailUris) {
        // A rescan can remove a selected file; never carry a stale URI into a bulk action.
        if (selectedUris.any { it !in detailUris }) selectedUris = selectedUris.intersect(detailUris)
    }

    if (detail != null) {
        FolderDetail(
            folder = detail,
            isListView = isListView,
            progressByUri = historyByUri,
            favorites = state.favorites,
            selectionMode = selectionMode,
            selectedUris = selectedUris,
            onToggleSelection = { uri -> selectedUris = LibraryBrowseModel.toggleSelection(selectedUris, uri) },
            onToggleSelectionMode = {
                selectionMode = !selectionMode
                if (!selectionMode) selectedUris = emptySet()
            },
            onToggleView = {
                onAppearanceChange(
                    appearance.copy(
                        libraryView = if (isListView) OsLibraryView.GRID else OsLibraryView.LIST
                    )
                )
            },
            onSelectAll = { selectedUris = detail.videos.map { it.uri }.toSet() },
            onCloseSelection = { selectionMode = false; selectedUris = emptySet() },
            onSetFavorite = onSetFavorite,
            onOpenPlaylistPicker = { playlistPickerOpen = true },
            onBack = { selectedFolderKey = null },
            onPlay = onPlay,
            onToggleFavorite = onToggleFavorite,
            onAddToPlaylist = onAddToPlaylist
        )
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
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = padding, end = padding, top = 14.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        item {
            OsTopBar(title = "پوشه‌ها و حافظه", subtitle = "دسترسی رسانه را شفاف و محدود نگه دار")
        }

        item {
            OsSectionCard(
                title = "کتابخانهٔ رسانهٔ دستگاه",
                subtitle = if (state.deviceAccessGranted) "دسترسی رسانه فعال است" else "دسترسی رسانه داده نشده",
                icon = Icons.Outlined.Storage,
                trailing = {
                    OsStatusPill(
                        text = if (state.deviceAccessGranted) "فعال" else "نیازمند اجازه",
                        icon = if (state.deviceAccessGranted) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                        positive = state.deviceAccessGranted
                    )
                }
            ) {
                Text(
                    if (state.deviceAccessGranted) {
                        "OS فقط ویدیوهای قابل‌دسترسی در MediaStore را می‌خواند. با Android 14 ممکن است فقط موارد انتخاب‌شده دیده شوند."
                    } else {
                        "برای پیدا کردن خودکار ویدیوها، اجازهٔ دسترسی به ویدیوها را بده. در غیر این صورت می‌توانی یک پوشه را دستی انتخاب کنی."
                    },
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Button(
                    onClick = onScanDevice,
                    enabled = !state.isDeviceScanning,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OsPalette.accent,
                        contentColor = OsPalette.onAccent
                    )
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        when {
                            state.isDeviceScanning -> "در حال اسکن ویدیوهای دستگاه…"
                            state.deviceAccessGranted -> "اسکن دوبارهٔ دستگاه"
                            else -> "اجازه و اسکن ویدیوهای دستگاه"
                        }
                    )
                }
                if (state.isDeviceIndexLoading) OsLoadingCard("در حال بازیابی فهرست ذخیره‌شده…")
                if (state.deviceErrorMessage != null) {
                    OsErrorCard(state.deviceErrorMessage, actionLabel = "تلاش دوباره", onAction = onScanDevice)
                }
                if (state.storageStatus != null) {
                    Text(state.storageStatus, color = OsPalette.accent, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item {
            OsSectionCard(
                title = "پوشهٔ انتخابی",
                subtitle = state.folderUri?.lastPathSegment?.substringAfterLast(':')?.takeIf { it.isNotBlank() }
                    ?: "هنوز پوشه‌ای انتخاب نشده",
                icon = Icons.Outlined.FolderOpen
            ) {
                Text(
                    "دسترسی Storage Access Framework فقط به همان پوشه و زیرپوشه‌هایی است که خودت انتخاب می‌کنی. این حالت برای فایل‌هایی است که MediaStore نشان نمی‌دهد.",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onChooseFolder,
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OsPalette.accentContainer,
                            contentColor = OsPalette.accent
                        )
                    ) { Text(if (state.folderSelected) "تغییر پوشه" else "انتخاب پوشه") }
                    if (state.folderSelected) {
                        OutlinedButton(
                            onClick = onRescanFolder,
                            enabled = !state.isFolderScanning,
                            shape = MaterialTheme.shapes.small
                        ) { Text(if (state.isFolderScanning) "در حال اسکن" else "بازخوانی") }
                    }
                }
                if (state.folderSelected) {
                    TextButton(onClick = onClearFolder) {
                        Text("حذف پوشه از OS", color = OsPalette.error)
                    }
                }
                if (state.folderErrorMessage != null) {
                    OsErrorCard(state.folderErrorMessage, actionLabel = "بازخوانی پوشه", onAction = onRescanFolder)
                }
                if (state.folderSelected && state.isFolderScanning) {
                    OsLoadingCard("در حال خواندن فایل‌های پوشه…")
                }
            }
        }

        item {
            FolderRow(
                folder = allVideosEntry,
                onClick = { selectedFolderKey = FolderBrowseModel.ALL_VIDEOS_KEY }
            )
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("پوشه‌ها", color = OsPalette.textPrimary, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${OsNumbers.count(sortedFolders.size)} پوشه • ${OsNumbers.count(state.videos.size)} ویدیو",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Box {
                    TextButton(onClick = { sortMenuOpen = true }) {
                        Text(sort.label, color = OsPalette.textSecondary)
                    }
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        FolderSort.entries.forEach { entry ->
                            DropdownMenuItem(
                                text = { Text(entry.label) },
                                onClick = { sort = entry; sortMenuOpen = false }
                            )
                        }
                    }
                }
                IconButton(onClick = {
                    onAppearanceChange(
                        appearance.copy(showHiddenFolders = !appearance.showHiddenFolders)
                    )
                }) {
                    Icon(
                        if (appearance.showHiddenFolders) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        contentDescription = if (appearance.showHiddenFolders) "پنهان‌کردن پوشه‌های مخفی" else "نمایش پوشه‌های مخفی",
                        tint = if (appearance.showHiddenFolders) OsPalette.accent else OsPalette.textMuted
                    )
                }
                IconButton(onClick = {
                    onAppearanceChange(
                        appearance.copy(libraryView = if (isListView) OsLibraryView.GRID else OsLibraryView.LIST)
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

        if (sortedFolders.isEmpty()) {
            item {
                OsEmptyState(
                    icon = Icons.Outlined.FolderOpen,
                    title = "پوشه‌ای برای نمایش نیست",
                    message = if (state.videos.isEmpty()) {
                        "برای دسترسی مستقیم به فایل‌های یک پوشه، آن را از حافظهٔ گوشی انتخاب کن یا کتابخانه را اسکن کن."
                    } else {
                        "همهٔ پوشه‌های فعلی مخفی هستند. نمایش پوشه‌های مخفی را روشن کن."
                    },
                    actionLabel = if (state.videos.isEmpty()) "انتخاب پوشه" else "نمایش پوشه‌های مخفی",
                    onAction = {
                        if (state.videos.isEmpty()) {
                            onChooseFolder()
                        } else {
                            onAppearanceChange(appearance.copy(showHiddenFolders = true))
                        }
                    }
                )
            }
        } else {
            items(sortedFolders, key = { "folder-${it.key}" }) { folder ->
                FolderRow(
                    folder = folder,
                    onClick = { selectedFolderKey = folder.key }
                )
            }
        }

        item {
            OsSpatialSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                depth = OsDepth.BASE,
                color = OsPalette.surface
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = OsPalette.accent)
                    Text(
                        "پوشه‌های محافظت‌شده، حافظه‌های جداشده و فایل‌های خصوصی برنامه ممکن است قابل خواندن نباشند. OS محدودیت‌های سیستم را دور نمی‌زند.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderRow(folder: FolderEntry, onClick: () -> Unit) {
    OsSpatialSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(OsPalette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = OsPalette.accent)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    folder.name,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val location = listOfNotNull(
                    folder.path.takeIf { it != folder.name },
                    folder.volumeName?.takeIf { it != "external_primary" && it != "local" }
                ).joinToString(" • ")
                if (location.isNotBlank()) {
                    Text(
                        location,
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    "${OsNumbers.count(folder.videos.size)} ویدیو • ${formatFileSize(folder.sizeBytes)}",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun FolderDetail(
    folder: FolderEntry,
    isListView: Boolean,
    progressByUri: Map<String, com.path.player.core.model.MediaLibraryEntry>,
    favorites: Set<String>,
    selectionMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelection: (String) -> Unit,
    onToggleSelectionMode: () -> Unit,
    onToggleView: () -> Unit,
    onSelectAll: () -> Unit,
    onCloseSelection: () -> Unit,
    onSetFavorite: (Set<String>, Boolean) -> Unit,
    onOpenPlaylistPicker: () -> Unit,
    onBack: () -> Unit,
    onPlay: (LibraryVideo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (LibraryVideo) -> Unit
) {
    val density = LocalOsDensity.current
    val padding = OsDimens.screenPadding(density)
    val gap = OsDimens.cardGap(density)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = if (isListView) 1 else OsLayoutMetrics.gridColumns(maxWidth.value.toInt(), density)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = padding, end = padding, top = 14.dp, bottom = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت به پوشه‌ها", tint = OsPalette.textPrimary)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            folder.name,
                            color = OsPalette.textPrimary,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${OsNumbers.count(folder.videos.size)} ویدیو • ${formatFileSize(folder.sizeBytes)}",
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        val location = listOfNotNull(
                            folder.path.takeIf { it != folder.name && it.isNotBlank() },
                            folder.volumeName?.takeIf { it != "external_primary" && it != "local" }
                        ).joinToString(" • ")
                        if (location.isNotBlank()) {
                            Text(
                                location,
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onToggleSelectionMode) {
                        Icon(
                            Icons.Outlined.SelectAll,
                            contentDescription = if (selectionMode) "خروج از حالت انتخاب" else "انتخاب چندگانه",
                            tint = if (selectionMode) OsPalette.accent else OsPalette.textMuted
                        )
                    }
                    IconButton(onClick = onToggleView) {
                        Icon(
                            if (isListView) Icons.Outlined.GridView else Icons.AutoMirrored.Outlined.ViewList,
                            contentDescription = if (isListView) "نمای شبکه‌ای" else "نمای فهرست",
                            tint = OsPalette.accent
                        )
                    }
                }
            }
            if (selectionMode) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    OsSelectionBar(count = selectedUris.size, onClose = onCloseSelection) {
                        IconButton(onClick = onSelectAll) {
                            Icon(Icons.Outlined.SelectAll, contentDescription = "انتخاب همه", tint = OsPalette.textPrimary)
                        }
                        IconButton(onClick = { onSetFavorite(selectedUris, true) }, enabled = selectedUris.isNotEmpty()) {
                            Icon(Icons.Outlined.Favorite, contentDescription = "افزودن به علاقه‌مندی‌ها", tint = OsPalette.textPrimary)
                        }
                        IconButton(onClick = { onSetFavorite(selectedUris, false) }, enabled = selectedUris.isNotEmpty()) {
                            Icon(Icons.Outlined.FavoriteBorder, contentDescription = "حذف از علاقه‌مندی‌ها", tint = OsPalette.textPrimary)
                        }
                        IconButton(onClick = onOpenPlaylistPicker, enabled = selectedUris.isNotEmpty()) {
                            Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, contentDescription = "افزودن به فهرست پخش", tint = OsPalette.textPrimary)
                        }
                    }
                }
            }
            if (isListView) {
                items(folder.videos, key = { it.uri }, span = { GridItemSpan(maxLineSpan) }) { video ->
                    val history = progressByUri[video.uri]
                    OsMediaListRow(
                        video = video,
                        progressFraction = history?.let { progressFraction(it.lastPositionMs, it.durationMs) } ?: 0f,
                        isFavorite = video.uri in favorites,
                        onClick = { onPlay(video) },
                        onToggleFavorite = { onToggleFavorite(video.uri) },
                        onAddToPlaylist = { onAddToPlaylist(video) },
                        selectionMode = selectionMode,
                        isSelected = video.uri in selectedUris,
                        onToggleSelection = { onToggleSelection(video.uri) }
                    )
                }
            } else {
                items(folder.videos, key = { it.uri }) { video ->
                    val history = progressByUri[video.uri]
                    OsMediaGridCard(
                        video = video,
                        progressFraction = history?.let { progressFraction(it.lastPositionMs, it.durationMs) } ?: 0f,
                        isFavorite = video.uri in favorites,
                        onClick = { onPlay(video) },
                        onToggleFavorite = { onToggleFavorite(video.uri) },
                        onAddToPlaylist = { onAddToPlaylist(video) },
                        selectionMode = selectionMode,
                        isSelected = video.uri in selectedUris,
                        onToggleSelection = { onToggleSelection(video.uri) }
                    )
                }
            }
        }
    }
}

