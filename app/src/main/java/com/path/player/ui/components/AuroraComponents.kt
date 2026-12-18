package com.path.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.LocalOsMotion
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsGlassPanel
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsRadius
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.designsystem.auroraPressScale
import com.path.player.designsystem.osAccentBrush

/** Primary AURORA action: accent sweep, clear content color, real pressed feedback. */
@Composable
internal fun OsPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(OsRadius.sm)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .auroraPressScale(interaction)
            .clip(shape)
            .then(
                if (enabled) {
                    Modifier.background(osAccentBrush())
                } else {
                    Modifier.background(OsPalette.disabledSurface)
                }
            )
            .border(BorderStroke(2.dp, if (focused) OsPalette.focus else Color.Transparent), shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .semantics {
                if (!enabled) disabled()
            }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (enabled) OsPalette.onAccent else OsPalette.disabledContent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text,
                color = if (enabled) OsPalette.onAccent else OsPalette.disabledContent,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Secondary action: matte raised surface with a hairline border. */
@Composable
internal fun OsSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(OsRadius.sm)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .auroraPressScale(interaction)
            .clip(shape)
            .background(if (enabled) OsPalette.surfaceRaised else OsPalette.disabledSurface)
            .border(BorderStroke(2.dp, if (focused) OsPalette.focus else Color.Transparent), shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .semantics { if (!enabled) disabled() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (enabled) OsPalette.accent else OsPalette.disabledContent,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text,
            color = if (enabled) OsPalette.textPrimary else OsPalette.disabledContent,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 48 dp icon action with an optional glass container, used in toolbars and overlays. */
@Composable
internal fun OsIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = OsPalette.textPrimary,
    container: Color = Color.Transparent,
    enabled: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .auroraPressScale(interaction)
            .clip(CircleShape)
            .background(container)
            .border(BorderStroke(2.dp, if (focused) OsPalette.focus else Color.Transparent), CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) tint else OsPalette.disabledContent,
            modifier = Modifier.size(22.dp)
        )
    }
}

/** AURORA toolbar with a mirrored back affordance and an optional glass container. */
@Composable
internal fun OsAuroraToolbar(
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
            OsIconAction(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "بازگشت",
                onClick = onBack,
                tint = OsPalette.textPrimary
            )
        }
        Column(
            modifier = Modifier.weight(1f).padding(start = if (onBack != null) 2.dp else 10.dp),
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

/** AURORA text input with consistent focus, error and disabled states. */
@Composable
internal fun OsInputField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    label: String? = null,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null
) {
    val colors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = OsPalette.textPrimary,
        unfocusedTextColor = OsPalette.textPrimary,
        disabledTextColor = OsPalette.disabledContent,
        cursorColor = OsPalette.accent,
        focusedBorderColor = OsPalette.accent,
        unfocusedBorderColor = OsPalette.border,
        disabledBorderColor = OsPalette.divider,
        errorBorderColor = OsPalette.error,
        focusedContainerColor = OsPalette.surface,
        unfocusedContainerColor = OsPalette.surface,
        disabledContainerColor = OsPalette.disabledSurface,
        errorContainerColor = OsPalette.surface,
        focusedLabelColor = OsPalette.accent,
        unfocusedLabelColor = OsPalette.textMuted,
        focusedLeadingIconColor = OsPalette.accent,
        unfocusedLeadingIconColor = OsPalette.textMuted,
        focusedTrailingIconColor = OsPalette.accent,
        unfocusedTrailingIconColor = OsPalette.textMuted,
        focusedPlaceholderColor = OsPalette.textMuted,
        unfocusedPlaceholderColor = OsPalette.textMuted,
        errorSupportingTextColor = OsPalette.error,
        focusedSupportingTextColor = OsPalette.textMuted,
        unfocusedSupportingTextColor = OsPalette.textMuted
    )
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = singleLine,
        isError = isError,
        shape = RoundedCornerShape(OsRadius.sm),
        textStyle = MaterialTheme.typography.bodyMedium,
        label = label?.let { { Text(it, style = MaterialTheme.typography.labelMedium) } },
        placeholder = placeholder?.let {
            { Text(it, style = MaterialTheme.typography.bodyMedium, color = OsPalette.textMuted) }
        },
        leadingIcon = leadingIcon?.let {
            { Icon(it, contentDescription = null, modifier = Modifier.size(20.dp)) }
        },
        trailingIcon = trailing,
        supportingText = supportingText?.let {
            { Text(it, style = MaterialTheme.typography.bodySmall) }
        },
        colors = colors
    )
}

/** Switch row with a full-width 48 dp touch target and truthful state semantics. */
@Composable
internal fun OsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(OsPalette.surfaceRaised),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (enabled) OsPalette.accent else OsPalette.disabledContent,
                modifier = Modifier.size(19.dp)
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                color = if (enabled) OsPalette.textPrimary else OsPalette.disabledContent,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                subtitle,
                color = if (enabled) OsPalette.textMuted else OsPalette.disabledContent,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OsPalette.onAccent,
                checkedTrackColor = OsPalette.accent,
                uncheckedThumbColor = OsPalette.metallic,
                uncheckedTrackColor = OsPalette.surfaceElevated,
                uncheckedBorderColor = OsPalette.border,
                disabledCheckedTrackColor = OsPalette.disabledSurface,
                disabledUncheckedTrackColor = OsPalette.disabledSurface
            )
        )
    }
}

internal enum class OsBadgeTone { ACCENT, SUCCESS, WARNING, ERROR, NEUTRAL }

/** Compact status badge used by the capability matrix and Studio status rows. */
@Composable
internal fun OsBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: OsBadgeTone = OsBadgeTone.NEUTRAL,
    icon: ImageVector? = null
) {
    val tint = when (tone) {
        OsBadgeTone.ACCENT -> OsPalette.accent
        OsBadgeTone.SUCCESS -> OsPalette.success
        OsBadgeTone.WARNING -> OsPalette.warning
        OsBadgeTone.ERROR -> OsPalette.error
        OsBadgeTone.NEUTRAL -> OsPalette.textSecondary
    }
    val container = when (tone) {
        OsBadgeTone.SUCCESS -> OsPalette.successContainer
        OsBadgeTone.WARNING -> OsPalette.warningContainer
        OsBadgeTone.ERROR -> OsPalette.errorContainer
        OsBadgeTone.ACCENT -> OsPalette.accentContainer
        OsBadgeTone.NEUTRAL -> OsPalette.surfaceRaised
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
        }
        Text(text, color = tint, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** Labelled technical value; keeps Latin/technical runs LTR inside the Persian layout. */
@Composable
internal fun OsKeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    technical: Boolean = false
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            label,
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(120.dp)
        )
        Text(
            if (technical) OsBidiText.isolateTechnical(value) else value,
            color = OsPalette.textPrimary,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
    }
}

/** AURORA dialog surface shared by confirmations, pickers and explanatory sheets. */
@Composable
internal fun OsDialogSurface(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onDismiss: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(OsRadius.lg),
        color = OsPalette.surfaceElevated,
        border = BorderStroke(1.dp, OsPalette.border)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleLarge)
                    if (subtitle != null) {
                        Text(subtitle, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (onDismiss != null) {
                    OsIconAction(
                        icon = Icons.Outlined.Close,
                        contentDescription = "بستن",
                        onClick = onDismiss,
                        tint = OsPalette.textMuted
                    )
                }
            }
            content()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}

/**
 * Bottom sheet built from stable primitives (scrim + glass panel + slide), so the
 * behaviour is identical on every supported API level and honors reduced motion.
 */
@Composable
internal fun OsBottomSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val motion = LocalOsMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = if (motion.animated) fadeIn() else fadeIn(androidx.compose.animation.core.tween(0)),
        exit = if (motion.animated) fadeOut() else fadeOut(androidx.compose.animation.core.tween(0))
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
                    fadeIn(androidx.compose.animation.core.tween(0))
                },
                exit = if (motion.animated) {
                    slideOutVertically(targetOffsetY = { it }) + fadeOut()
                } else {
                    fadeOut(androidx.compose.animation.core.tween(0))
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                OsGlassPanel(
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .pointerInput(Unit) { detectTapGestures { } },
                    shape = RoundedCornerShape(OsRadius.lg)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                title,
                                color = OsPalette.textPrimary,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f)
                            )
                            OsIconAction(
                                icon = Icons.Outlined.Close,
                                contentDescription = "بستن",
                                onClick = onDismiss,
                                tint = OsPalette.textMuted
                            )
                        }
                        content()
                    }
                }
            }
        }
    }
}

/** Single-select list row used by settings and pickers. */
@Composable
internal fun OsSelectableRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OsRadius.sm))
            .background(if (selected) OsPalette.accentContainer else Color.Transparent)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
                stateDescription = if (selected) "انتخاب‌شده" else "انتخاب‌نشده"
            }
            .defaultMinSize(minHeight = OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (leading != null) leading()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                color = if (selected) OsPalette.accent else OsPalette.textPrimary,
                style = MaterialTheme.typography.titleSmall
            )
            if (subtitle != null) {
                Text(subtitle, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (selected) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = OsPalette.accent, modifier = Modifier.size(18.dp))
        } else {
            Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = OsPalette.textMuted, modifier = Modifier.size(18.dp))
        }
    }
}

/** Section header with an accent rail and an optional action; eyebrow text is Persian. */
@Composable
internal fun OsAuroraSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(if (eyebrow != null) 30.dp else 20.dp)
                .clip(CircleShape)
                .background(osAccentBrush())
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (eyebrow != null) {
                Text(eyebrow, color = OsPalette.accent, style = MaterialTheme.typography.labelSmall)
            }
            Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleLarge)
        }
        action?.invoke()
    }
}

/** Raised information tile with an icon, title and short body. */
@Composable
internal fun OsInfoTile(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    tone: OsBadgeTone = OsBadgeTone.ACCENT
) {
    OsSpatialSurface(modifier = modifier, depth = OsDepth.RAISED) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = when (tone) {
                        OsBadgeTone.ERROR -> OsPalette.error
                        OsBadgeTone.WARNING -> OsPalette.warning
                        OsBadgeTone.SUCCESS -> OsPalette.success
                        else -> OsPalette.accent
                    },
                    modifier = Modifier.size(18.dp)
                )
                Text(title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
            }
            Text(body, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}
