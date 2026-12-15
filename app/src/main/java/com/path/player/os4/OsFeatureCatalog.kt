package com.path.player.os4

/** Truthful delivery status for an OS feature. */
enum class OsFeatureStatus(val label: String, val isRunnable: Boolean) {
    IMPLEMENTED("پیاده‌سازی‌شده", true),
    PARTIAL("بخشی، وابسته به دستگاه", true),
    EXPERIMENTAL("آزمایشی", false),
    PLANNED("برنامه‌ریزی‌شده", false),
    UNAVAILABLE("در دسترس نیست", false)
}

enum class OsFeaturePillar(val label: String) {
    PLAYBACK("موتور پخش"),
    LIBRARY("کتابخانه"),
    SUBTITLES("زیرنویس و هوش صوتی"),
    ASSISTANT("دستیار رسانه"),
    UX("تجربهٔ کاربری"),
    STUDIO("استودیو"),
    ADAPTIVE("تجربهٔ سازگار"),
    SECURITY("امنیت و حریم خصوصی"),
    PERFORMANCE("کارایی و سازگاری"),
    ECOSYSTEM("زیست‌بوم OS")
}

/**
 * One capability claim. [evidence] must point at real code or a test; [blocker] is required
 * whenever the feature cannot run. The Studio capability screen renders this list verbatim,
 * so the UI can never claim more than the repository can prove.
 */
data class OsFeature(
    val id: String,
    val title: String,
    val pillar: OsFeaturePillar,
    val status: OsFeatureStatus,
    val summary: String,
    val evidence: String,
    val blocker: String? = null,
    val dependencies: List<String> = emptyList()
) {
    init {
        require(id.isNotBlank()) { "Feature id must not be blank." }
        require(title.isNotBlank()) { "Feature title must not be blank." }
        require(summary.isNotBlank()) { "Feature summary must not be blank." }
        require(evidence.isNotBlank()) { "Feature evidence must not be blank." }
        require(status.isRunnable || !blocker.isNullOrBlank()) {
            "A non-runnable feature must state its blocker: $id"
        }
    }
}

object OsFeatureCatalog {
    private fun feature(
        id: String,
        title: String,
        pillar: OsFeaturePillar,
        status: OsFeatureStatus,
        summary: String,
        evidence: String,
        blocker: String? = null,
        dependencies: List<String> = emptyList()
    ) = OsFeature(id, title, pillar, status, summary, evidence, blocker, dependencies)

    val features: List<OsFeature> = listOf(
        feature(
            "playback.engine.policy", "سیاست موتور پخش", OsFeaturePillar.PLAYBACK,
            OsFeatureStatus.IMPLEMENTED,
            "بازهٔ سرعت ۰٫۲۵× تا ۴×، انتخاب رمزگشا و گام فریم از یک منبع واحد.",
            "os4/PlaybackEnginePolicy.kt + PlaybackEnginePolicyTest"
        ),
        feature(
            "playback.capability.probe", "کشف قابلیت دستگاه", OsFeaturePillar.PLAYBACK,
            OsFeatureStatus.IMPLEMENTED,
            "کدک‌ها، HDR، PiP و صدای پس‌زمینه از MediaCodecList و PackageManager خوانده می‌شوند.",
            "os4/AndroidMediaCapabilityProbe.kt + MediaCapabilityReportTest"
        ),
        feature(
            "playback.containers", "پوشش ظرف‌ها و کدک‌ها", OsFeaturePillar.PLAYBACK,
            OsFeatureStatus.PARTIAL,
            "MP4/MKV/WebM/MOV با تجزیه‌گر Media3؛ AVI تجزیه‌گر ندارد و پخش هر کدک به سخت‌افزار دستگاه بستگی دارد.",
            "Media3 extractors + capability probe",
            blocker = null,
            dependencies = listOf("playback.capability.probe")
        ),
        feature(
            "playback.speed", "سرعت ۰٫۲۵× تا ۴×", OsFeaturePillar.PLAYBACK,
            OsFeatureStatus.IMPLEMENTED,
            "سرعت انتخابی در محدودهٔ مجاز نگه داشته و ذخیره می‌شود.",
            "PlaybackEnginePolicy.clampSpeed + MainActivity"
        ),
        feature(
            "playback.frame.step", "گام فریم دقیق", OsFeaturePillar.PLAYBACK,
            OsFeatureStatus.PARTIAL,
            "گام فریم از نرخ فریم گزارش‌شده محاسبه می‌شود؛ نیازمند آزمون دستگاه.",
            "PlaybackEnginePolicy.frameStepMs",
            blocker = null
        ),
        feature(
            "playback.smart.timeline", "خط زمان هوشمند", OsFeaturePillar.PLAYBACK,
            OsFeatureStatus.IMPLEMENTED,
            "فصل‌ها از مکث‌های بلند زیرنویس و بازه‌های سکوت از فاصلهٔ cueها ساخته می‌شوند؛ جابه‌جایی فصل، نمایش نقطهٔ ادامه و جست‌وجو روی نوار. بدون زیرنویس، نوار خالی می‌ماند.",
            "feature/player/SmartTimeline.kt + SmartTimelineTest + ui/SmartTimelineBar.kt"
        ),
        feature(
            "library.scan", "اسکن کتابخانه", OsFeaturePillar.LIBRARY,
            OsFeatureStatus.IMPLEMENTED,
            "MediaStore، پوشه و SAF با اسکن افزایشی.",
            "MediaStoreVideoScanner + MediaFolderScanner + MediaStoreSyncPolicy"
        ),
        feature(
            "library.duplicates", "تشخیص تکراری", OsFeaturePillar.LIBRARY,
            OsFeatureStatus.IMPLEMENTED,
            "تشخیص تکراری و اقدام گروهی.",
            "library/DuplicateDetector.kt"
        ),
        feature(
            "subtitles.vosk", "گفتار به متن آفلاین", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.PARTIAL,
            "Vosk وقتی کتابخانهٔ بومی بارگذاری شود و مدل نصب باشد واقعاً اجرا می‌شود.",
            "studio/asr/AsrEngine.kt + VoskRuntime",
            blocker = "بدون مدل نصب‌شدهٔ Vosk اجرا نمی‌شود؛ مدل به‌صورت اختیاری دانلود می‌شود.",
            dependencies = listOf("ai.model.center")
        ),
        feature(
            "subtitles.whisper", "whisper.cpp", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.EXPERIMENTAL,
            "فقط به‌عنوان موتور آزمایشی معرفی می‌شود.",
            "studio/asr/AsrEngine.kt",
            blocker = "هیچ کتابخانهٔ بومی ggml/whisper.cpp یا مدل GGML در این APK نیست.",
            dependencies = listOf("build.ndk")
        ),
        feature(
            "subtitles.persian", "نرمال‌سازی فارسی و WER/CER", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.IMPLEMENTED,
            "نرمال‌سازی املای فارسی و سنجش WER/CER.",
            "PersianTextNormalizer + PersianWerEvaluator"
        ),
        feature(
            "assistant.grounded", "دستیار مبتنی بر متن", OsFeaturePillar.ASSISTANT,
            OsFeatureStatus.IMPLEMENTED,
            "پاسخ‌ها فقط از متن و فرادادهٔ موجود ساخته می‌شوند.",
            "studio/AiProviders.kt + TranscriptInsights"
        ),
        feature(
            "assistant.semantic.search", "جست‌وجوی معنایی متن", OsFeaturePillar.ASSISTANT,
            OsFeatureStatus.PARTIAL,
            "رتبه‌بندی TF-IDF روی دیالوگ‌ها؛ بدون مدل برداری.",
            "studio/SemanticTranscriptSearch.kt + SemanticTranscriptSearchTest",
            blocker = "مدل embedding همراه برنامه نیست؛ این نسخه رتبه‌بندی واژگانی است."
        ),
        feature(
            "assistant.frames", "درک فریم/صدا", OsFeaturePillar.ASSISTANT,
            OsFeatureStatus.UNAVAILABLE,
            "هیچ مدل چندوجهی در برنامه نیست.",
            "N/A",
            blocker = "مدل بینایی/چندوجهی و زمان‌اجرای آن در این مخزن موجود نیست."
        ),
        feature(
            "ux.experience.modes", "حالت‌های ساده/پیشرفته/حرفه‌ای", OsFeaturePillar.UX,
            OsFeatureStatus.IMPLEMENTED,
            "حالت تجربه، ناوبری و تنظیمات را بدون حذف قابلیت‌های فعال ساده می‌کند.",
            "os4/OsExperienceMode.kt + OsAppearanceTest"
        ),
        feature(
            "studio.subtitles", "استودیوی زیرنویس", OsFeaturePillar.STUDIO,
            OsFeatureStatus.IMPLEMENTED,
            "ویرایش، همگام‌سازی و خروجی SRT/VTT.",
            "ui/studio/SubtitleStudioScreen.kt"
        ),
        feature(
            "studio.learning", "حالت یادگیری", OsFeaturePillar.ADAPTIVE,
            OsFeatureStatus.IMPLEMENTED,
            "کارت‌های مرور و پرسش‌های استخراجی از دیالوگ‌های موجود.",
            "studio/LearningMode.kt + LearningModeTest"
        ),
        feature(
            "ux.subtitle.size.suggestion", "پیشنهاد اندازهٔ زیرنویس", OsFeaturePillar.ADAPTIVE,
            OsFeatureStatus.IMPLEMENTED,
            "یک پیشنهاد محافظه‌کارانه از عرض صفحه؛ فقط با دکمهٔ «اعمال» تغییر می‌کند و خودکار اعمال نمی‌شود.",
            "designsystem/OsLayoutMetrics.subtitleScaleForWidth + OsLayoutMetricsTest + SettingsScreen"
        ),
        feature(
            "security.vault", "گنجینهٔ خصوصی", OsFeaturePillar.SECURITY,
            OsFeatureStatus.IMPLEMENTED,
            "رمزنگاری AES-256-GCM با کلید Android Keystore و پخش بدون فایل موقت؛ پخش انتها به انتها هنوز QA دستگاه نشده است.",
            "security/vault/* + VaultCryptoTest + VaultRepositoryTest"
        ),
        feature(
            "security.app.lock", "قفل برنامه", OsFeaturePillar.SECURITY,
            OsFeatureStatus.PARTIAL,
            "قفل کل برنامه یا فقط گنجینه با تأیید قفل صفحهٔ دستگاه (KeyguardManager)؛ OS رمز، الگو یا دادهٔ بیومتریک را نمی‌بیند و ذخیره نمی‌کند. بازگشت پس از مدت انتخابی دوباره قفل می‌کند.",
            "security/lock/* + ui/AppLockScreen.kt + AppLockPolicyTest",
            blocker = "صفحهٔ تأیید واقعی فقط روی دستگاه با قفل صفحهٔ تنظیم‌شده قابل آزمون است؛ بدون آن، OS قفل را اجرا نمی‌کند و همان را نشان می‌دهد."
        ),
        feature(
            "performance.lifecycle", "محافظت چرخهٔ عمر", OsFeaturePillar.PERFORMANCE,
            OsFeatureStatus.IMPLEMENTED,
            "دیسپچر محدود و لغو هم‌روتین.",
            "platform/execution + OsTaskDispatcher"
        ),
        feature(
            "ecosystem.backup", "پشتیبان‌گیری و بازیابی", OsFeaturePillar.ECOSYSTEM,
            OsFeatureStatus.IMPLEMENTED,
            "خروجی و بازیابی فراداده و متن.",
            "ui/studio/BackupScreen.kt + studio/BackupModels.kt"
        ),
        feature(
            "ecosystem.cast", "ارسال به تلویزیون", OsFeaturePillar.ECOSYSTEM,
            OsFeatureStatus.PLANNED,
            "بدون کتابخانهٔ پروتکل واقعی، کنترل تلویزیون شبیه‌سازی نمی‌شود.",
            "N/A",
            blocker = "هیچ کتابخانهٔ DLNA/Cast و دستگاه تلویزیون برای آزمون موجود نیست."
        ),
        feature(
            "ai.model.center", "مرکز مدل", OsFeaturePillar.ECOSYSTEM,
            OsFeatureStatus.IMPLEMENTED,
            "نصب و اعتبارسنجی مدل Vosk با دانلود HTTPS اختیاری.",
            "studio/ModelCatalog.kt + ModelInstaller.kt"
        ),
        feature(
            "subtitles.quality", "سنجش کیفیت و خوانایی زیرنویس", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.IMPLEMENTED,
            "همپوشانی، سکوت، مدت، سرعت نویسه بر ثانیه، طول خط و متن تکراری از زمان‌بندی و متن واقعی سنجیده می‌شود؛ امتیاز خوانایی مقایسه‌ای است.",
            "subtitles/SubtitleQuality.kt + SubtitleQualityTest + ui/studio/SubtitleQualityScreen.kt"
        ),
        feature(
            "subtitles.glossary", "واژه‌نامه استخراجی", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.IMPLEMENTED,
            "واژه‌ها و عبارت‌های دوکلمه‌ای پرتکرار با متن زمینهٔ واقعی؛ هیچ تعریف یا ترجمهٔ ساختگی تولید نمی‌شود.",
            "subtitles/SubtitleGlossary.kt + SubtitleGlossaryTest"
        ),
        feature(
            "subtitles.speaker.turns", "تقسیم نوبت گفتار بر پایه سکوت", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.PARTIAL,
            "نوبت‌ها از سکوت‌های بلندتر از آستانه ساخته می‌شوند و برچسب جایگاهی می‌گیرند؛ این کار تشخیص هویت گوینده نیست و مدل اثر انگشت صدا همراه برنامه نیست.",
            "subtitles/SpeakerTurnSegmentation.kt + SpeakerTurnSegmentationTest"
        ),
        feature(
            "subtitles.merge", "ادغام دو فایل زیرنویس", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.IMPLEMENTED,
            "ادغام SRT/VTT دوم با جابه‌جایی زمانی؛ ردیف‌های هم‌زمان دوزبانه حفظ و فقط ردیف‌های یکسان حذف می‌شوند.",
            "subtitles/SubtitleMerger.kt + SubtitleMergerTest + SubtitleQualityScreen"
        ),
        feature(
            "studio.export.trim", "برش بدون کدگذاری مجدد", OsFeaturePillar.STUDIO,
            OsFeatureStatus.PARTIAL,
            "برش ویدیو و استخراج صدا با MediaExtractor/MediaMuxer و بدون کدگذاری مجدد؛ شروع ویدیو به کلیدفریم قبلی می‌چسبد و QA دستگاه در انتظار است.",
            "services/MediaTrimExporter.kt + studio/MediaExportPlan.kt + MediaExportPlanTest + ui/studio/MediaExportScreen.kt"
        ),
        feature(
            "studio.export.conversion", "تبدیل کدک/ظرف", OsFeaturePillar.STUDIO,
            OsFeatureStatus.UNAVAILABLE,
            "خروجی فقط زمانی ساخته می‌شود که کدک‌های منبع در ظرف MP4 جا شوند؛ تبدیل کدک انجام نمی‌شود.",
            "MediaTrimExporter (remux only)",
            blocker = "هیچ کدگذار/ترنسکودر نرم‌افزاری در این APK نیست؛ تبدیل واقعی نیازمند موتور کدگذاری و آزمون دستگاه است."
        ),
        feature(
            "ecosystem.tv", "پشتیبانی Android TV", OsFeaturePillar.ECOSYSTEM,
            OsFeatureStatus.PARTIAL,
            "اعلام leanback اختیاری، بنر تلویزیون و ورودی LEANBACK_LAUNCHER اضافه شده است؛ پیمایش D-pad و تمرکز روی دستگاه تلویزیون هنوز QA نشده.",
            "AndroidManifest.xml + res/drawable/tv_banner.xml"
        ),
        feature(
            "subtitles.translation", "ترجمهٔ واقعی زیرنویس", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.UNAVAILABLE,
            "وضعیت نبود موتور ترجمه در رابط کاربری صادقانه نمایش داده می‌شود؛ هیچ ترجمهٔ ساختگی یا آفلاین ادعا نمی‌شود.",
            "services/OsTranslationProvider.kt + SubtitleTranslationEngineTest",
            blocker = "هیچ موتور یا مدل ترجمه‌ای در این APK نیست؛ ترجمه فقط با ارائه‌دهندهٔ واقعی و پیکربندی‌شده ممکن است."
        ),
        feature(
            "subtitles.diarization", "تشخیص هویت گوینده", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.UNAVAILABLE,
            "تقسیم نوبت بر پایه سکوت وجود دارد، اما شناسایی اینکه کدام شخص صحبت کرده نیازمند مدل اثر انگشت صدا است که همراه برنامه نیست.",
            "subtitles/SpeakerTurnSegmentation.kt (turn labels only)",
            blocker = "مدل embedding گوینده و زمان‌اجرای آن در این مخزن نیست؛ برچسب نوبت را نباید تشخیص هویت نامید."
        ),
        feature(
            "playback.hdr", "HDR فقط در صورت پشتیبانی", OsFeaturePillar.PLAYBACK,
            OsFeatureStatus.PARTIAL,
            "پشتیبانی HDR از پروفایل‌های واقعی MediaCodecList خوانده و گزارش می‌شود؛ رابط tone-mapping وجود ندارد.",
            "os4/AndroidMediaCapabilityProbe.kt + MediaCapabilityReportTest"
        ),
        feature(
            "library.posters", "پوستر و بندانگشتی محلی", OsFeaturePillar.LIBRARY,
            OsFeatureStatus.PARTIAL,
            "بندانگشتی از خود فایل ساخته می‌شود؛ سرویس پوستر آنلاین وجود ندارد و فرادادهٔ آنلاین ادعا نمی‌شود.",
            "library/MediaPreviewExtractor.kt + MediaPreviewFormatterTest"
        ),
        feature(
            "ecosystem.network.storage", "ذخیره‌سازی شبکه‌ای از مسیر SAF", OsFeaturePillar.ECOSYSTEM,
            OsFeatureStatus.PARTIAL,
            "پوشه‌های SAF اسکن می‌شوند؛ اگر Android ارائه‌دهندهٔ ذخیره‌سازی شبکه‌ای (SMB/WebDAV) نصب داشته باشد، همان مسیر کار می‌کند. کلاینت شبکهٔ اختصاصی در برنامه نیست.",
            "library/MediaFolderScanner.kt + SAF folder picker"
        ),
        feature(
            "ecosystem.second.device", "کنترل از دستگاه دوم", OsFeaturePillar.ECOSYSTEM,
            OsFeatureStatus.PLANNED,
            "بدون پروتکل جفت‌سازی و سرور محلی، کنترل دستگاه دوم شبیه‌سازی نمی‌شود.",
            "N/A",
            blocker = "هیچ لایهٔ شبکه/جفت‌سازی و دستگاه دوم برای آزمون در این محیط نیست."
        ),
        feature(
            "ecosystem.plugins", "رابط افزونه و موتور بیرونی", OsFeaturePillar.ECOSYSTEM,
            OsFeatureStatus.PLANNED,
            "مرکز مدل، موتورهای همراه را مدیریت می‌کند؛ بارگذاری افزونهٔ بیرونی و قرارداد پایدار آن هنوز ساخته نشده است.",
            "N/A",
            blocker = "بارگذاری کد بیرونی نیازمند قرارداد نسخه‌دار، امضای افزونه و آزمون امنیتی است."
        )
    )

    init {
        require(features.map { it.id }.toSet().size == features.size) {
            "Feature ids must be unique."
        }
    }

    fun byPillar(pillar: OsFeaturePillar): List<OsFeature> = features.filter { it.pillar == pillar }

    fun byStatus(status: OsFeatureStatus): List<OsFeature> = features.filter { it.status == status }

    fun count(status: OsFeatureStatus): Int = features.count { it.status == status }

    fun find(id: String): OsFeature? = features.firstOrNull { it.id == id }
}
