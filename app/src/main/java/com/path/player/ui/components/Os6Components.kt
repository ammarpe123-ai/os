package com.path.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsA11y
import com.path.player.designsystem.OsActionId
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsRadius
import com.path.player.designsystem.OsSpacing
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.designsystem.osPlayerChrome
import com.path.player.designsystem.osPrismBrush
import com.path.player.designsystem.osPrismEdgeBrush

/**
 * The PRISM mark: three ascending bars inside a rounded glass tile. It is drawn as vectors so
 * no bitmap assets ship and it stays crisp at every density. Purely decorative — callers must
 * provide their own accessible label when the mark is the only content.
 */
@Composable
internal fun OsPrismMark(modifier: Modifier = Modifier, size: Dp = 30.dp) {
    val brush = osPrismBrush()
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(OsPalette.accentContainer.copy(alpha = if (OsPalette.isDark) 0.55f else 0.9f)),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.size(size * 0.62f)) {
            drawPrismBars(brush)
        }
    }
}

private fun DrawScope.drawPrismBars(brush: Brush) {
    val barWidth = size.width * 0.2f
    val gap = size.width * 0.12f
    val total = barWidth * 3f + gap * 2f
    val start = (size.width - total) / 2f
    val heights = listOf(0.58f, 1f, 0.76f)
    heights.forEachIndexed { index, fraction ->
        val left = start + index * (barWidth + gap)
        val top = size.height * (1f - fraction)
        drawRoundRect(
            brush = brush,
            topLeft = Offset(left, top),
            size = Size(barWidth, size.height - top),
            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
        )
    }
}

/**
 * The single AURORA 3.0 page header: Persian eyebrow, brand mark and a refracted hairline.
 *
 * Every surface uses this one implementation — top-level tabs, Studio sub-pages, history and
 * playlist screens — and it is the only header composable left in the app: the earlier
 * `OsTopBar`, `OsScreenHeader`, `OsAuroraToolbar`, `AuroraPageHeader` and `StudioSubHeader`
 * wrappers were folded into it. [eyebrow] is nullable because a compact toolbar has no room
 * for one.
 */
@Composable
internal fun Os6PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                OsIconAction(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = OsA11y.label(OsActionId.BACK),
                    onClick = onBack,
                    tint = OsPalette.textPrimary
                )
                Spacer(Modifier.width(OsSpacing.xs))
            }
            OsPrismMark()
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (!eyebrow.isNullOrBlank()) {
                    Text(
                        eyebrow,
                        color = OsPalette.auroraIce,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                .background(osPrismEdgeBrush())
        )
    }
}

/**
 * A single, prominent affordance that opens media intelligence search. It is one tap and one
 * accessible button, never a fake text field: the real query input lives on the search screen.
 */
@Composable
internal fun Os6CommandBar(
    hint: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null
) {
    OsSpatialSurface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .clip(RoundedCornerShape(OsRadius.md))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = "جست‌وجوی هوشمند رسانه"
            },
        shape = RoundedCornerShape(OsRadius.md),
        depth = OsDepth.RAISED,
        color = OsPalette.surfaceRaised
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = OsSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OsSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(osPrismBrush()),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = null,
                    tint = OsPalette.onAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    hint,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (supporting != null) {
                    Text(
                        supporting,
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = null,
                tint = OsPalette.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Small status pill used for real, measured facts (for example transcript availability). */
@Composable
internal fun Os6StatusPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tone: Os6PillTone = Os6PillTone.NEUTRAL,
    compact: Boolean = true
) {
    val overlay = osPlayerChrome()
    val (container, content) = when (tone) {
        Os6PillTone.NEUTRAL -> OsPalette.surfaceElevated to OsPalette.textSecondary
        Os6PillTone.ACCENT -> OsPalette.accentContainer to OsPalette.textPrimary
        Os6PillTone.SUCCESS -> OsPalette.successContainer to OsPalette.success
        Os6PillTone.WARNING -> OsPalette.warningContainer to OsPalette.warning
        // Over media the pill sits on a black scrim in both themes, so it must not read the
        // theme surface: a light-theme surface would vanish against the video.
        Os6PillTone.OVERLAY -> overlay.overlayPillContainer to overlay.overlayPillContent
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(OsRadius.pill))
            .background(container)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(13.dp))
        }
        Text(
            text,
            color = content,
            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
            maxLines = if (compact) 1 else 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal enum class Os6PillTone { NEUTRAL, ACCENT, SUCCESS, WARNING, OVERLAY }
