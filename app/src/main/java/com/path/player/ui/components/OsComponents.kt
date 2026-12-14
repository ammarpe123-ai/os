package com.path.player.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.LocalOsMotion
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsPalette
import com.path.player.library.LibraryVideo
import com.path.player.library.MediaPreview
import com.path.player.library.MediaPreviewExtractor
import com.path.player.library.MediaPreviewFormatter

@Composable
internal fun OsTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "بازگشت",
                    tint = OsPalette.textPrimary
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f).padding(start = if (onBack != null) 2.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                title,
                color = OsPalette.textPrimary,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        actions()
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
internal fun OsSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (eyebrow != null) {
                Text(eyebrow, color = OsPalette.accent, style = MaterialTheme.typography.labelSmall)
            }
            Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleLarge)
        }
        action?.invoke()
    }
}

@Composable
internal fun OsSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = OsPalette.card,
        border = BorderStroke(1.dp, OsPalette.border)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(OsDimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Box(
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(OsPalette.accentContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = OsPalette.accent, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleMedium)
                    if (subtitle != null) {
                        Text(subtitle, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
                trailing?.invoke()
            }
            content()
        }
    }
}

@Composable
internal fun OsSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(OsPalette.surfaceRaised),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = OsPalette.accent, modifier = Modifier.size(19.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
        }
        trailing?.invoke()
    }
}

/**
 * Single-select control used for theme, density and view mode. Implemented from stable
 * primitives (Surface + selectable) so no experimental Material API is required.
 */
@Composable
internal fun <T> OsSegmentedControl(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(OsPalette.surfaceRaised)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .selectable(
                        selected = isSelected,
                        onClick = { onSelect(option) },
                        role = Role.RadioButton
                    ),
                color = if (isSelected) OsPalette.accentContainer else Color.Transparent,
                shape = MaterialTheme.shapes.small
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label(option),
                        color = if (isSelected) OsPalette.accent else OsPalette.textSecondary,
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun OsFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(CircleShape)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab
            ),
        shape = CircleShape,
        color = if (selected) OsPalette.accentContainer else OsPalette.surface,
        border = BorderStroke(1.dp, if (selected) OsPalette.accent.copy(alpha = 0.5f) else OsPalette.border)
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            color = if (selected) OsPalette.accent else OsPalette.textSecondary,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1
        )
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = OsPalette.surface,
        border = BorderStroke(1.dp, OsPalette.border)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(58.dp).clip(CircleShape).background(OsPalette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = OsPalette.accent, modifier = Modifier.size(28.dp))
            }
            Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(
                message,
                color = OsPalette.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
                ) { Text(actionLabel) }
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = OsPalette.error.copy(alpha = if (OsPalette.isDark) 0.14f else 0.08f),
        border = BorderStroke(1.dp, OsPalette.error.copy(alpha = 0.35f))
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
internal fun OsLoadingCard(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = OsPalette.surface,
        border = BorderStroke(1.dp, OsPalette.border)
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
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    positive: Boolean = true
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
internal fun OsStatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = OsPalette.surface,
        border = BorderStroke(1.dp, OsPalette.border)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                OsBidiText.isolateLtr(value),
                color = OsPalette.accent,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1
            )
            Text(label, color = OsPalette.textMuted, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
internal fun OsThumbnail(
    video: LibraryVideo,
    modifier: Modifier = Modifier,
    showDuration: Boolean = true,
    cornerRadius: Dp = 12.dp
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
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    if (OsPalette.isDark) {
                        listOf(Color(0xFF26233B), Color(0xFF111722), Color(0xFF090B11))
                    } else {
                        listOf(Color(0xFFE7E1F5), Color(0xFFF3EFFB), Color(0xFFE9E4F4))
                    }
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
                    OsBidiText.isolateLtr(duration),
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(OsPalette.scrim)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    color = Color.White,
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
internal fun OsSelectionCheck(selected: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .clip(CircleShape)
            .background(if (selected) OsPalette.accent else OsPalette.scrim)
            .border(
                1.dp,
                if (selected) OsPalette.accent else OsPalette.textPrimary.copy(alpha = 0.5f),
                CircleShape
            )
            .semantics {
                role = Role.Checkbox
                this.selected = selected
                stateDescription = if (selected) "انتخاب‌شده" else "انتخاب‌نشده"
            }
    ) {
        Icon(
            if (selected) Icons.Outlined.Check else Icons.Outlined.Add,
            contentDescription = if (selected) "حذف از انتخاب" else "افزودن به انتخاب",
            tint = if (selected) OsPalette.onAccent else OsPalette.textPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun OsMediaGridCard(
    video: LibraryVideo,
    progressFraction: Float,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelection: (() -> Unit)? = null,
    badge: String? = null
) {
    var menuOpen by remember { mutableStateOf(false) }
    val shape = MaterialTheme.shapes.medium
    Surface(
        modifier = modifier
            .animateContentSize()
            .clip(shape)
            .clickable { if (selectionMode) onToggleSelection?.invoke() else onClick() }
            .semantics {
                role = Role.Button
                contentDescription = video.displayName
                if (selectionMode) selected = isSelected
            },
        shape = shape,
        color = OsPalette.card,
        border = BorderStroke(1.dp, if (isSelected) OsPalette.accent else OsPalette.border)
    ) {
        Column {
            Box {
                OsThumbnail(
                    video = video,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                    cornerRadius = 0.dp
                )
                if (badge != null) {
                    Text(
                        badge,
                        modifier = Modifier.align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(OsPalette.scrim)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (selectionMode && onToggleSelection != null) {
                    Box(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                        OsSelectionCheck(selected = isSelected, onClick = onToggleSelection)
                    }
                } else {
                    Row(
                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
                                .clip(CircleShape).background(OsPalette.scrim)
                        ) {
                            Icon(
                                if (isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (isFavorite) "حذف از علاقه‌مندی‌ها" else "افزودن به علاقه‌مندی‌ها",
                                tint = if (isFavorite) OsPalette.accent else Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuOpen = true },
                                modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
                                    .clip(CircleShape).background(OsPalette.scrim)
                            ) {
                                Icon(
                                    Icons.Outlined.MoreVert,
                                    contentDescription = "گزینه‌های بیشتر",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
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
                                if (onToggleSelection != null) {
                                    DropdownMenuItem(
                                        text = { Text("انتخاب") },
                                        leadingIcon = { Icon(Icons.Outlined.Check, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            onToggleSelection()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Column(
                Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    video.displayName,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    OsBidiText.metadata(formatFileSize(video.sizeBytes), OsBidiText.folderLabel(video.relativePath)),
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
    trailingLabel: String? = null,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelection: (() -> Unit)? = null
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { if (selectionMode) onToggleSelection?.invoke() else onClick() }
            .semantics {
                role = Role.Button
                contentDescription = video.displayName
                if (selectionMode) selected = isSelected
            },
        shape = MaterialTheme.shapes.medium,
        color = OsPalette.card,
        border = BorderStroke(1.dp, if (isSelected) OsPalette.accent else OsPalette.border)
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
                    OsBidiText.metadata(formatFileSize(video.sizeBytes), trailingLabel, OsBidiText.folderLabel(video.relativePath)),
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (progressFraction > 0f) {
                    OsProgressBar(progressFraction)
                }
            }
            if (selectionMode && onToggleSelection != null) {
                OsSelectionCheck(selected = isSelected, onClick = onToggleSelection)
            } else {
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
                            if (onToggleSelection != null) {
                                DropdownMenuItem(
                                    text = { Text("انتخاب") },
                                    leadingIcon = { Icon(Icons.Outlined.Check, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        onToggleSelection()
                                    }
                                )
                            }
                        }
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
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onResume),
        shape = MaterialTheme.shapes.medium,
        color = OsPalette.card,
        border = BorderStroke(1.dp, OsPalette.border)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(OsPalette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = OsPalette.accent)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                if (progressFraction > 0f) OsProgressBar(progressFraction)
            }
            IconButton(onClick = onRemove, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "حذف از تاریخچه", tint = OsPalette.textMuted)
            }
        }
    }
}

@Composable
internal fun OsSelectionBar(
    count: Int,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = OsPalette.surfaceElevated,
        border = BorderStroke(1.dp, OsPalette.accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "پایان انتخاب", tint = OsPalette.textPrimary)
            }
            Text(
                OsBidiText.isolateLtr("$count") + " انتخاب‌شده",
                color = OsPalette.textPrimary,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.weight(1f))
            actions()
        }
    }
}

@Composable
internal fun OsConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OsPalette.surfaceElevated,
        titleContentColor = OsPalette.textPrimary,
        textContentColor = OsPalette.textSecondary,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (destructive) OsPalette.error else OsPalette.accent,
                    contentColor = if (destructive) OsPalette.onError else OsPalette.onAccent
                )
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("لغو", color = OsPalette.textSecondary) }
        }
    )
}

@Composable
internal fun OsMessageCard(
    title: String,
    message: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    positive: Boolean = true
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (positive) OsPalette.surface else OsPalette.error.copy(alpha = if (OsPalette.isDark) 0.14f else 0.08f),
        border = BorderStroke(1.dp, if (positive) OsPalette.border else OsPalette.error.copy(alpha = 0.35f))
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

/** Loading placeholder. Stays static when reduced motion is requested. */
@Composable
internal fun OsSkeletonBlock(
    modifier: Modifier = Modifier,
    height: Dp = 120.dp,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.medium
) {
    val motion = LocalOsMotion.current
    val alpha = if (motion.animated) {
        val transition = rememberInfiniteTransition(label = "os-skeleton")
        val animated by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.7f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "os-skeleton-alpha"
        )
        animated
    } else {
        0.45f
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(OsPalette.surfaceRaised.copy(alpha = alpha))
    )
}

@Composable
internal fun OsSkeletonGrid(
    columns: Int,
    rows: Int,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(OsDimens.cardGap)) {
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(OsDimens.cardGap)) {
                repeat(columns) {
                    OsSkeletonBlock(modifier = Modifier.weight(1f), height = 132.dp)
                }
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
