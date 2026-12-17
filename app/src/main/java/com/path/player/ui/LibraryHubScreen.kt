package com.path.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.LocalOsDensity
import com.path.player.designsystem.OsAppearance
import com.path.player.designsystem.OsDimens
import com.path.player.library.LibraryVideo
import com.path.player.ui.components.OsErrorCard
import com.path.player.ui.components.OsFilterChip

internal enum class LibraryHubMode(val label: String) {
    FOLDERS("پوشه‌ها"),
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
    onPlay: (LibraryVideo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSetFavorite: (Set<String>, Boolean) -> Unit,
    onAddToPlaylist: (LibraryVideo) -> Unit,
    onAddVideosToPlaylist: (String, List<String>) -> Unit,
    onScanDevice: () -> Unit,
    onChooseFolder: () -> Unit,
    onRescanFolder: () -> Unit,
    onClearFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mode by rememberSaveable { mutableStateOf(LibraryHubMode.FOLDERS) }
    val density = LocalOsDensity.current
    val padding = OsDimens.screenPadding(density)
    Column(modifier = modifier.fillMaxSize()) {
        if (state.historyRecoveryAvailable) {
            OsErrorCard(
                message = "تاریخچهٔ پخش قابل خواندن نبود و نسخهٔ خام آن برای بازیابی نگه داشته شد. " +
                    "فهرست جدید جای آن را گرفته است؛ پیش از پاک‌کردن داده‌های برنامه، از پشتیبان‌گیری استفاده کن.",
                modifier = Modifier.padding(horizontal = padding, vertical = 6.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = padding, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LibraryHubMode.entries.forEach { entry ->
                OsFilterChip(
                    text = entry.label,
                    selected = mode == entry,
                    onClick = { mode = entry }
                )
            }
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
