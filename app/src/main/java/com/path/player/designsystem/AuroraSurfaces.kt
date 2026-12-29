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
    // AGS ambient intensity scales the three glows only; the base gradient stays readable so
    // "off" is a calmer surface, never a blank one.
    val graphics = LocalOsGraphics.current
    val ambient = graphics.normalizedAmbient
    val vignette = graphics.normalizedVignette
    val glowPrimary = colors.ambientPrimary.copy(alpha = colors.ambientPrimary.alpha * ambient)
    val glowSecondary = colors.ambientSecondary.copy(alpha = colors.ambientSecondary.alpha * ambient)
    val glowAccent = colors.accentGlow.copy(alpha = 0.10f * ambient)
    // Interface framing only: drawn behind the UI, under the content, and never over video.
    val vignetteColor = Color.Black.copy(alpha = vignette * if (colors.isDark) 0.85f else 0.55f)
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        listOf(colors.backgroundGlow, colors.background, colors.background)
                    )
                )
                if (ambient > 0f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowPrimary, Color.Transparent),
                            center = Offset(size.width * 0.88f, size.height * 0.04f),
                            radius = size.minDimension * 0.95f
                        ),
                        radius = size.minDimension * 0.95f,
                        center = Offset(size.width * 0.88f, size.height * 0.04f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowSecondary, Color.Transparent),
                            center = Offset(size.width * 0.08f, size.height * 0.42f),
                            radius = size.minDimension * 0.80f
                        ),
                        radius = size.minDimension * 0.80f,
                        center = Offset(size.width * 0.08f, size.height * 0.42f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowAccent, Color.Transparent),
                            center = Offset(size.width * 0.50f, size.height * 0.98f),
                            radius = size.minDimension * 0.70f
                        ),
                        radius = size.minDimension * 0.70f,
                        center = Offset(size.width * 0.50f, size.height * 0.98f)
                    )
                }
                if (vignette > 0f) {
                    // Edge-only darkening: fully transparent across the reading area, so text
                    // contrast in the middle of the screen is unaffected.
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color.Transparent, vignetteColor),
                            center = center,
                            radius = size.maxDimension * 0.72f
                        )
                    )
                }
            },
        content = content
    )
}

/** The shared AURORA accent sweep, used for brand marks and primary actions. */
@Composable
fun osAccentBrush(): Brush = Brush.linearGradient(
    listOf(LocalOsColors.current.accent, LocalOsColors.current.accentSecondary)
)

/** Icy-blue to soft-violet sweep for hero surfaces and selection indicators. */
@Composable
fun auroraIceVioletBrush(): Brush = Brush.linearGradient(
    listOf(LocalOsColors.current.auroraIce, LocalOsColors.current.auroraViolet)
)

/** Deep matte gradient behind hero media; readable in both themes without heavy blur. */
@Composable
fun auroraHeroBrush(): Brush {
    val colors = LocalOsColors.current
    return if (colors.isDark) {
        Brush.linearGradient(
            listOf(colors.accentContainer, colors.surfaceRaised, colors.surfaceSunken)
        )
    } else {
        Brush.linearGradient(
            listOf(colors.accentContainer, colors.surface, colors.surfaceRaised)
        )
    }
}

/** Bottom-up scrim used over thumbnails and video so text and chrome stay legible. */
@Composable
fun auroraMediaScrimBrush(): Brush = Brush.verticalGradient(
    listOf(Color.Transparent, LocalOsColors.current.mediaScrim)
)

/**
 * A barely-there diagonal sheen for prominent surfaces. It is static and low-alpha, so it
 * adds material depth without becoming decoration or a continuous animation.
 */
@Composable
fun Modifier.auroraSheen(intensity: Float = 0.05f): Modifier {
    val colors = LocalOsColors.current
    val sheen = colors.edgeHighlight.copy(alpha = colors.edgeHighlight.alpha * intensity)
    return this.drawBehind {
        drawRect(
            Brush.linearGradient(
                colors = listOf(sheen, Color.Transparent, Color.Transparent),
                start = Offset(0f, 0f),
                end = Offset(size.width * 1.15f, size.height * 1.4f)
            )
        )
    }
}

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
    // AGS depth scales shadow, edge highlight and sheen. Depth 0 is a flat surface with no
    // shadow work at all, which is what the Performance profile selects.
    val depthScale = LocalOsGraphics.current.normalizedDepth
    val top = if (colors.isDark) lerp(color, Color.White, 0.05f) else color
    val bottom = if (colors.isDark) color else lerp(color, colors.background, 0.035f)
    val borderAlpha = if (colors.isDark) depth.borderAlpha else depth.borderAlpha.coerceAtLeast(0.60f)
    val border = borderColor.copy(alpha = (borderColor.alpha * borderAlpha).coerceIn(0f, 1f))
    val highlight = colors.edgeHighlight.copy(
        alpha = (colors.edgeHighlight.alpha * depth.highlightAlpha * depthScale).coerceIn(0f, 1f)
    )
    val sheenIntensity = when (depth) {
        OsDepth.SUNKEN, OsDepth.BASE -> 0f
        OsDepth.RAISED -> 0.25f
        OsDepth.ELEVATED -> 0.45f
        OsDepth.FLOATING -> 0.6f
    } * depthScale
    val elevationDp = depth.elevationDp * depthScale
    Box(
        modifier = modifier
            .then(if (sheenIntensity > 0f) Modifier.auroraSheen(sheenIntensity) else Modifier)
            .then(
                if (elevationDp > 0f) {
                    Modifier.shadow(
                        elevation = elevationDp.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.10f),
                        spotColor = colors.accent.copy(alpha = if (colors.isDark) 0.16f else 0.07f)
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
    // AGS glass intensity scales translucency. Clamped so "glass" stays legible and "matte"
    // never becomes a fully opaque slab.
    val graphics = LocalOsGraphics.current
    val glass = graphics.normalizedGlass
    val baseAlpha = (if (colors.isDark) OsGlass.SURFACE_ALPHA else 0.94f) * glass
    val base = colors.glassSurface.copy(alpha = baseAlpha.coerceIn(0.35f, 1f))
    val highlight = colors.edgeHighlight.copy(alpha = OsGlass.HIGHLIGHT_ALPHA * glass)
    val liftElevation = 8.dp * graphics.normalizedDepth
    val lift = if (colors.isDark || liftElevation <= 0.dp) {
        Modifier
    } else {
        Modifier.shadow(
            elevation = liftElevation,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.10f),
            spotColor = colors.accent.copy(alpha = 0.08f)
        )
    }
    Box(
        modifier = modifier
            .then(lift)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(lerp(base, Color.White, 0.03f), base)))
            .border(
                BorderStroke(
                    1.dp,
                    colors.glassBorder.copy(alpha = if (colors.isDark) OsGlass.BORDER_ALPHA else 0.18f)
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
 * because the cap is wider than any phone in portrait or landscape. The inner column also
 * fills the available width up to the cap, so a page does not shrink-wrap its widest child.
 */
@Composable
fun OsContentFrame(
    modifier: Modifier = Modifier,
    maxWidth: androidx.compose.ui.unit.Dp = OsLayoutMetrics.CONTENT_MAX_WIDTH_DP.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = androidx.compose.ui.Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            content = content
        )
    }
}
