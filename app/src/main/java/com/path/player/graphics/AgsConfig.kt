package com.path.player.graphics

/**
 * AGS configuration — the Aurora Graphics & Spatial control center.
 *
 * Every field maps to a real, applied effect:
 *  - [motion] drives the motion tokens that already gate every animation.
 *  - [ambient] scales the interface backdrop glow drawn by `OsAmbientBackground`.
 *  - [glass] scales the opacity of every glass surface drawn by `OsGlassPanel`.
 *  - [videoFit] sets the Media3 `PlayerView` resize mode (the same value the player exposes).
 *
 * Nothing here claims an anti-aliasing, shadow, shader or colour-processing stage the app does
 * not have; those live in [AgsControlCatalog] with a truthful "not applied" status.
 */

/** Animation quality. Reduced collapses every motion token to zero. */
enum class AgsMotion(val storageValue: String, val label: String) {
    FULL("full", "کامل"),
    REDUCED("reduced", "کاهش‌یافته");

    val reduceMotion: Boolean get() = this == REDUCED

    companion object {
        fun fromStorage(value: String?): AgsMotion =
            entries.firstOrNull { it.storageValue == value } ?: FULL
    }
}

/** Interface ambient (cinematic) lighting intensity drawn behind every screen. */
enum class AgsAmbient(val storageValue: String, val label: String, val scale: Float) {
    OFF("off", "خاموش", 0f),
    SUBTLE("subtle", "ملایم", 0.55f),
    BALANCED("balanced", "متعادل", 1f),
    VIVID("vivid", "زنده", 1.4f);

    companion object {
        fun fromStorage(value: String?): AgsAmbient =
            entries.firstOrNull { it.storageValue == value } ?: BALANCED
    }
}

/** Glass-panel translucency. Lower multipliers are more translucent. */
enum class AgsGlass(val storageValue: String, val label: String, val scale: Float) {
    MATTE("matte", "مات", 1.25f),
    BALANCED("balanced", "متعادل", 1f),
    GLASS("glass", "شیشه‌ای", 0.6f);

    companion object {
        fun fromStorage(value: String?): AgsGlass =
            entries.firstOrNull { it.storageValue == value } ?: BALANCED
    }
}

/**
 * Video presentation fit, mirroring the Media3 `AspectRatioFrameLayout` resize modes this
 * build already exposes in Settings and the player overlay. The integer values match those
 * constants exactly (asserted by `AgsTuningTest`), so applying one is a real resize.
 */
enum class AgsVideoFit(
    val storageValue: String,
    val label: String,
    val resizeMode: Int
) {
    FIT("fit", "تناسب", MODE_FIT),
    FILL("fill", "پرکردن", MODE_FILL),
    ZOOM("zoom", "بزرگ‌نمایی", MODE_ZOOM),
    FIXED_WIDTH("fixed_width", "عرض ثابت", MODE_FIXED_WIDTH),
    FIXED_HEIGHT("fixed_height", "ارتفاع ثابت", MODE_FIXED_HEIGHT);

    companion object {
        fun fromStorage(value: String?): AgsVideoFit =
            entries.firstOrNull { it.storageValue == value } ?: FIT

        fun fromResizeMode(mode: Int): AgsVideoFit =
            entries.firstOrNull { it.resizeMode == mode } ?: FIT
    }
}

// Mirrors androidx.media3.ui.AspectRatioFrameLayout. File-level so the enum constructors can
// reference them before the companion object is initialized.
private const val MODE_FIT = 0
private const val MODE_FIXED_WIDTH = 1
private const val MODE_FIXED_HEIGHT = 2
private const val MODE_FILL = 3
private const val MODE_ZOOM = 4

/** The six independent graphics profiles. */
enum class AgsProfileId(
    val storageValue: String,
    val label: String,
    val description: String
) {
    CLASSIC(
        "classic", "کلاسیک",
        "حداقل جلوه: پویانمایی کامل، درخشش ملایم و شیشهٔ مات."
    ),
    AURORA(
        "aurora", "آرورا",
        "ظاهر پیش‌فرض OS: درخشش متعادل، شیشهٔ متعادل و پویانمایی کامل."
    ),
    SPATIAL(
        "spatial", "فضایی",
        "عمق بیشتر: درخشش زنده و شیشهٔ شفاف‌تر برای حس لایه‌ای."
    ),
    CINEMATIC(
        "cinematic", "سینمایی",
        "آرام و خوانا: درخشش ملایم، شیشهٔ مات و پویانمایی کاهش‌یافته."
    ),
    PERFORMANCE(
        "performance", "کارایی",
        "سبک‌ترین حالت: بدون درخشش، شیشهٔ مات و پویانمایی کاهش‌یافته."
    ),
    CUSTOM(
        "custom", "سفارشی",
        "پیکربندی خودت؛ هر تغییری که خودت اعمال کنی."
    );

    companion object {
        fun fromStorage(value: String?): AgsProfileId =
            entries.firstOrNull { it.storageValue == value } ?: AURORA
    }
}

/** A complete, independent graphics configuration. */
data class AgsConfiguration(
    val motion: AgsMotion = AgsMotion.FULL,
    val ambient: AgsAmbient = AgsAmbient.BALANCED,
    val glass: AgsGlass = AgsGlass.BALANCED,
    val videoFit: AgsVideoFit = AgsVideoFit.FIT
) {
    companion object {
        /** Identity tuning: matches the shipped interface with no AGS change applied. */
        val DEFAULT = AgsConfiguration()
    }
}

/** Per-profile factory defaults. Each profile starts from a distinct, real configuration. */
object AgsProfiles {
    val all: List<AgsProfileId> = AgsProfileId.entries

    fun defaultConfig(profile: AgsProfileId): AgsConfiguration = when (profile) {
        AgsProfileId.CLASSIC -> AgsConfiguration(
            motion = AgsMotion.FULL,
            ambient = AgsAmbient.SUBTLE,
            glass = AgsGlass.MATTE,
            videoFit = AgsVideoFit.FIT
        )

        AgsProfileId.AURORA -> AgsConfiguration(
            motion = AgsMotion.FULL,
            ambient = AgsAmbient.BALANCED,
            glass = AgsGlass.BALANCED,
            videoFit = AgsVideoFit.FIT
        )

        AgsProfileId.SPATIAL -> AgsConfiguration(
            motion = AgsMotion.FULL,
            ambient = AgsAmbient.VIVID,
            glass = AgsGlass.GLASS,
            videoFit = AgsVideoFit.FIT
        )

        AgsProfileId.CINEMATIC -> AgsConfiguration(
            motion = AgsMotion.REDUCED,
            ambient = AgsAmbient.SUBTLE,
            glass = AgsGlass.MATTE,
            videoFit = AgsVideoFit.FIT
        )

        AgsProfileId.PERFORMANCE -> AgsConfiguration(
            motion = AgsMotion.REDUCED,
            ambient = AgsAmbient.OFF,
            glass = AgsGlass.MATTE,
            videoFit = AgsVideoFit.FIT
        )

        AgsProfileId.CUSTOM -> AgsConfiguration.DEFAULT
    }

    fun defaults(): Map<AgsProfileId, AgsConfiguration> =
        all.associateWith(::defaultConfig)
}
