package com.path.player.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsColors
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsRadius
import com.path.player.designsystem.OsSpacing
import com.path.player.designsystem.auroraPressScale

/**
 * AURORA 3.0 dialog vocabulary: pick / confirm / warning / destructive.
 *
 * Before this file every screen built its own `AlertDialog`, so the confirm colour, the dismiss
 * wording ("لغو" vs "انصراف") and the emphasis of a destructive action all drifted. Screens now
 * state a [OsDialogTone] and the shared surface supplies the colour, icon, spacing and button
 * emphasis.
 *
 * Back handling, the focus trap and the window-level dismissal all stay with the platform
 * `AlertDialog`, which is the only implementation that is correct for both TalkBack focus and
 * the system Back gesture. Dialog windows fade with the system animator scale, so a device with
 * animations disabled gets no transition without extra work here.
 */
internal enum class OsDialogTone { CONFIRM, WARNING, DESTRUCTIVE }

/**
 * Resolved colours for a tone. Pure so `OsDialogToneTest` can prove that a destructive dialog is
 * never rendered with the ordinary accent and that both themes keep readable text.
 */
internal data class OsDialogToneSpec(
    val accent: Color,
    val container: Color,
    val content: Color,
    /** Destructive and warning dialogs require a deliberate confirm press. */
    val requiresExplicitAck: Boolean
)

internal object OsDialogTones {
    fun spec(tone: OsDialogTone, colors: OsColors): OsDialogToneSpec = when (tone) {
        OsDialogTone.CONFIRM -> OsDialogToneSpec(
            accent = colors.accent,
            container = colors.surfaceElevated,
            content = colors.textPrimary,
            requiresExplicitAck = false
        )

        OsDialogTone.WARNING -> OsDialogToneSpec(
            accent = colors.warning,
            container = colors.surfaceElevated,
            content = colors.textPrimary,
            requiresExplicitAck = true
        )

        OsDialogTone.DESTRUCTIVE -> OsDialogToneSpec(
            accent = colors.error,
            container = colors.surfaceElevated,
            content = colors.textPrimary,
            requiresExplicitAck = true
        )
    }

    fun icon(tone: OsDialogTone): ImageVector = when (tone) {
        OsDialogTone.CONFIRM -> Icons.Outlined.HelpOutline
        OsDialogTone.WARNING -> Icons.Outlined.WarningAmber
        OsDialogTone.DESTRUCTIVE -> Icons.Outlined.DeleteOutline
    }
}

/**
 * One dialog shell for the whole app.
 *
 * [content] replaces the message body when a dialog needs an input or a list (rename, picker);
 * the surrounding chrome, button emphasis and tone colour stay identical.
 */
@Composable
internal fun Aurora3Dialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    tone: OsDialogTone = OsDialogTone.CONFIRM,
    message: String? = null,
    confirmLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    dismissLabel: String = "انصراف",
    leadingIcon: ImageVector? = OsDialogTones.icon(tone),
    content: (@Composable () -> Unit)? = null
) {
    val colors = com.path.player.designsystem.LocalOsColors.current
    val spec = OsDialogTones.spec(tone, colors)
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        shape = RoundedCornerShape(OsRadius.lg),
        containerColor = spec.container,
        tonalElevation = 0.dp,
        titleContentColor = spec.content,
        textContentColor = OsPalette.textSecondary,
        icon = if (leadingIcon != null) {
            {
                Icon(
                    leadingIcon,
                    contentDescription = null,
                    tint = spec.accent,
                    modifier = Modifier.size(24.dp)
                )
            }
        } else {
            null
        },
        title = {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = spec.content,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            when {
                content != null -> content()
                message != null -> Text(message, style = MaterialTheme.typography.bodyMedium)
                else -> Unit
            }
        },
        confirmButton = {
            if (confirmLabel != null && onConfirm != null) {
                Aurora3DialogButton(
                    text = confirmLabel,
                    onClick = onConfirm,
                    enabled = confirmEnabled,
                    tone = tone
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    dismissLabel,
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    )
}

/**
 * The emphasis-carrying button inside a dialog. A destructive confirm is filled with the error
 * role (never the accent) and keeps the 48 dp floor.
 */
@Composable
private fun Aurora3DialogButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    tone: OsDialogTone
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(OsRadius.sm)
    val container = when {
        !enabled -> OsPalette.disabledSurface
        tone == OsDialogTone.DESTRUCTIVE -> OsPalette.error
        tone == OsDialogTone.WARNING -> OsPalette.warning
        else -> OsPalette.accent
    }
    // In dark mode onAccent is near-black, which is also the right content colour on the error
    // and warning roles; light mode uses white for all three.
    val contentColor = when {
        !enabled -> OsPalette.disabledContent
        tone == OsDialogTone.DESTRUCTIVE -> OsPalette.onError
        else -> OsPalette.onAccent
    }
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .auroraPressScale(interaction)
            .clip(shape)
            .background(container)
            .border(BorderStroke(2.dp, if (focused) OsPalette.focus else Color.Transparent), shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .semantics { if (!enabled) disabled() }
            .padding(horizontal = 18.dp, vertical = OsSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text,
            color = contentColor,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
