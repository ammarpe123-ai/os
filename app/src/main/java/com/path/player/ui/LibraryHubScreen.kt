package com.path.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.LocalOsDensity
import com.path.player.designsystem.OsAppearance
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsSpacing
import com.path.player.library.ClassifiedLibraryVideo
import com.path.player.library.LibraryVideo
import com.path.player.library.MediaTitleParser
import com.path.player.library.SeriesModel
import com.path.player.designsystem.OsNumbers
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import com.path.player.designsystem.OsIdentity
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.Os6PillTone
import com.path.player.ui.components.Os6StatusPill
import com.path.player.ui.components.OsIconAction
import com.path.player.ui.components.OsErrorCard
import com.path.player.ui.components.OsSegmentedControl

internal enum class LibraryHubMode(val label: String) {
    FOLDERS("پوشه‌ها"),
    SERIES("سریال‌ها"),
    ALL("همهٔ ویدیوها")
}

/**
 * Library entry point: folders are the default browse surface, while the flat,
 * filterable video list stays one tap away.
 */
@Composable
internal fun LibraryHubScreen(
    state: LibraryUiState,
    appearance: OsAppearance,
    onAppearanceChange: (OsAppearance) -> Unit,
    onChooseVideo: () -> Unit,
    onPlay: (LibraryVideo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSetFavorite: (Set<String>, Boolean) -> Unit,
    onAddToPlaylist: (LibraryVideo) -> Unit,
    onAddVideosToPlaylist: (String, List<String>) -> Unit,
    onScanDevice: () -> Unit,
    onChooseFolder: () -> Unit,
    onRescanFolder: () -> Unit,
    onClearFolder: () -> Unit,
    onOpenIntelligence: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mode by rememberSaveable { mutableStateOf(LibraryHubMode.FOLDERS) }
    val density = LocalOsDensity.current
    val padding = OsDimens.screenPadding(density)
    val folderCount = FolderBrowseModel.group(state.videos, appearance.showHiddenFolders).size
    // Unambiguous series are surfaced here as a single truthful fact; the actual season/episode
    // browsing stays in the SERIES filter of the flat list, so nothing here changes selection,
    // sort or folder behaviour.
    val seriesSummary = remember(state.videos) {
        if (state.videos.isEmpty()) {
            SeriesSummary(0, 0)
        } else {
            val groups = SeriesModel.groupSeries(
                state.videos.map { video ->
                    ClassifiedLibraryVideo(
                        video,
                        SeriesModel.refine(MediaTitleParser.parse(video.displayName), video.displayName, video.relativePath)
                    )
                }
            )
            SeriesSummary(
                seriesCount = groups.map { it.title.lowercase(java.util.Locale.ROOT) }.distinct().size,
                episodeCount = groups.sumOf { it.episodes.size }
            )
        }
    }
    Column(modifier = modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = padding, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(OsSpacing.md)) {
            Os6PageHeader(
                eyebrow = OsIdentity.EYEBROW_LIBRARY,
                title = "کتابخانه",
                actions = {
                    OsIconAction(
                        icon = Icons.Outlined.Search,
                        contentDescription = "جست‌وجوی هوشمند رسانه",
                        onClick = onOpenIntelligence
                    )
                    OsIconAction(
                        icon = Icons.Outlined.Movie,
                        contentDescription = "باز کردن فایل ویدیو از گوشی",
                        onClick = onChooseVideo
                    )
                },
                subtitle = if (state.videos.isNotEmpty()) {
                    // Count favourites that still resolve; the stored set keeps URIs of files
                    // the user has since deleted.
                    "${OsNumbers.count(state.videos.size)} ویدیو • ${OsNumbers.count(folderCount)} پوشه • ${OsNumbers.count(state.favoriteVideos.size)} علاقه‌مندی"
                } else {
                    "پوشه‌ها اول؛ فهرست کامل همیشه یک ضربه دورتر است."
                }
            )
            OsSegmentedControl(
                options = LibraryHubMode.entries,
                selected = mode,
                label = { it.label },
                onSelect = { mode = it }
            )
            if (seriesSummary.episodeCount > 0) {
                Os6StatusPill(
                    text = "${OsNumbers.count(seriesSummary.seriesCount)} سریال • " +
                        "${OsNumbers.count(seriesSummary.episodeCount)} قسمت در فهرست",
                    icon = Icons.Outlined.Movie,
                    tone = Os6PillTone.NEUTRAL
                )
            }
        }
        if (state.historyRecoveryAvailable) {
            OsErrorCard(
                message = "تاریخچهٔ پخش قابل خواندن نبود و نسخهٔ خام آن برای بازیابی نگه داشته شد. " +
                    "فهرست جدید جای آن را گرفته است؛ پیش از پاک‌کردن داده‌های برنامه، از پشتیبان‌گیری استفاده کن.",
                modifier = Modifier.padding(horizontal = padding, vertical = 6.dp)
            )
        }
        when (mode) {
            LibraryHubMode.FOLDERS -> FoldersScreen(
                state = state,
                appearance = appearance,
                onAppearanceChange = onAppearanceChange,
                onScanDevice = onScanDevice,
                onChooseFolder = onChooseFolder,
                onRescanFolder = onRescanFolder,
                onClearFolder = onClearFolder,
                onPlay = onPlay,
                onToggleFavorite = onToggleFavorite,
                onSetFavorite = onSetFavorite,
                onAddToPlaylist = onAddToPlaylist,
                onAddVideosToPlaylist = onAddVideosToPlaylist,
                modifier = Modifier.weight(1f)
            )
            LibraryHubMode.SERIES -> SeriesOverviewScreen(
                state = state,
                onPlay = onPlay,
                onToggleFavorite = onToggleFavorite,
                onAddToPlaylist = onAddToPlaylist,
                onScanDevice = onScanDevice,
                onRescanFolder = onRescanFolder,
                modifier = Modifier.weight(1f)
            )
            LibraryHubMode.ALL -> LibraryScreen(
                state = state,
                appearance = appearance,
                onAppearanceChange = onAppearanceChange,
                onPlay = onPlay,
                onToggleFavorite = onToggleFavorite,
                onSetFavorite = onSetFavorite,
                onAddToPlaylist = onAddToPlaylist,
                onAddVideosToPlaylist = onAddVideosToPlaylist,
                onScanDevice = onScanDevice,
                onChooseFolder = onChooseFolder,
                onRescanFolder = onRescanFolder,
                onClearFolder = onClearFolder,
                onOpenFolders = { mode = LibraryHubMode.FOLDERS },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Distinct series titles and total episodes the library unambiguously contains. */
private data class SeriesSummary(val seriesCount: Int, val episodeCount: Int)
