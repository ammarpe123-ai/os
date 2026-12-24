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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsRadius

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

@Composable
internal fun Aurora3MenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    trailingText: String? = null
) {
    val contentColor = when {
        !enabled -> OsPalette.textMuted.copy(alpha = 0.55f)
        destructive -> OsPalette.error
        else -> OsPalette.textPrimary
    }
    DropdownMenuItem(
        text = {
            Text(
                text,
                color = contentColor,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2
            )
        },
        onClick = onClick,
        modifier = modifier,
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
