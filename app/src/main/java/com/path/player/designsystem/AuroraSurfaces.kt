package com.path.player.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * The layered AURORA backdrop: a vertical obsidian/pearl wash plus two restrained ambient
 * glows (Aurora Blue and Soft Violet). No blur and no continuous animation, so it stays
 * cheap and does not compete with content.
 */
@Composable
fun OsAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalOsColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        listOf(colors.backgroundGlow, colors.background, colors.background)
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.ambientPrimary, Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.04f),
                        radius = size.minDimension * 0.95f
                    ),
                    radius = size.minDimension * 0.95f,
                    center = Offset(size.width * 0.88f, size.height * 0.04f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.ambientSecondary, Color.Transparent),
                        center = Offset(size.width * 0.08f, size.height * 0.42f),
                        radius = size.minDimension * 0.80f
                    ),
                    radius = size.minDimension * 0.80f,
                    center = Offset(size.width * 0.08f, size.height * 0.42f)
                )
            },
        content = content
    )
}

/** The shared AURORA accent sweep, used for brand marks and primary actions. */
@Composable
fun osAccentBrush(): Brush = Brush.linearGradient(
    listOf(LocalOsColors.current.accent, LocalOsColors.current.accentSecondary)
)

/** A calm, matte surface with a hairline border and a single top edge highlight. */
@Composable
fun OsSpatialSurface(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    depth: OsDepth = OsDepth.RAISED,
    color: Color = OsPalette.card,
    borderColor: Color = OsPalette.border,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalOsColors.current
    val top = if (colors.isDark) lerp(color, Color.White, 0.045f) else color
    val border = borderColor.copy(alpha = (borderColor.alpha * depth.borderAlpha).coerceIn(0f, 1f))
    val highlight = colors.edgeHighlight.copy(alpha = colors.edgeHighlight.alpha * depth.highlightAlpha)
    Box(
        modifier = modifier
            .then(
                if (depth.elevationDp > 0) {
                    Modifier.shadow(
                        elevation = depth.elevationDp.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.16f),
                        spotColor = colors.accent.copy(alpha = if (colors.isDark) 0.16f else 0.10f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top, color)))
            .border(BorderStroke(1.dp, border), shape)
    ) {
        if (highlight.alpha > 0f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to highlight,
                            0.32f to Color.Transparent
                        )
                    )
            )
        }
        content()
    }
}

/** Restrained translucent panel for toolbars, sheets and floating transport controls. */
@Composable
fun OsGlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalOsColors.current
    val base = colors.glassSurface.copy(
        alpha = if (colors.isDark) OsGlass.SURFACE_ALPHA else 0.92f
    )
    val highlight = colors.edgeHighlight.copy(alpha = OsGlass.HIGHLIGHT_ALPHA)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(lerp(base, Color.White, 0.03f), base)))
            .border(
                BorderStroke(
                    1.dp,
                    colors.glassBorder.copy(alpha = if (colors.isDark) OsGlass.BORDER_ALPHA else 0.14f)
                ),
                shape
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0f to highlight, 0.28f to Color.Transparent))
        )
        content()
    }
}

/** Hairline separator that reads as a material seam rather than a line. */
@Composable
fun OsHairlineDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(OsPalette.divider)
    )
}

/**
 * Subtle press feedback. The scale change is small on purpose: it confirms the touch
 * without moving the layout or feeling toy-like. Collapses to identity under reduced
 * motion.
 */
@Composable
fun Modifier.auroraPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.975f
): Modifier {
    val motion = LocalOsMotion.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion.animated) pressedScale else 1f,
        animationSpec = tween(durationMillis = motion.pressMs),
        label = "aurora-press-scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Convenience: a pill-shaped glass toolbar used by the player and Studio headers. */
@Composable
fun OsGlassPill(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    OsGlassPanel(
        modifier = modifier,
        shape = RoundedCornerShape(OsRadius.pill),
        content = content
    )
}

/**
 * Centers app content and caps its measure on expanded windows. Phones are unaffected
 * because the cap is wider than any phone in portrait or landscape.
 */
@Composable
fun OsContentFrame(
    modifier: Modifier = Modifier,
    maxWidth: androidx.compose.ui.unit.Dp = 1240.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = androidx.compose.ui.Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = maxWidth),
            content = content
        )
    }
}
