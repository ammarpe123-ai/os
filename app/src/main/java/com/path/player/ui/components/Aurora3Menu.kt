package com.path.player.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.LocalOsColors
import com.path.player.designsystem.OsColors
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsRadius
import com.path.player.designsystem.osFocusRing

/**
 * AURORA 3.0 menu vocabulary.
 *
 * An overflow menu used to inherit Material defaults, so its container, radius and elevation
 * disagreed with every card and sheet in the app. This wrapper pins the surface and item style
 * once; [Aurora3MenuItem] keeps the Persian text, an optional icon and the 48 dp row height, and
 * a disabled item is announced as disabled rather than silently doing nothing.
 *
 * The platform popup owns dismissal (outside tap, Back, Escape), so reduced-motion and focus
 * behaviour come from the system instead of a hand-rolled popup.
 */
@Composable
internal fun Aurora3Menu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = RoundedCornerShape(OsRadius.md),
        containerColor = OsPalette.surfaceElevated,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, OsPalette.border)
    ) {
        content()
    }
}

/**
 * The single visual state of a menu row. Precedence is deliberate: a disabled row never looks
 * like a live action, and a destructive row never borrows the ordinary accent.
 */
internal enum class Aurora3MenuEmphasis { DISABLED, DESTRUCTIVE, SELECTED, NORMAL }

internal fun aurora3MenuEmphasis(
    enabled: Boolean,
    destructive: Boolean,
    selected: Boolean
): Aurora3MenuEmphasis = when {
    !enabled -> Aurora3MenuEmphasis.DISABLED
    destructive -> Aurora3MenuEmphasis.DESTRUCTIVE
    selected -> Aurora3MenuEmphasis.SELECTED
    else -> Aurora3MenuEmphasis.NORMAL
}

internal fun aurora3MenuFontWeight(emphasis: Aurora3MenuEmphasis): FontWeight = when (emphasis) {
    Aurora3MenuEmphasis.SELECTED -> FontWeight.SemiBold
    Aurora3MenuEmphasis.NORMAL -> FontWeight.Normal
    Aurora3MenuEmphasis.DESTRUCTIVE -> FontWeight.Normal
    Aurora3MenuEmphasis.DISABLED -> FontWeight.Normal
}

/** Pure colour mapping so the menu vocabulary is testable without a Compose host. */
internal object Aurora3MenuTones {
    fun contentColor(emphasis: Aurora3MenuEmphasis, colors: OsColors): Color = when (emphasis) {
        Aurora3MenuEmphasis.DISABLED -> colors.textMuted.copy(alpha = 0.55f)
        Aurora3MenuEmphasis.DESTRUCTIVE -> colors.error
        Aurora3MenuEmphasis.SELECTED -> colors.accent
        Aurora3MenuEmphasis.NORMAL -> colors.textPrimary
    }
}

@Composable
internal fun Aurora3MenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    selected: Boolean = false,
    trailingText: String? = null,
    textMaxLines: Int = 2,
    textOverflow: TextOverflow = TextOverflow.Ellipsis
) {
    val emphasis = aurora3MenuEmphasis(enabled = enabled, destructive = destructive, selected = selected)
    val contentColor = Aurora3MenuTones.contentColor(emphasis, LocalOsColors.current)
    DropdownMenuItem(
        text = {
            Text(
                text,
                color = contentColor,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = aurora3MenuFontWeight(emphasis),
                maxLines = textMaxLines,
                overflow = textOverflow
            )
        },
        onClick = onClick,
        modifier = modifier.osFocusRing(MaterialTheme.shapes.small),
        enabled = enabled,
        leadingIcon = if (icon != null) {
            {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(19.dp))
            }
        } else {
            null
        },
        trailingIcon = if (trailingText != null) {
            {
                Text(
                    trailingText,
                    color = if (enabled) OsPalette.textMuted else contentColor,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        } else {
            null
        }
    )
}

/** Shared destructive item: error text, still a normal enabled button. */
@Composable
internal fun Aurora3DestructiveMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Aurora3MenuItem(
        text = text,
        onClick = onClick,
        modifier = modifier,
        icon = icon,
        destructive = true
    )
}
