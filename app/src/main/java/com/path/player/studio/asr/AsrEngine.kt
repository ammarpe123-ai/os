package com.path.player.studio.asr

/** On-device ASR engines the Studio can reason about. */
enum class AsrEngineId(
    val providerId: String,
    val displayName: String,
    val license: String
) {
    VOSK("vosk-android", "Vosk", "Apache-2.0"),
    WHISPER_CPP("whisper-cpp", "Whisper.cpp", "MIT")
}

enum class AsrEngineStatus { AVAILABLE, EXPERIMENTAL_UNAVAILABLE }

data class AsrEngineInfo(
    val id: AsrEngineId,
    val status: AsrEngineStatus,
    val summary: String,
    val blocker: String?,
    val modelFormat: String,
    val modelSizeGuidance: String,
    val nativeLibraryBundled: Boolean,
    val requiresNetwork: Boolean
) {
    val canRunInference: Boolean get() = status == AsrEngineStatus.AVAILABLE
}

/**
 * The single source of truth for which ASR engines can actually run.
 *
 * Vosk is bundled (Apache-2.0) and reported available only when its native
 * library loads. whisper.cpp is deliberately reported as an experimental,
 * unavailable engine: this repository has no NDK/CMake build target, no
 * vendored ggml/whisper sources and no shipped GGML model, and the environment
 * has no device to exercise inference. Reporting it as runnable would be false.
 * The exact blocker and the integration boundary are documented in
 * `docs/OS3.1-PERSIAN-SUBTITLE-INTELLIGENCE.md`.
 */
object AsrEngineRegistry {
    fun info(id: AsrEngineId, voskRuntimeAvailable: Boolean = VoskRuntime.isAvailable()): AsrEngineInfo =
        when (id) {
            AsrEngineId.VOSK -> AsrEngineInfo(
                id = AsrEngineId.VOSK,
                status = if (voskRuntimeAvailable) {
                    AsrEngineStatus.AVAILABLE
                } else {
                    AsrEngineStatus.EXPERIMENTAL_UNAVAILABLE
                },
                summary = "گفتار به متن آفلاین با مدل‌های رسمی Vosk.",
                blocker = if (voskRuntimeAvailable) {
                    null
                } else {
                    "کتابخانهٔ بومی Vosk روی این دستگاه بارگذاری نشد. معماری پردازنده (arm64-v8a یا armeabi-v7a) را بررسی کن."
                },
                modelFormat = "دایرکتوری مدل Vosk (ZIP رسمی)",
                modelSizeGuidance = "فارسی ≈ ۵۳ مگابایت آرشیو / ۱۰۱ مگابایت نصب • انگلیسی ≈ ۴۱ / ۷۱ مگابایت",
                nativeLibraryBundled = true,
                requiresNetwork = false
            )
            AsrEngineId.WHISPER_CPP -> AsrEngineInfo(
                id = AsrEngineId.WHISPER_CPP,
                status = AsrEngineStatus.EXPERIMENTAL_UNAVAILABLE,
                summary = "موتور جایگزین whisper.cpp؛ در این نسخه فقط به‌صورت آزمایشی و غیرفعال معرفی می‌شود.",
                blocker = "هیچ کتابخانهٔ بومی whisper.cpp/ggml برای arm64-v8a یا armeabi-v7a در این APK نیست و مدل GGML هم همراه برنامه نیست. " +
                    "افزودن آن نیازمند build بومی با NDK/CMake، دانلود مدل (tiny ≈ ۷۵ MiB، base ≈ ۱۴۲ MiB، small ≈ ۴۶۶ MiB) " +
                    "و آزمون استنتاج روی دستگاه واقعی است؛ هیچ‌کدام در این مخزن/محیط فراهم نیست.",
                modelFormat = "GGML (whisper.cpp)",
                modelSizeGuidance = "tiny ۷۵ MiB / base ۱۴۲ MiB / small ۴۶۶ MiB / medium ۱.۵ GiB • حافظهٔ استنتاج از ≈ ۲۷۳ MB",
                nativeLibraryBundled = false,
                requiresNetwork = false
            )
        }

    fun engines(voskRuntimeAvailable: Boolean = VoskRuntime.isAvailable()): List<AsrEngineInfo> =
        AsrEngineId.entries.map { info(it, voskRuntimeAvailable) }

    /** Engine used for the default one-tap workflow, or null when none can run. */
    fun defaultEngine(voskRuntimeAvailable: Boolean = VoskRuntime.isAvailable()): AsrEngineId? =
        if (voskRuntimeAvailable) AsrEngineId.VOSK else null

    fun providerId(id: AsrEngineId): String = id.providerId
}
