package com.path.player.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.ui.AspectRatioFrameLayout
import com.path.player.designsystem.osPlayerChrome

@Composable
internal fun PlaybackOverlayActions(
    mediaTitle: String,
    controlsLocked: Boolean,
    resizeMode: Int,
    orientationMode: PlayerOrientationMode,
    onResizeModeChange: (Int) -> Unit,
    onOrientationModeChange: (PlayerOrientationMode) -> Unit,
    onToggleLock: () -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var orientationMenuExpanded by remember { mutableStateOf(false) }
    val chrome = osPlayerChrome()

    Row(
        modifier = modifier.padding(12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(chrome.pillContainer),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!controlsLocked) {
            Text(
                mediaTitle,
                modifier = Modifier.padding(start = 12.dp),
                color = chrome.content,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = {
                val nextMode = when (resizeMode) {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                onResizeModeChange(nextMode)
            }) {
                Icon(Icons.Default.AspectRatio, contentDescription = "تغییر حالت نمایش تصویر", tint = chrome.accentOnMedia)
            }
            IconButton(onClick = { orientationMenuExpanded = true }) {
                Icon(
                    Icons.Default.ScreenRotation,
                    contentDescription = "جهت صفحه: ${orientationMode.label}",
                    tint = chrome.accentOnMedia
                )
            }
            DropdownMenu(
                expanded = orientationMenuExpanded,
                onDismissRequest = { orientationMenuExpanded = false }
            ) {
                PlayerOrientationMode.entries.forEach { mode ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (mode == orientationMode) "✓  ${mode.label}" else mode.label,
                                fontWeight = if (mode == orientationMode) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            orientationMenuExpanded = false
                            onOrientationModeChange(mode)
                        }
                    )
                }
            }
        }
        IconButton(onClick = onToggleLock) {
            Icon(
                if (controlsLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                contentDescription = if (controlsLocked) "بازکردن کنترل‌ها" else "قفل کنترل‌ها",
                tint = if (controlsLocked) chrome.accentOnMedia else chrome.content
            )
        }
        if (!controlsLocked) {
            IconButton(onClick = onExitFullscreen) {
                Icon(Icons.Default.FullscreenExit, contentDescription = "خروج از تمام صفحه", tint = chrome.content)
            }
        }
    }
}
