package com.path.player

import android.content.SharedPreferences
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import kotlin.math.roundToInt

enum class SubtitleTextColor(val label: String, val argb: Int) {
    WHITE("سفید", 0xFFFFFFFF.toInt()),
    YELLOW("زرد", 0xFFFFE280.toInt()),
    CYAN("فیروزه‌ای", 0xFF80E8EB.toInt())
}

enum class SubtitleEdgeStyle(val label: String) {
    OUTLINE("دورخط"),
    SHADOW("سایه"),
    NONE("بدون")
}

/** Pure, testable values handed to Media3's [CaptionStyleCompat]. */
data class SubtitleStyleSpec(
    val textColorArgb: Int,
    val backgroundColorArgb: Int,
    val edgeColorArgb: Int,
    val edgeType: Int,
    val typefaceStyle: Int,
    val fractionalTextSize: Float,
    val bottomPaddingFraction: Float
)

data class SubtitleAppearance(
    val fontScale: Float = 1.0f,
    val textColor: SubtitleTextColor = SubtitleTextColor.WHITE,
    val backgroundOpacity: Float = 0.62f,
    val bottomPaddingFraction: Float = 0.10f,
    val edgeStyle: SubtitleEdgeStyle = SubtitleEdgeStyle.OUTLINE,
    val bold: Boolean = true
) {
    fun normalized(): SubtitleAppearance = copy(
        fontScale = fontScale.takeIf { it.isFinite() }?.coerceIn(0.75f, 1.50f) ?: DEFAULT.fontScale,
        backgroundOpacity = backgroundOpacity.takeIf { it.isFinite() }?.coerceIn(0f, 0.90f)
            ?: DEFAULT.backgroundOpacity,
        bottomPaddingFraction = bottomPaddingFraction.takeIf { it.isFinite() }?.coerceIn(0.02f, 0.20f)
            ?: DEFAULT.bottomPaddingFraction
    )

    fun styleSpec(): SubtitleStyleSpec {
        val safe = normalized()
        val alpha = (safe.backgroundOpacity * 255f).roundToInt().coerceIn(0, 230)
        return SubtitleStyleSpec(
            textColorArgb = safe.textColor.argb,
            backgroundColorArgb = alpha shl 24,
            edgeColorArgb = AndroidColor.BLACK,
            edgeType = when (safe.edgeStyle) {
                SubtitleEdgeStyle.OUTLINE -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
                SubtitleEdgeStyle.SHADOW -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
                SubtitleEdgeStyle.NONE -> CaptionStyleCompat.EDGE_TYPE_NONE
            },
            typefaceStyle = if (safe.bold) Typeface.BOLD else Typeface.NORMAL,
            fractionalTextSize = (BASE_FRACTIONAL_TEXT_SIZE * safe.fontScale).coerceIn(0.045f, 0.085f),
            bottomPaddingFraction = safe.bottomPaddingFraction
        )
    }

    fun save(preferences: SharedPreferences) {
        val safe = normalized()
        preferences.edit()
            .putFloat(KEY_FONT_SCALE, safe.fontScale)
            .putString(KEY_TEXT_COLOR, safe.textColor.name)
            .putFloat(KEY_BACKGROUND_OPACITY, safe.backgroundOpacity)
            .putFloat(KEY_BOTTOM_PADDING, safe.bottomPaddingFraction)
            .putString(KEY_EDGE_STYLE, safe.edgeStyle.name)
            .putBoolean(KEY_BOLD, safe.bold)
            .apply()
    }

    companion object {
        val DEFAULT = SubtitleAppearance()

        /** Slightly larger than Media3's 0.0533 default for mixed Persian/Latin cues. */
        const val BASE_FRACTIONAL_TEXT_SIZE = 0.058f

        private const val KEY_FONT_SCALE = "font_scale"
        private const val KEY_TEXT_COLOR = "text_color"
        private const val KEY_BACKGROUND_OPACITY = "background_opacity"
        private const val KEY_BOTTOM_PADDING = "bottom_padding"
        private const val KEY_EDGE_STYLE = "edge_style"
        private const val KEY_BOLD = "bold"

        fun load(preferences: SharedPreferences): SubtitleAppearance {
            val color = runCatching {
                SubtitleTextColor.valueOf(
                    preferences.getString(KEY_TEXT_COLOR, null) ?: SubtitleTextColor.WHITE.name
                )
            }.getOrDefault(SubtitleTextColor.WHITE)
            val edge = runCatching {
                SubtitleEdgeStyle.valueOf(
                    preferences.getString(KEY_EDGE_STYLE, null) ?: SubtitleEdgeStyle.OUTLINE.name
                )
            }.getOrDefault(SubtitleEdgeStyle.OUTLINE)
            return SubtitleAppearance(
                fontScale = preferences.getFloat(KEY_FONT_SCALE, DEFAULT.fontScale),
                textColor = color,
                backgroundOpacity = preferences.getFloat(
                    KEY_BACKGROUND_OPACITY,
                    DEFAULT.backgroundOpacity
                ),
                bottomPaddingFraction = preferences.getFloat(
                    KEY_BOTTOM_PADDING,
                    DEFAULT.bottomPaddingFraction
                ),
                edgeStyle = edge,
                bold = preferences.getBoolean(KEY_BOLD, DEFAULT.bold)
            ).normalized()
        }
    }
}

@OptIn(UnstableApi::class)
fun PlayerView.applySubtitleAppearance(appearance: SubtitleAppearance) {
    val spec = appearance.styleSpec()
    val subtitle = subtitleView ?: return
    subtitle.setStyle(
        CaptionStyleCompat(
            spec.textColorArgb,
            spec.backgroundColorArgb,
            AndroidColor.TRANSPARENT,
            spec.edgeType,
            spec.edgeColorArgb,
            Typeface.create(Typeface.DEFAULT, spec.typefaceStyle)
        )
    )
    // User appearance overrides embedded caption styling on every supported track
    // (SRT, WebVTT, ASS/SSA, TTML). Track selection, cue timing and sync are untouched.
    subtitle.setApplyEmbeddedStyles(false)
    subtitle.setApplyEmbeddedFontSizes(false)
    subtitle.setFractionalTextSize(spec.fractionalTextSize)
    subtitle.setBottomPaddingFraction(spec.bottomPaddingFraction)
}
