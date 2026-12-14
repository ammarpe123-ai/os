package com.path.player.studio

enum class LocalModelKind { SPEECH_TO_TEXT, TRANSLATION, LANGUAGE_ID }

/** How an imported model package is stored on disk. */
enum class LocalModelFormat { SINGLE_FILE, VOSK_DIRECTORY }

data class ModelDefinition(
    val id: String,
    val kind: LocalModelKind,
    val displayName: String,
    val description: String,
    val approximateSizeBytes: Long,
    val license: String,
    val projectUrl: String,
    val expectedFileName: String,
    val format: LocalModelFormat = LocalModelFormat.SINGLE_FILE,
    val languageTag: String? = null,
    val languageDisplayName: String? = null,
    val downloadUrl: String? = null,
    val approximateInstalledBytes: Long = approximateSizeBytes,
    /** Human-readable capability summary; must not claim translation for ASR models. */
    val capabilities: String = "گفتار به متن آفلاین",
    /**
     * Official Vosk archives publish no checksums. When false, integrity relies on HTTPS,
     * ZIP/CRC extraction and the Vosk model-structure check; the UI must state this.
     */
    val authoritativeChecksum: Boolean = false
) {
    init {
        require(id.isNotBlank() && displayName.isNotBlank())
        require(approximateSizeBytes > 0L)
        require(approximateInstalledBytes >= approximateSizeBytes)
        require(projectUrl.startsWith("https://"))
        require(downloadUrl == null || downloadUrl.startsWith("https://"))
    }

    val canDownloadInApp: Boolean
        get() = downloadUrl != null && format == LocalModelFormat.VOSK_DIRECTORY
}

data class InstalledLocalModel(
    val id: String,
    val kind: LocalModelKind,
    val displayName: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val importedAtMs: Long,
    val format: LocalModelFormat = LocalModelFormat.SINGLE_FILE,
    val languageTag: String? = null
) {
    init {
        require(id.isNotBlank() && fileName.isNotBlank())
        require(sizeBytes > 0L)
        require(sha256.length == 64)
        require(importedAtMs >= 0L)
    }

    val isRunnableByBundledRuntime: Boolean get() = format == LocalModelFormat.VOSK_DIRECTORY
}

enum class LocalAiStatus { READY, MODEL_MISSING, RUNTIME_MISSING, UNSUPPORTED }

data class LocalAiReadiness(
    val status: LocalAiStatus,
    val title: String,
    val detail: String,
    val nextStep: String?
) {
    val isReady: Boolean get() = status == LocalAiStatus.READY
}

/**
 * Catalog of free, open-source model packages. Entries with an official HTTPS archive can be
 * downloaded and installed from inside the app (opt-in); manual ZIP import stays available as
 * a fallback. No online account, payment or credential is required.
 *
 * The bundled on-device runtime is Vosk (Apache-2.0). Its models are ZIP archives that unpack
 * to a directory; a single whisper.cpp GGML file cannot be executed by this runtime and is
 * reported as unsupported instead of being silently treated as ready.
 */
object LocalModelCatalog {
    val definitions: List<ModelDefinition> = listOf(
        ModelDefinition(
            id = "vosk-small-en-us-0.15",
            kind = LocalModelKind.SPEECH_TO_TEXT,
            displayName = "Vosk Small English (US) 0.15",
            description = "مدل گفتار به متن انگلیسی آفلاین برای گوشی. آرشیو ZIP رسمی Vosk را دانلود و در مدیر مدل وارد کن.",
            approximateSizeBytes = 41_205_931L,
            approximateInstalledBytes = 70_898_967L,
            license = "Apache-2.0",
            projectUrl = "https://alphacephei.com/vosk/models",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip",
            expectedFileName = "vosk-model-small-en-us-0.15.zip",
            format = LocalModelFormat.VOSK_DIRECTORY,
            languageTag = "en-US",
            languageDisplayName = "انگلیسی (آمریکا)",
            capabilities = "گفتار به متن انگلیسی • کاملاً آفلاین • بدون ترجمه"
        ),
        ModelDefinition(
            id = "vosk-small-fa-0.42",
            kind = LocalModelKind.SPEECH_TO_TEXT,
            displayName = "Vosk Small Persian 0.42",
            description = "مدل گفتار به متن فارسی آفلاین. برای ویدیوهای فارسی این بسته را انتخاب کن؛ دقت مدل کوچک تقریبی است.",
            approximateSizeBytes = 53_431_220L,
            approximateInstalledBytes = 101_241_167L,
            license = "Apache-2.0",
            projectUrl = "https://alphacephei.com/vosk/models",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-fa-0.42.zip",
            expectedFileName = "vosk-model-small-fa-0.42.zip",
            format = LocalModelFormat.VOSK_DIRECTORY,
            languageTag = "fa-IR",
            languageDisplayName = "فارسی",
            capabilities = "گفتار به متن فارسی • کاملاً آفلاین • بدون ترجمه"
        )
    )

    /** Only models a user can install from inside the app (official HTTPS archives). */
    val downloadable: List<ModelDefinition> get() = definitions.filter { it.canDownloadInApp }

    fun definition(id: String): ModelDefinition? = definitions.firstOrNull { it.id == id }

    fun installedDefinition(
        id: String,
        installed: List<InstalledLocalModel>
    ): InstalledLocalModel? = installed.firstOrNull { it.id == id }

    fun storageEstimateBytes(definition: ModelDefinition, copies: Int = 1): Long {
        require(copies in 1..8) { "Copy count is outside the supported range." }
        return definition.approximateInstalledBytes * copies
    }

    fun compatibleModels(
        kind: LocalModelKind,
        installed: List<InstalledLocalModel>
    ): List<InstalledLocalModel> =
        installed.filter { it.kind == kind && it.format == LocalModelFormat.VOSK_DIRECTORY }

    fun readiness(
        kind: LocalModelKind,
        installed: List<InstalledLocalModel>,
        runtimeAvailable: Boolean
    ): LocalAiReadiness {
        val models = installed.filter { it.kind == kind }
        if (models.isEmpty()) {
            return LocalAiReadiness(
                status = LocalAiStatus.MODEL_MISSING,
                title = "مدل نصب نشده است",
                detail = "هیچ بستهٔ مدل محلی برای این قابلیت وارد نشده است.",
                nextStep = "از مدیر مدل، آرشیو ZIP رسمی مدل Vosk را دانلود و وارد کن."
            )
        }
        if (!runtimeAvailable) {
            return LocalAiReadiness(
                status = LocalAiStatus.RUNTIME_MISSING,
                title = "موتور اجرا در دسترس نیست",
                detail = "بستهٔ مدل پیدا شد، اما کتابخانهٔ بومی Vosk روی این دستگاه بارگذاری نشد.",
                nextStep = "معماری پردازنده و نسخهٔ نصب‌شده را بررسی کن؛ در صورت تکرار، مدل را دوباره وارد کن."
            )
        }
        if (compatibleModels(kind, models).isEmpty()) {
            return LocalAiReadiness(
                status = LocalAiStatus.UNSUPPORTED,
                title = "این مدل با موتور همراه سازگار نیست",
                detail = "موتور همراه Vosk است و فقط آرشیوهای مدل Vosk را اجرا می‌کند. فایل GGML ویسپر در این نسخه اجرا نمی‌شود.",
                nextStep = "یک مدل Vosk (ZIP) از فهرست بسته‌های پیشنهادی وارد کن."
            )
        }
        return LocalAiReadiness(
            status = LocalAiStatus.READY,
            title = "آمادهٔ رونویسی آفلاین",
            detail = "مدل Vosk و موتور بومی در دسترس هستند. پردازش کاملاً روی گوشی انجام می‌شود.",
            nextStep = null
        )
    }

    fun formatSize(bytes: Long): String = StorageAnalyzer.formatBytes(bytes)
}
