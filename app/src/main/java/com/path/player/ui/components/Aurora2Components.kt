package com.path.player.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsRadius
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.designsystem.auroraHeroBrush
import com.path.player.designsystem.auroraIceVioletBrush
import com.path.player.designsystem.auroraMediaScrimBrush
import com.path.player.designsystem.osAccentBrush
import com.path.player.ui.aurora2.AuroraCollection
import com.path.player.ui.aurora2.AuroraHero
import com.path.player.ui.aurora2.AuroraHomeStat
import com.path.player.ui.aurora2.AuroraHomeStatKind

/** Large, calm page header used by every top-level AURORA 2.0 screen. */
@Composable
internal fun AuroraPageHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                OsIconAction(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "بازگشت",
                    onClick = onBack,
                    tint = OsPalette.textPrimary
                )
                Spacer(Modifier.width(4.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(auroraIceVioletBrush())
                    )
                    Text(
                        eyebrow,
                        color = OsPalette.auroraIce,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                Text(
                    title,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.headlineLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            actions()
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(OsPalette.auroraIce.copy(alpha = 0.45f), OsPalette.border.copy(alpha = 0.15f), Color.Transparent)
                    )
                )
        )
    }
}

/** Four compact, real measurements. Never rendered with invented values. */
@Composable
internal fun AuroraStatStrip(stats: List<AuroraHomeStat>, modifier: Modifier = Modifier) {
    if (stats.isEmpty()) return
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        stats.forEach { stat ->
            OsSpatialSurface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(OsRadius.sm),
                depth = OsDepth.BASE,
                color = OsPalette.surface.copy(alpha = if (OsPalette.isDark) 0.72f else 0.9f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        iconForStat(stat.kind),
                        contentDescription = null,
                        tint = OsPalette.auroraIce,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        stat.value,
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        stat.label,
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun iconForStat(kind: AuroraHomeStatKind): ImageVector = when (kind) {
    AuroraHomeStatKind.VIDEOS -> Icons.Outlined.VideoLibrary
    AuroraHomeStatKind.MOVIES -> Icons.Outlined.Movie
    AuroraHomeStatKind.EPISODES -> Icons.Outlined.LiveTv
    AuroraHomeStatKind.FOLDERS -> Icons.Outlined.FolderOpen
    AuroraHomeStatKind.FAVORITES -> Icons.Outlined.Favorite
    AuroraHomeStatKind.PLAYLISTS -> Icons.AutoMirrored.Outlined.PlaylistPlay
}

/**
 * Cinematic hero. A real thumbnail may sit behind a scrim; when it is absent the matte
 * accent gradient carries the surface. The primary action is always wired to real state.
 */
@Composable
internal fun AuroraHeroCard(
    hero: AuroraHero,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    media: (@Composable BoxScope.() -> Unit)? = null
) {
    val onHero = if (media != null || OsPalette.isDark) OsPalette.textOnMedia else OsPalette.textPrimary
    val onHeroSecondary = if (media != null || OsPalette.isDark) {
        OsPalette.textOnMedia.copy(alpha = 0.82f)
    } else {
        OsPalette.textSecondary
    }
    OsSpatialSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(OsRadius.lg),
        depth = OsDepth.FLOATING,
        color = OsPalette.card
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 196.dp)
                .background(auroraHeroBrush())
        ) {
            if (media != null) {
                media()
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(auroraMediaScrimBrush())
                )
            }
            Column(
                modifier = Modifier.fillMaxSize().padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(OsPalette.auroraIce)
                        )
                        Text(
                            hero.eyebrow,
                            color = if (media != null || OsPalette.isDark) OsPalette.textOnMedia else OsPalette.auroraIce,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        hero.title,
                        color = onHero,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        hero.subtitle,
                        color = onHeroSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hero.progress > 0f) {
                        AuroraProgressLine(hero.progress, trackColor = Color.White.copy(alpha = 0.22f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AuroraPrimaryPill(text = hero.primaryLabel, onClick = onPrimary)
                        if (secondaryLabel != null && onSecondary != null) {
                            AuroraSecondaryPill(text = secondaryLabel, onClick = onSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuroraPrimaryPill(text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .clip(CircleShape)
            .background(osAccentBrush())
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { role = Role.Button }
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = OsPalette.onAccent, modifier = Modifier.size(17.dp))
        Text(text, color = OsPalette.onAccent, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun AuroraSecondaryPill(text: String, onClick: () -> Unit) {
    val darkSurface = OsPalette.isDark
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .clip(CircleShape)
            .background(if (darkSurface) Color.White.copy(alpha = 0.14f) else OsPalette.surfaceRaised)
            .border(1.dp, if (darkSurface) Color.White.copy(alpha = 0.24f) else OsPalette.border, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            color = if (darkSurface) OsPalette.textOnMedia else OsPalette.textPrimary,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1
        )
    }
}

/** Progress with a quiet track and an icy-to-violet fill. */
@Composable
internal fun AuroraProgressLine(
    fraction: Float,
    modifier: Modifier = Modifier,
    trackColor: Color = OsPalette.surfaceSunken
) {
    val value = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
            .background(trackColor)
            .semantics { contentDescription = "پیشرفت ${OsNumbers.percent(value)}" }
    ) {
        Box(
            Modifier
                .fillMaxWidth(value)
                .height(5.dp)
                .clip(CircleShape)
                .background(auroraIceVioletBrush())
        )
    }
}

/** Compact action tile for Home quick actions and empty-state next steps. */
@Composable
internal fun AuroraActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    enabled: Boolean = true
) {
    OsSpatialSurface(
        modifier = modifier
            .clip(RoundedCornerShape(OsRadius.sm))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { role = Role.Button },
        shape = RoundedCornerShape(OsRadius.sm),
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(OsPalette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (enabled) OsPalette.accent else OsPalette.disabledContent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    label,
                    color = if (enabled) OsPalette.textPrimary else OsPalette.disabledContent,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hint != null) {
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
}

/** Real, explainable smart collection row. */
@Composable
internal fun AuroraCollectionCard(
    collection: AuroraCollection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OsSpatialSurface(
        modifier = modifier
            .clip(RoundedCornerShape(OsRadius.md))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(OsRadius.md),
        depth = OsDepth.RAISED,
        color = OsPalette.card
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = OsPalette.auroraIce, modifier = Modifier.size(15.dp))
                Text(
                    collection.title,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                collection.subtitle,
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "پخش از این مجموعه",
                color = OsPalette.accent,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

internal enum class AuroraNoticeTone { INFO, SUCCESS, WARNING, ERROR }

/** Inline status banner with a real next action. */
@Composable
internal fun AuroraNotice(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    tone: AuroraNoticeTone = AuroraNoticeTone.INFO,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val tint = when (tone) {
        AuroraNoticeTone.INFO -> OsPalette.auroraIce
        AuroraNoticeTone.SUCCESS -> OsPalette.success
        AuroraNoticeTone.WARNING -> OsPalette.warning
        AuroraNoticeTone.ERROR -> OsPalette.error
    }
    val container = when (tone) {
        AuroraNoticeTone.INFO -> OsPalette.surfaceRaised
        AuroraNoticeTone.SUCCESS -> OsPalette.successContainer
        AuroraNoticeTone.WARNING -> OsPalette.warningContainer
        AuroraNoticeTone.ERROR -> OsPalette.errorContainer
    }
    OsSpatialSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(OsRadius.sm),
        depth = OsDepth.BASE,
        color = container,
        borderColor = tint.copy(alpha = 0.32f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(13.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Icon(
                when (tone) {
                    AuroraNoticeTone.SUCCESS -> Icons.Outlined.CheckCircle
                    AuroraNoticeTone.WARNING -> Icons.Outlined.WarningAmber
                    AuroraNoticeTone.ERROR -> Icons.Outlined.ErrorOutline
                    AuroraNoticeTone.INFO -> Icons.Outlined.Info
                },
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text(message, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
                if (actionLabel != null && onAction != null) {
                    Text(
                        actionLabel,
                        color = tint,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
                            .clickable(role = Role.Button, onClick = onAction)
                            .padding(vertical = 8.dp),
                        textAlign = TextAlign.Start
                    )
                }
            }
        }
    }
}

/** Count pill used by section headers and filters. */
@Composable
internal fun AuroraCountBadge(count: Int, modifier: Modifier = Modifier) {
    Text(
        OsNumbers.count(count),
        modifier = modifier
            .clip(CircleShape)
            .background(OsPalette.surfaceRaised)
            .border(1.dp, OsPalette.border, CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        color = OsPalette.textSecondary,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1
    )
}

/** Empty-state illustration built from the same accent material as the rest of AURORA. */
@Composable
internal fun AuroraEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null
) {
    OsSpatialSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(OsRadius.lg),
        depth = OsDepth.ELEVATED,
        color = OsPalette.card
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(66.dp).clip(CircleShape).background(osAccentBrush()),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = OsPalette.onAccent, modifier = Modifier.size(30.dp))
            }
            Text(
                title,
                color = OsPalette.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Text(
                message,
                color = OsPalette.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                OsPrimaryButton(text = actionLabel, onClick = onAction)
            }
            if (secondaryLabel != null && onSecondary != null) {
                Text(
                    secondaryLabel,
                    color = OsPalette.accent,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
                        .clickable(role = Role.Button, onClick = onSecondary)
                        .padding(vertical = 8.dp)
                )
            }
        }
    }
}

/** Section heading with a real count badge and an optional action. */
@Composable
internal fun AuroraSectionHeading(
    title: String,
    eyebrow: String,
    count: Int,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(3.dp)
                .height(30.dp)
                .clip(CircleShape)
                .background(auroraIceVioletBrush())
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(eyebrow, color = OsPalette.auroraIce, style = MaterialTheme.typography.labelSmall)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleLarge)
                AuroraCountBadge(count)
            }
        }
        if (actionLabel != null && onAction != null) {
            Text(
                actionLabel,
                color = OsPalette.accent,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            )
        }
    }
}
