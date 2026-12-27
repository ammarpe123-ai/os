package com.path.player.graphics

/**
 * Truthful snapshot of what this device reports about its graphics stack. Every field comes
 * from a real platform read (EGL/GLES, `PackageManager`, `Build`, `MediaCodecList`); the
 * conservative [unknown] value is used until the probe finishes.
 */
data class AgsDeviceCapabilities(
    /** e.g. "3.2" from `ActivityManager.deviceConfigurationInfo.glEsVersion`. */
    val glEsVersion: String,
    /** `GL_VENDOR` read from a real EGL context, or null when unavailable. */
    val gpuVendor: String?,
    /** `GL_RENDERER` read from a real EGL context, or null when unavailable. */
    val gpuRenderer: String?,
    /** `GL_VERSION` read from a real EGL context, or null when unavailable. */
    val glVersion: String?,
    val vulkanSupported: Boolean,
    val supportedAbis: List<String>,
    val hdrDecodeSupported: Boolean,
    val pictureInPictureSupported: Boolean,
    val probedOnApi: Int
) {
    init {
        require(probedOnApi >= 1) { "API level must be positive." }
    }

    val hasGpuIdentity: Boolean get() = !gpuRenderer.isNullOrBlank()

    companion object {
        fun unknown(apiLevel: Int): AgsDeviceCapabilities = AgsDeviceCapabilities(
            glEsVersion = "",
            gpuVendor = null,
            gpuRenderer = null,
            glVersion = null,
            vulkanSupported = false,
            supportedAbis = emptyList(),
            hdrDecodeSupported = false,
            pictureInPictureSupported = false,
            probedOnApi = apiLevel.coerceAtLeast(1)
        )
    }
}

/** What a rendering technology actually is — never conflate these roles. */
enum class AgsTechRole(val label: String) {
    FRAMEWORK("چارچوب رابط"),
    GRAPHICS_API("رابط گرافیکی"),
    RENDER_ENGINE("موتور رندر"),
    TRANSLATION("لایهٔ ترجمه")
}

/** Truthful availability of a rendering technology on this build/device. */
enum class AgsTechStatus(val label: String) {
    ACTIVE("فعال در OS"),
    PLATFORM_AVAILABLE("روی سکوی اندروید"),
    DEVICE_DEPENDENT("وابسته به دستگاه، بی‌استفاده در OS"),
    NOT_INTEGRATED("در این نسخه یکپارچه نشده"),
    UNAVAILABLE("در این دستگاه نیست")
}

enum class AgsRenderingTech(val label: String, val role: AgsTechRole) {
    NATIVE_SKIA("Android Native / Skia", AgsTechRole.FRAMEWORK),
    OPENGL_ES("OpenGL ES", AgsTechRole.GRAPHICS_API),
    VULKAN("Vulkan", AgsTechRole.GRAPHICS_API),
    FILAMENT("Filament", AgsTechRole.RENDER_ENGINE),
    ANGLE("ANGLE", AgsTechRole.TRANSLATION)
}

data class AgsTechEntry(
    val tech: AgsRenderingTech,
    val status: AgsTechStatus,
    val detail: String
)

/**
 * Classifies rendering technologies from a real capability snapshot. It is deliberately
 * conservative: a technology the app does not use is never reported as active, and one the
 * device lacks is never reported as available.
 */
object AgsRendererCatalog {

    fun classify(caps: AgsDeviceCapabilities): List<AgsTechEntry> = listOf(
        AgsTechEntry(
            AgsRenderingTech.NATIVE_SKIA,
            AgsTechStatus.ACTIVE,
            "رابط کاربری Compose و ویجت‌های اندروید با Skia روی بوم سخت‌افزاری رسم می‌شوند؛ " +
                "این همان چیزی است که OS همین حالا استفاده می‌کند."
        ),
        AgsTechEntry(
            AgsRenderingTech.OPENGL_ES,
            AgsTechStatus.PLATFORM_AVAILABLE,
            buildString {
                append("بستر گرافیکی اندروید")
                if (caps.glEsVersion.isNotBlank()) append(" (GLES ${caps.glEsVersion})")
                append(". موتور پخش این برنامه مرحلهٔ سایه‌زن جداگانه ندارد، بنابراین ")
                append("انتخاب مستقیم API ارائه نمی‌شود.")
            }
        ),
        AgsTechEntry(
            AgsRenderingTech.VULKAN,
            if (caps.vulkanSupported) AgsTechStatus.DEVICE_DEPENDENT else AgsTechStatus.UNAVAILABLE,
            if (caps.vulkanSupported) {
                "این دستگاه Vulkan را پشتیبانی می‌کند، اما OS مسیر Vulkan را برای پخش استفاده " +
                    "نمی‌کند؛ بنابراین به‌عنوان بک‌اند قابل انتخاب نیست."
            } else {
                "این دستگاه Vulkan را گزارش نمی‌کند و OS هم از آن استفاده نمی‌کند."
            }
        ),
        AgsTechEntry(
            AgsRenderingTech.FILAMENT,
            AgsTechStatus.NOT_INTEGRATED,
            "Filament موتور رندر است، نه بک‌اند پخش؛ در این ساختار و وابستگی‌ها وجود ندارد."
        ),
        AgsTechEntry(
            AgsRenderingTech.ANGLE,
            AgsTechStatus.NOT_INTEGRATED,
            "ANGLE یک لایهٔ ترجمه (GL روی Vulkan) است و هم‌ردهٔ موتور نیست؛ در این نسخه یکپارچه نشده."
        )
    )

    fun entryFor(caps: AgsDeviceCapabilities, tech: AgsRenderingTech): AgsTechEntry =
        classify(caps).first { it.tech == tech }
}
