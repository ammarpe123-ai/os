package com.path.player.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsPalette
import com.path.player.library.LibraryVideo
import com.path.player.library.MediaPreview
import com.path.player.library.MediaPreviewExtractor
import com.path.player.library.MediaPreviewFormatter
import kotlin.math.roundToInt

@Composable
internal fun OsSectionHeader(
    title: String,
    eyebrow: String? = null,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (eyebrow != null) {
                Text(
                    eyebrow,
                    color = OsPalette.accent,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleLarge)
        }
        action?.invoke()
    }
}

@Composable
internal fun OsScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.headlineMedium)
            Text(subtitle, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodyMedium)
        }
        trailing?.invoke()
    }
}

@Composable
internal fun OsEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = OsPalette.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(58.dp).clip(CircleShape)
                    .background(OsPalette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = OsPalette.accent, modifier = Modifier.size(28.dp))
            }
            Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleMedium)
            Text(
                message,
                color = OsPalette.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                FilledTonalButton(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

@Composable
internal fun OsErrorCard(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF321D28)),
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.error.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = OsPalette.error)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(message, color = OsPalette.error, style = MaterialTheme.typography.bodyMedium)
                if (actionLabel != null && onAction != null) {
                    TextButton(onClick = onAction) { Text(actionLabel, color = OsPalette.accent) }
                }
            }
        }
    }
}

@Composable
internal fun OsLoadingCard(
    message: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = OsPalette.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = OsPalette.accent)
            Text(message, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun OsStatusPill(
    text: String,
    icon: ImageVector? = null,
    positive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val tint = if (positive) OsPalette.success else OsPalette.warning
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.28f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(text, color = tint, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun OsThumbnail(
    video: LibraryVideo,
    modifier: Modifier = Modifier,
    showDuration: Boolean = true
) {
    val context = LocalContext.current
    var preview by remember(video.uri) { mutableStateOf<MediaPreview?>(null) }
    var loaded by remember(video.uri) { mutableStateOf(false) }
    LaunchedEffect(video.uri) {
        preview = MediaPreviewExtractor.load(context.applicationContext, video.uri)
        loaded = true
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF26233B), Color(0xFF111722), Color(0xFF090B11))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = preview?.thumbnail
        if (bitmap != null && !bitmap.isRecycled) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "پیش‌نمایش ${video.displayName}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else if (!loaded) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = OsPalette.accent.copy(alpha = 0.7f)
            )
        } else {
            Icon(
                Icons.Outlined.Movie,
                contentDescription = null,
                tint = OsPalette.accent.copy(alpha = 0.75f),
                modifier = Modifier.size(28.dp)
            )
        }
        if (showDuration) {
            val duration = MediaPreviewFormatter.duration(preview?.durationMs)
            if (duration != null) {
                Text(
                    duration,
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(OsPalette.scrim)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
internal fun OsProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: Int = 3
) {
    if (fraction <= 0f) return
    LinearProgressIndicator(
        progress = { fraction.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(height.dp).clip(CircleShape),
        color = OsPalette.accent,
        trackColor = OsPalette.accent.copy(alpha = 0.16f)
    )
}

@Composable
internal fun OsMediaGridCard(
    video: LibraryVideo,
    progressFraction: Float,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    Card(
        modifier = modifier
            .animateContentSize()
            .clickable(onClick = onClick)
            .semantics { contentDescription = "پخش ${video.displayName}" },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = OsPalette.card),
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
    ) {
        Column {
            Box {
                OsThumbnail(
                    video = video,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                )
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(34.dp).clip(CircleShape).background(OsPalette.scrim)
                    ) {
                        Icon(
                            if (isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isFavorite) "حذف از علاقه‌مندی‌ها" else "افزودن به علاقه‌مندی‌ها",
                            tint = if (isFavorite) OsPalette.accent else OsPalette.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { menuOpen = true },
                            modifier = Modifier.size(34.dp).clip(CircleShape).background(OsPalette.scrim)
                        ) {
                            Icon(
                                Icons.Outlined.MoreVert,
                                contentDescription = "گزینه‌های بیشتر",
                                tint = OsPalette.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("پخش") },
                                leadingIcon = { Icon(Icons.Outlined.PlayArrow, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("افزودن به فهرست پخش") },
                                leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onAddToPlaylist()
                                }
                            )
                        }
                    }
                }
            }
            Column(Modifier.padding(horizontal = 11.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    video.displayName,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOfNotNull(formatFileSize(video.sizeBytes)).joinToString(" • "),
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1
                )
                if (progressFraction > 0f) {
                    OsProgressBar(progressFraction)
                }
            }
        }
    }
}

@Composable
internal fun OsMediaListRow(
    video: LibraryVideo,
    progressFraction: Float,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
    trailingLabel: String? = null
) {
    var menuOpen by remember { mutableStateOf(false) }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics { contentDescription = "پخش ${video.displayName}" },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = OsPalette.card),
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OsThumbnail(video = video, modifier = Modifier.width(116.dp).height(66.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    video.displayName,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOfNotNull(formatFileSize(video.sizeBytes), trailingLabel).joinToString(" • "),
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1
                )
                if (progressFraction > 0f) {
                    OsProgressBar(progressFraction)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (isFavorite) "حذف از علاقه‌مندی‌ها" else "افزودن به علاقه‌مندی‌ها",
                        tint = if (isFavorite) OsPalette.accent else OsPalette.textMuted
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "گزینه‌های بیشتر", tint = OsPalette.textMuted)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("افزودن به فهرست پخش") },
                            leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onAddToPlaylist()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun OsHistoryRow(
    title: String,
    subtitle: String,
    progressFraction: Float,
    onResume: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onResume),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = OsPalette.card),
        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.border)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(OsPalette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = OsPalette.accent)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                if (progressFraction > 0f) OsProgressBar(progressFraction)
            }
            TextButton(onClick = onRemove) { Text("حذف", color = OsPalette.textMuted) }
        }
    }
}

@Composable
internal fun OsMessageCard(
    title: String,
    message: String,
    icon: ImageVector,
    positive: Boolean = true,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (positive) OsPalette.surface else Color(0xFF321D28),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (positive) OsPalette.border else OsPalette.error.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(13.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(icon, contentDescription = null, tint = if (positive) OsPalette.accent else OsPalette.error)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text(message, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

internal fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(java.util.Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "${bytes.coerceAtLeast(0L)} B"
}

internal fun progressFraction(positionMs: Long, durationMs: Long): Float =
    if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
