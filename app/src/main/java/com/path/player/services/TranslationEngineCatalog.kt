package com.path.player.services

/** What the project can actually run, versus what is only a candidate. */
enum class TranslationEngineAvailability {
    READY,
    OPTIONAL_DOWNLOAD_NOT_INTEGRATED,
    LICENSE_BLOCKED,
    UNVERIFIED
}

/**
 * Evidence-backed translation engine metadata.
 *
 * This is deliberately separate from [TranslationCapabilities]: capabilities describe a
 * constructed provider, while this catalog records candidates that were investigated. A
 * candidate is never marked runnable here without an integration and a build/test path.
 */
data class TranslationEngineSpec(
    val id: String,
    val displayName: String,
    val availability: TranslationEngineAvailability,
    val license: String?,
    val artifactBytes: Long?,
    val supportsPersianEnglish: Boolean?,
    val sourceUrl: String,
    val notes: String
) {
    init {
        require(id.isNotBlank())
        require(displayName.isNotBlank())
        require(sourceUrl.startsWith("https://"))
        require(notes.isNotBlank())
        require(artifactBytes == null || artifactBytes > 0L)
    }
}

object TranslationEngineCatalog {
    const val MLKIT_ID = "mlkit-ondevice"
    const val NLLB_ID = "nllb-200-distilled-600m"
    const val M2M100_ID = "m2m100-418m"
    const val OPUS_MT_ID = "opus-mt-en-fa"

    /**
     * NLLB-200 distilled 600M. The model card lists `pes_Arab` and `eng_Latn` and declares
     * `cc-by-nc-4.0`; the published fp32 checkpoint is 2,460,457,927 bytes.
     */
    val nllb200: TranslationEngineSpec = TranslationEngineSpec(
        id = NLLB_ID,
        displayName = "NLLB-200 distilled 600M",
        availability = TranslationEngineAvailability.LICENSE_BLOCKED,
        license = "cc-by-nc-4.0",
        artifactBytes = 2_460_457_927L,
        supportsPersianEnglish = true,
        sourceUrl = "https://huggingface.co/facebook/nllb-200-distilled-600M",
        notes = "جفت فارسی/انگلیسی در فهرست زبان‌های مدل هست، اما مجوز CC-BY-NC-4.0 " +
            "استفادهٔ تجاری را محدود می‌کند و چک‌پوینت fp32 حدود ۲٫۴۶ گیگابایت است. " +
            "تبدیل ONNX، توکنایزر و مسیر نصب در این نسخه وجود ندارد."
    )

    /**
     * M2M100 418M. The model card declares MIT and lists Persian (`fa`) and English (`en`);
     * the published fp32 checkpoint is 1,935,796,948 bytes.
     */
    val m2m100: TranslationEngineSpec = TranslationEngineSpec(
        id = M2M100_ID,
        displayName = "M2M100 418M",
        availability = TranslationEngineAvailability.OPTIONAL_DOWNLOAD_NOT_INTEGRATED,
        license = "mit",
        artifactBytes = 1_935_796_948L,
        supportsPersianEnglish = true,
        sourceUrl = "https://huggingface.co/facebook/m2m100_418M",
        notes = "مجوز MIT و پشتیبانی فارسی/انگلیسی تأیید شده است، اما چک‌پوینت fp32 حدود " +
            "۱٫۹۴ گیگابایت است و آرتیفکت ONNX/توکنایزر/مسیر دانلود قابل‌ادامه در برنامه نیست. " +
            "بنابراین فقط نامزد آینده است، نه موتور فعال."
    )

    /**
     * OPUS-MT en→fa metadata could not be fetched from the model host in this environment
     * (HTTP 401). No license or size claim is made without a readable model card.
     */
    val opusMt: TranslationEngineSpec = TranslationEngineSpec(
        id = OPUS_MT_ID,
        displayName = "OPUS-MT en→fa",
        availability = TranslationEngineAvailability.UNVERIFIED,
        license = null,
        artifactBytes = null,
        supportsPersianEnglish = null,
        sourceUrl = "https://huggingface.co/Helsinki-NLP/opus-mt-en-fa",
        notes = "در این محیط کارت مدل با HTTP 401 در دسترس نبود؛ مجوز، اندازه و کیفیت " +
            "تأیید نشده است. هیچ ادعایی دربارهٔ این مدل ثبت نمی‌شود."
    )

    val mlKit: TranslationEngineSpec = TranslationEngineSpec(
        id = MLKIT_ID,
        displayName = "ML Kit روی‌دستگاه",
        availability = TranslationEngineAvailability.READY,
        license = "ML Kit SDK",
        artifactBytes = null,
        supportsPersianEnglish = true,
        sourceUrl = "https://developers.google.com/ml-kit/language/translation",
        notes = "موتور فعال برنامه. مدل هر جفت‌زبان یک‌بار با رضایت کاربر دانلود می‌شود و " +
            "پس از آن آفلاین اجرا می‌شود. اندازهٔ آرتیفکت را SDK گزارش نمی‌کند و API آن " +
            "زمینهٔ چنددیالوگی ندارد."
    )

    val candidates: List<TranslationEngineSpec> = listOf(nllb200, m2m100, opusMt)

    val all: List<TranslationEngineSpec> = listOf(mlKit) + candidates

    fun find(id: String): TranslationEngineSpec? = all.firstOrNull { it.id == id }

    /** Only an engine with a real integration may be selected for translation. */
    fun selectable(): List<TranslationEngineSpec> =
        all.filter { it.availability == TranslationEngineAvailability.READY }
}
