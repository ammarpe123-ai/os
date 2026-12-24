package com.path.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.LocalOsMotion
import com.path.player.designsystem.OsGlassPanel
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsRadius
import com.path.player.designsystem.OsSpacing

/**
 * AURORA 3.0 shared sheet chrome.
 *
 * Every bottom sheet in OS uses this one body: a scrim that dismisses on tap, a glass panel with
 * pinned top corners, an optional drag handle, a title row with a labelled close target and the
 * caller's content. Reduced motion drops the slide and keeps only a fade, so nothing animates
 * forever and nothing overrides the system animator scale.
 *
 * This deliberately stays on stable Compose primitives (scrim + glass + slide) instead of
 * `ModalBottomSheet`, so behaviour is identical on every supported API level and the sheet can be
 * nested inside the player overlay without a second window. The close target keeps the 48 dp floor.
 */
@Composable
internal fun Aurora3Sheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    showDragHandle: Boolean = true,
    scrollable: Boolean = true,
    maxHeight: Dp = 560.dp,
    closeLabel: String = "بستن",
    content: @Composable ColumnScope.() -> Unit
) {
    val motion = LocalOsMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut()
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
                    fadeIn()
                },
                exit = if (motion.animated) {
                    slideOutVertically(targetOffsetY = { it }) + fadeOut()
                } else {
                    fadeOut()
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                OsGlassPanel(
                    modifier = modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) { detectTapGestures { } },
                    shape = RoundedCornerShape(topStart = OsRadius.sheet, topEnd = OsRadius.sheet)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (scrollable) {
                                    Modifier
                                        .heightIn(max = maxHeight)
                                        .verticalScroll(rememberScrollState())
                                } else {
                                    Modifier
                                }
                            )
                            .navigationBarsPadding()
                            .padding(OsSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (showDragHandle) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .width(38.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(OsPalette.glassBorder)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                title,
                                color = OsPalette.textPrimary,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(OsLayoutMetrics.MIN_TOUCH_TARGET_DP.dp)
                                    .clickable(onClick = onDismiss),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(closeLabel, color = OsPalette.accent, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        content()
                    }
                }
            }
        }
    }
}
