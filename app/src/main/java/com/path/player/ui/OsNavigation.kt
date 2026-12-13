package com.path.player.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.path.player.designsystem.OsPalette

internal enum class OsMainDestination(
    val label: String,
    val icon: ImageVector
) {
    HOME("خانه", Icons.Outlined.Home),
    STUDIO("استودیو", Icons.Outlined.AutoAwesome),
    LIBRARY("کتابخانه", Icons.Outlined.VideoLibrary),
    FOLDERS("پوشه‌ها", Icons.Outlined.FolderOpen),
    PLAYLISTS("فهرست‌ها", Icons.AutoMirrored.Outlined.PlaylistPlay),
    SETTINGS("تنظیمات", Icons.Outlined.Settings)
}

@Composable
internal fun OsBottomNavigationBar(
    selected: OsMainDestination,
    onSelect: (OsMainDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(
        modifier = modifier.fillMaxWidth(),
        containerColor = OsPalette.surface,
        contentColor = OsPalette.textSecondary,
        tonalElevation = androidx.compose.ui.unit.Dp.Unspecified
    ) {
        OsMainDestination.entries.forEach { destination ->
            NavigationBarItem(
                selected = selected == destination,
                onClick = { onSelect(destination) },
                icon = { Icon(destination.icon, contentDescription = null) },
                label = { Text(destination.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = OsPalette.accent,
                    selectedTextColor = OsPalette.accent,
                    indicatorColor = OsPalette.accentContainer,
                    unselectedIconColor = OsPalette.textMuted,
                    unselectedTextColor = OsPalette.textMuted
                )
            )
        }
    }
}
