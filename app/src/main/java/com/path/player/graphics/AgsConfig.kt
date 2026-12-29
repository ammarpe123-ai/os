package com.path.player.graphics

/**
 * AGS configuration — the Aurora Graphics & Spatial control center.
 *
 * Every field maps to a real, applied *interface* effect:
 *  - [motion] drives the motion tokens that already gate every animation.
 *  - [ambient] scales the interface backdrop glow drawn by `OsAmbientBackground`.
 *  - [glass] scales the opacity of every glass surface drawn by `OsGlassPanel`.
 *  - [depth] scales surface shadow, edge highlight and sheen in `OsSpatialSurface`.
 *  - [vignette] frames the interface with a soft edge darkening in `OsAmbientBackground`.
 *
 * AGS owns interface presentation only. It has no field, mapping or side effect that can change
 * video playback: resize mode, crop/zoom, aspect ratio, decoder, Surface, HDR or colour are not
 * part of this model, so activating a profile cannot alter them. Video fit stays a standalone
 * player setting in the player's own preference file (`os_player_settings`).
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
 * Interface depth: how strongly surfaces cast shadow, highlight their top edge and catch the
 * diagonal sheen. Purely a Compose drawing property — it never touches video surfaces.
 */
enum class AgsDepth(val storageValue: String, val label: String, val scale: Float) {
    FLAT("flat", "مسطح", 0f),
    RAISED("raised", "برجسته", 1f),
    DEEP("deep", "عمیق", 1.35f);

    companion object {
        fun fromStorage(value: String?): AgsDepth =
            entries.firstOrNull { it.storageValue == value } ?: RAISED
    }
}

/**
 * Interface vignette: a soft darkening toward the screen edges that frames the content.
 * Drawn behind the UI only; video is composited above it, untouched.
 */
enum class AgsVignette(val storageValue: String, val label: String, val scale: Float) {
    NONE("none", "بدون قاب", 0f),
    SOFT("soft", "ملایم", 0.18f),
    STRONG("strong", "قوی", 0.34f);

    companion object {
        fun fromStorage(value: String?): AgsVignette =
            entries.firstOrNull { it.storageValue == value } ?: NONE
    }
}

/** The six independent graphics profiles. */
enum class AgsProfileId(
    val storageValue: String,
    val label: String,
    val description: String
) {
    CLASSIC(
        "classic", "کلاسیک",
        "حداقل جلوه: پویانمایی کامل، درخشش ملایم، شیشهٔ مات و عمق معمولی."
    ),
    AURORA(
        "aurora", "آرورا",
        "ظاهر پیش‌فرض OS: درخشش متعادل، شیشهٔ متعادل، عمق معمولی و بدون قاب."
    ),
    SPATIAL(
        "spatial", "فضایی",
        "عمق بیشتر: درخشش زنده، شیشهٔ شفاف‌تر، سایهٔ عمیق و قاب لبهٔ ملایم."
    ),
    CINEMATIC(
        "cinematic", "سینمایی",
        "آرام و کادردار: درخشش ملایم، شیشهٔ مات، پویانمایی کاهش‌یافته و قاب لبهٔ قوی."
    ),
    PERFORMANCE(
        "performance", "کارایی",
        "سبک‌ترین رابط: بدون درخشش، بدون سایه، بدون قاب و پویانمایی کاهش‌یافته. فقط رابط."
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

/** A complete, independent graphics configuration. Interface-only by construction. */
data class AgsConfiguration(
    val motion: AgsMotion = AgsMotion.FULL,
    val ambient: AgsAmbient = AgsAmbient.BALANCED,
    val glass: AgsGlass = AgsGlass.BALANCED,
    val depth: AgsDepth = AgsDepth.RAISED,
    val vignette: AgsVignette = AgsVignette.NONE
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
        // Matte, near-flat, barely-there glow: the most restrained full-motion look.
        AgsProfileId.CLASSIC -> AgsConfiguration(
            motion = AgsMotion.FULL,
            ambient = AgsAmbient.SUBTLE,
            glass = AgsGlass.MATTE,
            depth = AgsDepth.RAISED,
            vignette = AgsVignette.NONE
        )

        // The shipped OS look: balanced glow, balanced glass, standard depth, no framing.
        AgsProfileId.AURORA -> AgsConfiguration(
            motion = AgsMotion.FULL,
            ambient = AgsAmbient.BALANCED,
            glass = AgsGlass.BALANCED,
            depth = AgsDepth.RAISED,
            vignette = AgsVignette.NONE
        )

        // Layered and airy: vivid glow, translucent glass, deeper shadows, soft edge framing.
        AgsProfileId.SPATIAL -> AgsConfiguration(
            motion = AgsMotion.FULL,
            ambient = AgsAmbient.VIVID,
            glass = AgsGlass.GLASS,
            depth = AgsDepth.DEEP,
            vignette = AgsVignette.SOFT
        )

        // Calm and framed: quiet glow, matte glass, reduced motion, strong vignette.
        AgsProfileId.CINEMATIC -> AgsConfiguration(
            motion = AgsMotion.REDUCED,
            ambient = AgsAmbient.SUBTLE,
            glass = AgsGlass.MATTE,
            depth = AgsDepth.RAISED,
            vignette = AgsVignette.STRONG
        )

        // Lightest interface: no glow, no shadows, no framing, reduced motion. UI only.
        AgsProfileId.PERFORMANCE -> AgsConfiguration(
            motion = AgsMotion.REDUCED,
            ambient = AgsAmbient.OFF,
            glass = AgsGlass.MATTE,
            depth = AgsDepth.FLAT,
            vignette = AgsVignette.NONE
        )

        // Starts neutral so the user builds their own look; every field is editable.
        AgsProfileId.CUSTOM -> AgsConfiguration.DEFAULT
    }

    fun defaults(): Map<AgsProfileId, AgsConfiguration> =
        all.associateWith(::defaultConfig)
}
