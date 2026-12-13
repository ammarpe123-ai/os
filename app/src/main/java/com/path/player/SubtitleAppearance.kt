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

data class SubtitleAppearance(
    val fontScale: Float = 1.0f,
    val textColor: SubtitleTextColor = SubtitleTextColor.WHITE,
    val backgroundOpacity: Float = 0.58f,
    val bottomPaddingFraction: Float = 0.08f
) {
    fun normalized(): SubtitleAppearance = copy(
        fontScale = fontScale.takeIf { it.isFinite() }?.coerceIn(0.75f, 1.50f) ?: DEFAULT.fontScale,
        backgroundOpacity = backgroundOpacity.takeIf { it.isFinite() }?.coerceIn(0f, 0.90f) ?: DEFAULT.backgroundOpacity,
        bottomPaddingFraction = bottomPaddingFraction.takeIf { it.isFinite() }?.coerceIn(0.02f, 0.20f) ?: DEFAULT.bottomPaddingFraction
    )

    fun save(preferences: SharedPreferences) {
        val safe = normalized()
        preferences.edit()
            .putFloat(KEY_FONT_SCALE, safe.fontScale)
            .putString(KEY_TEXT_COLOR, safe.textColor.name)
            .putFloat(KEY_BACKGROUND_OPACITY, safe.backgroundOpacity)
            .putFloat(KEY_BOTTOM_PADDING, safe.bottomPaddingFraction)
            .apply()
    }

    companion object {
        val DEFAULT = SubtitleAppearance()
        private const val KEY_FONT_SCALE = "font_scale"
        private const val KEY_TEXT_COLOR = "text_color"
        private const val KEY_BACKGROUND_OPACITY = "background_opacity"
        private const val KEY_BOTTOM_PADDING = "bottom_padding"

        fun load(preferences: SharedPreferences): SubtitleAppearance {
            val color = runCatching {
                SubtitleTextColor.valueOf(preferences.getString(KEY_TEXT_COLOR, null) ?: SubtitleTextColor.WHITE.name)
            }.getOrDefault(SubtitleTextColor.WHITE)
            return SubtitleAppearance(
                fontScale = preferences.getFloat(KEY_FONT_SCALE, DEFAULT.fontScale),
                textColor = color,
                backgroundOpacity = preferences.getFloat(KEY_BACKGROUND_OPACITY, DEFAULT.backgroundOpacity),
                bottomPaddingFraction = preferences.getFloat(KEY_BOTTOM_PADDING, DEFAULT.bottomPaddingFraction)
            ).normalized()
        }
    }
}

@OptIn(UnstableApi::class)
fun PlayerView.applySubtitleAppearance(appearance: SubtitleAppearance) {
    val safe = appearance.normalized()
    val subtitle = subtitleView ?: return
    val alpha = (safe.backgroundOpacity * 255f).roundToInt().coerceIn(0, 230)
    val background = AndroidColor.argb(alpha, 0, 0, 0)
    subtitle.setStyle(
        CaptionStyleCompat(
            safe.textColor.argb,
            background,
            AndroidColor.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_OUTLINE,
            AndroidColor.BLACK,
            Typeface.DEFAULT
        )
    )
    subtitle.setApplyEmbeddedStyles(false)
    subtitle.setApplyEmbeddedFontSizes(false)
    subtitle.setFractionalTextSize((0.0533f * safe.fontScale).coerceIn(0.040f, 0.080f))
    subtitle.setBottomPaddingFraction(safe.bottomPaddingFraction)
}
