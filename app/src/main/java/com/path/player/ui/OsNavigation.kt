package com.path.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.LocalOsMotion
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsRadius
import com.path.player.designsystem.OsSpacing
import com.path.player.os4.OsExperienceMode
import com.path.player.ui.aurora2.AuroraNavigationModel
import com.path.player.designsystem.auroraIceVioletBrush

internal enum class OsMainDestination(
    val label: String,
    val icon: ImageVector
) {
    HOME("خانه", Icons.Outlined.Home),
    LIBRARY("کتابخانه", Icons.Outlined.VideoLibrary),
    FOLDERS("پوشه‌ها", Icons.Outlined.FolderOpen),
    STUDIO("ابزارها", Icons.Outlined.AutoAwesome),
    PLAYLISTS("فهرست‌ها", Icons.AutoMirrored.Outlined.PlaylistPlay),
    SETTINGS("تنظیمات", Icons.Outlined.Settings)
}

/**
 * Phone navigation keeps four primary destinations plus a "more" sheet, so Persian labels
 * are never squeezed into an unreadable width. Tablets use a navigation rail with the same
 * destination model.
 */
internal object OsNavigationModel {
    val primaryDestinations: List<OsMainDestination> = listOf(
        OsMainDestination.HOME,
        OsMainDestination.LIBRARY,
        OsMainDestination.PLAYLISTS
    )

    /** Studio is now a management hub reached from "more"; it is no longer a primary tab. */
    val overflowDestinations: List<OsMainDestination> = listOf(
        OsMainDestination.STUDIO,
        OsMainDestination.SETTINGS
    )

    fun isPrimary(destination: OsMainDestination): Boolean = destination in primaryDestinations

    /** Primary tabs for an experience mode. */
    fun primaryFor(mode: OsExperienceMode): List<OsMainDestination> = primaryDestinations

    /** Overflow rows for an experience mode. Simple hides the Studio management hub. */
    fun overflowFor(mode: OsExperienceMode): List<OsMainDestination> =
        if (mode == OsExperienceMode.SIMPLE) {
            listOf(OsMainDestination.SETTINGS)
        } else {
            overflowDestinations
        }

    fun isVisible(destination: OsMainDestination, mode: OsExperienceMode): Boolean =
        destination in primaryFor(mode) || destination in overflowFor(mode)

    /** Falls back to Home when the mode hides the current destination. */
    fun effectiveDestination(destination: OsMainDestination, mode: OsExperienceMode): OsMainDestination =
        when {
            // Folder browsing is folded into the Library hub; keep old deep links working.
            destination == OsMainDestination.FOLDERS -> OsMainDestination.LIBRARY
            isVisible(destination, mode) -> destination
            else -> OsMainDestination.HOME
        }

    /** The primary tab that should look active for the current destination. */
    fun activeTab(destination: OsMainDestination): OsMainDestination? =
        if (isPrimary(destination)) destination else null
}

@Composable
internal fun OsBottomNavigationBar(
    selected: OsMainDestination,
    onSelect: (OsMainDestination) -> Unit,
    onOpenMore: () -> Unit,
    modifier: Modifier = Modifier,
    experienceMode: OsExperienceMode = OsExperienceMode.DEFAULT
) {
    Box(modifier = modifier.fillMaxWidth().padding(horizontal = OsSpacing.md, vertical = OsSpacing.sm)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(OsRadius.lg),
            color = OsPalette.surfaceElevated.copy(alpha = 0.98f),
            border = BorderStroke(1.dp, OsPalette.glassBorder),
            shadowElevation = 14.dp
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, OsPalette.accent, Color.Transparent)
                            )
                        )
                )
                NavigationBar(
                    containerColor = Color.Transparent,
                    contentColor = OsPalette.textSecondary,
                    tonalElevation = 0.dp
                ) {
                    OsNavigationModel.primaryFor(experienceMode).forEach { destination ->
                        NavigationBarItem(
                            selected = selected == destination,
                            onClick = { onSelect(destination) },
                            icon = { Icon(destination.icon, contentDescription = null) },
                            label = { Text(destination.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            alwaysShowLabel = true,
                            colors = osNavigationItemColors()
                        )
                    }
                    NavigationBarItem(
                        selected = !OsNavigationModel.isPrimary(selected),
                        onClick = onOpenMore,
                        icon = { Icon(Icons.Outlined.MoreHoriz, contentDescription = null) },
                        label = { Text("بیشتر", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        alwaysShowLabel = true,
                        colors = osNavigationItemColors()
                    )
                }
            }
        }
    }
}

@Composable
internal fun OsNavigationRail(
    selected: OsMainDestination,
    onSelect: (OsMainDestination) -> Unit,
    onOpenMore: () -> Unit,
    modifier: Modifier = Modifier,
    experienceMode: OsExperienceMode = OsExperienceMode.DEFAULT
) {
    val edgeBorder = OsPalette.border
    NavigationRail(
        modifier = modifier
            .fillMaxHeight()
            .drawBehind {
                drawLine(
                    color = edgeBorder,
                    start = Offset(0f, 0f),
                    end = Offset(0f, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            },
        containerColor = OsPalette.surface.copy(alpha = 0.97f),
        contentColor = OsPalette.textSecondary,
        header = {
            Box(
                modifier = Modifier
                    .padding(top = 14.dp, bottom = 10.dp)
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(OsPalette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "OS",
                    color = OsPalette.accent,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Black
                )
            }
        }
    ) {
        OsNavigationModel.primaryFor(experienceMode).forEach { destination ->
            NavigationRailItem(
                selected = selected == destination,
                onClick = { onSelect(destination) },
                icon = { Icon(destination.icon, contentDescription = null) },
                label = { Text(destination.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                alwaysShowLabel = true,
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = OsPalette.accent,
                    selectedTextColor = OsPalette.accent,
                    indicatorColor = OsPalette.accentContainer,
                    unselectedIconColor = OsPalette.textMuted,
                    unselectedTextColor = OsPalette.textMuted
                )
            )
        }
        NavigationRailItem(
            selected = !OsNavigationModel.isPrimary(selected),
            onClick = onOpenMore,
            icon = { Icon(Icons.Outlined.MoreHoriz, contentDescription = null) },
            label = { Text("بیشتر", maxLines = 1) },
            alwaysShowLabel = true,
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = OsPalette.accent,
                selectedTextColor = OsPalette.accent,
                indicatorColor = OsPalette.accentContainer,
                unselectedIconColor = OsPalette.textMuted,
                unselectedTextColor = OsPalette.textMuted
            )
        )
    }
}

@Composable
private fun osNavigationItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = OsPalette.accent,
    selectedTextColor = OsPalette.accent,
    indicatorColor = OsPalette.accentContainer,
    unselectedIconColor = OsPalette.textMuted,
    unselectedTextColor = OsPalette.textMuted
)

/** Stable-primitive sheet listing destinations that do not fit in the bottom bar. */
@Composable
internal fun OsMoreSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onSelect: (OsMainDestination) -> Unit,
    onOpenHistory: () -> Unit,
    experienceMode: OsExperienceMode = OsExperienceMode.DEFAULT,
    historyAvailable: Boolean = true
) {
    val motion = LocalOsMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = if (motion.animated) fadeIn() else fadeIn(animationSpec = androidx.compose.animation.core.tween(0)),
        exit = if (motion.animated) fadeOut() else fadeOut(animationSpec = androidx.compose.animation.core.tween(0))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OsPalette.scrim)
                .clickable(onClick = onDismiss)
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = if (motion.animated) {
                    slideInVertically(initialOffsetY = { it }) + fadeIn()
                } else {
                    fadeIn(animationSpec = androidx.compose.animation.core.tween(0))
                },
                exit = if (motion.animated) {
                    slideOutVertically(targetOffsetY = { it }) + fadeOut()
                } else {
                    fadeOut(animationSpec = androidx.compose.animation.core.tween(0))
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                com.path.player.designsystem.OsGlassPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(OsSpacing.md)
                        .pointerInput(Unit) { detectTapGestures { } },
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(OsSpacing.xs)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "بیشتر",
                                color = OsPalette.textPrimary,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismiss, modifier = Modifier.size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)) {
                                Icon(Icons.Outlined.Close, contentDescription = "بستن", tint = OsPalette.textMuted)
                            }
                        }
                        Spacer(Modifier.height(OsSpacing.xs))
                        AuroraNavigationModel.overflowRows(experienceMode, historyAvailable).forEach { row ->
                            OsMoreRow(
                                icon = row.destination?.icon ?: Icons.Outlined.History,
                                label = row.label,
                                hint = row.hint,
                                onClick = {
                                    if (row.isHistory) onOpenHistory()
                                    else row.destination?.let(onSelect)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OsMoreRow(icon: ImageVector, label: String, hint: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OsRadius.sm))
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .padding(horizontal = OsSpacing.sm, vertical = OsSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OsSpacing.md)
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(auroraIceVioletBrush()),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = OsPalette.onAccent, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleMedium)
            if (hint.isNotBlank()) {
                Text(
                    hint,
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
