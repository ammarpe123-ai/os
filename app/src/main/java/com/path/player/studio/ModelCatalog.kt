package com.path.player.studio

enum class LocalModelKind { SPEECH_TO_TEXT, TRANSLATION, LANGUAGE_ID }

data class ModelDefinition(
    val id: String,
    val kind: LocalModelKind,
    val displayName: String,
    val description: String,
    val approximateSizeBytes: Long,
    val license: String,
    val projectUrl: String,
    val expectedFileName: String
) {
    init {
        require(id.isNotBlank() && displayName.isNotBlank())
        require(approximateSizeBytes > 0L)
        require(projectUrl.startsWith("https://"))
    }
}

data class InstalledLocalModel(
    val id: String,
    val kind: LocalModelKind,
    val displayName: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val importedAtMs: Long
) {
    init {
        require(id.isNotBlank() && fileName.isNotBlank())
        require(sizeBytes > 0L)
        require(sha256.length == 64)
        require(importedAtMs >= 0L)
    }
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
 * Catalog of free, open-source model packages a user may import manually.
 * OS does not bundle or auto-download these files, and no online account,
 * payment or credential is required to use an imported package.
 */
object LocalModelCatalog {
    val definitions: List<ModelDefinition> = listOf(
        ModelDefinition(
            id = "whisper-cpp-tiny",
            kind = LocalModelKind.SPEECH_TO_TEXT,
            displayName = "Whisper Tiny (whisper.cpp)",
            description = "مدل گفتار به متن سبک برای دستگاه‌های محدود. فایل GGML را دستی دانلود و وارد کن.",
            approximateSizeBytes = 75L * 1024L * 1024L,
            license = "MIT",
            projectUrl = "https://huggingface.co/ggerganov/whisper.cpp",
            expectedFileName = "ggml-tiny.bin"
        ),
        ModelDefinition(
            id = "whisper-cpp-base",
            kind = LocalModelKind.SPEECH_TO_TEXT,
            displayName = "Whisper Base (whisper.cpp)",
            description = "دقت بهتر با مصرف حافظهٔ بیشتر. برای گوشی‌های میان‌رده مناسب‌تر است.",
            approximateSizeBytes = 142L * 1024L * 1024L,
            license = "MIT",
            projectUrl = "https://huggingface.co/ggerganov/whisper.cpp",
            expectedFileName = "ggml-base.bin"
        ),
        ModelDefinition(
            id = "opus-mt-en-fa",
            kind = LocalModelKind.TRANSLATION,
            displayName = "OPUS-MT English → Persian",
            description = "مدل ترجمهٔ متن باز Helsinki-NLP برای ترجمهٔ آفلاین زیرنویس.",
            approximateSizeBytes = 310L * 1024L * 1024L,
            license = "CC-BY-4.0",
            projectUrl = "https://huggingface.co/Helsinki-NLP/opus-mt-en-fa",
            expectedFileName = "opus-mt-en-fa"
        )
    )

    fun definition(id: String): ModelDefinition? = definitions.firstOrNull { it.id == id }

    fun storageEstimateBytes(definition: ModelDefinition, copies: Int = 1): Long {
        require(copies in 1..8) { "Copy count is outside the supported range." }
        return definition.approximateSizeBytes * copies
    }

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
                nextStep = "از مدیر مدل، فایل مدل متن‌باز را از منبع رسمی دانلود و وارد کن."
            )
        }
        if (!runtimeAvailable) {
            return LocalAiReadiness(
                status = LocalAiStatus.RUNTIME_MISSING,
                title = "موتور اجرا در این نسخه همراه نیست",
                detail = "بستهٔ مدل پیدا شد، اما OS 2.0 Phase 1 موتور بومی اجرای مدل را در APK قرار نداده است.",
                nextStep = "برای فعال‌شدن، موتور whisper.cpp/Vosk باید در نسخهٔ بعدی به‌صورت کتابخانهٔ بومی اضافه شود."
            )
        }
        return LocalAiReadiness(
            status = LocalAiStatus.READY,
            title = "آمادهٔ اجرا",
            detail = "مدل و موتور اجرا در دسترس هستند.",
            nextStep = null
        )
    }

    fun formatSize(bytes: Long): String = StorageAnalyzer.formatBytes(bytes)
}
