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
            "playback.dialogue.search", "پرش به دیالوگ", OsFeaturePillar.PLAYBACK,
            OsFeatureStatus.IMPLEMENTED,
            "جست‌وجوی واژگانی در cueهای زیرنویس همین ویدیو و پرش مستقیم به زمان دیالوگ. جست‌وجو ZWNJ/فاصله و بزرگی/کوچکی لاتین را نادیده می‌گیرد و ترتیب/زمان اصلی را حفظ می‌کند. بدون زیرنویس، ابزار با دلیل غیرفعال است.",
            "feature/player/DialogueSearch.kt + DialogueSearchTest + ui/PlayerScreen.kt"
        ),
        feature(
            "playback.queue.repeat", "تکرار و پخش تصادفی صف", OsFeaturePillar.PLAYBACK,
            OsFeatureStatus.IMPLEMENTED,
            "حالت تکرار خاموش/همه/یکی و پخش تصادفی روی Player واقعی Media3 اعمال و در تنظیمات پخش ذخیره می‌شود. تصادفی فقط ترتیب صف را تغییر می‌دهد و رسانه‌ای اضافه نمی‌کند.",
            "MainActivity.kt + ui/PlayerScreen.kt + ui/OsUiModels.kt"
        ),
        feature(
            "playback.audio.surface", "سطح صدا و مسیر خروجی", OsFeaturePillar.PLAYBACK,
            OsFeatureStatus.IMPLEMENTED,
            "مسیرهای خروجی متصل از AudioManager خوانده می‌شوند، بلندی صدای برنامه و وضعیت واقعی تمرکز صدا نمایش داده می‌شود و افکت‌ها فقط وقتی دستگاه پشتیبانی کند فعال‌اند. تغییر دستی مسیر رسانه در اندروید API ندارد و ارائه نمی‌شود.",
            "feature/player/AudioSurfaceModel.kt + engine/playback/AudioRouteMonitor.kt + ui/AudioPlayerScreen.kt + AudioSurfaceModelTest"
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
            "library.series", "تشخیص و گروه‌بندی سریال", OsFeaturePillar.LIBRARY,
            OsFeatureStatus.IMPLEMENTED,
            "فصل و قسمت فقط از نام فایل و مسیر پوشه و تنها وقتی روشن باشند تشخیص داده می‌شوند؛ گروه‌بندی فصل‌ها و تب «سریال‌ها» از همان مدل قطعی استفاده می‌کند، فایل مبهم جدا می‌ماند و هویت اصلی ویدیو حفظ می‌شود. این کار محلی و قطعی است و فرادادهٔ آنلاین جعل نمی‌کند؛ آزمون دستگاه در انتظار است.",
            "library/SeriesModel.kt + SeriesModelTest + SeriesModelFolderTest + ui/LibraryScreen.kt"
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
            "subtitles.whisper", "Whisper.cpp", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.UNAVAILABLE,
            "Whisper.cpp در این ساختار قابل ارائه نیست؛ گفتار به متن آفلاین از مسیر واقعی Vosk انجام می‌شود.",
            "studio/asr/AsrEngine.kt + studio/asr/VoskSpeechToTextProvider.kt",
            blocker = "این محیط NDK/CMake ندارد؛ کامپایل بومی whisper.cpp/ggml برای ABIهای Android ممکن نیست و کتابخانهٔ از پیش ساخته‌شدهٔ معتبری در مخزن نیست.",
            dependencies = listOf("build.ndk")
        ),
        feature(
            "subtitles.persian", "نرمال‌سازی فارسی و WER/CER", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.IMPLEMENTED,
            "نرمال‌سازی املای فارسی و سنجش WER/CER.",
            "PersianTextNormalizer + PersianWerEvaluator"
        ),
        feature(
            "subtitles.workspace", "کارگاه یکپارچهٔ زیرنویس", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.IMPLEMENTED,
            "یک کارگاه با چهار بخش منبع، ترجمه، کیفیت و خروجی که همان پنل‌های موجود را در خود جای می‌دهد و منطق را تکرار نمی‌کند؛ پنجرهٔ زمینهٔ ترجمه فقط تا سقف واقعی ارائه‌دهنده باز می‌شود، تعمیر امن با نسخهٔ قبلی قابل بازگشت است و زمان‌بندی بدون اقدام کاربر تغییر نمی‌کند. آزمون دستگاه در انتظار است.",
            "ui/studio/SubtitleWorkspaceScreen.kt + ui/os6/SubtitleWorkspaceModel.kt + SubtitleWorkspaceModelTest + TranslationContextPolicyTest + SubtitleRepairRevisionsTest"
        ),
        feature(
            "assistant.grounded", "دستیار مبتنی بر متن", OsFeaturePillar.ASSISTANT,
            OsFeatureStatus.IMPLEMENTED,
            "پاسخ‌ها فقط از متن و فرادادهٔ موجود ساخته می‌شوند.",
            "studio/AiProviders.kt + TranscriptInsights"
        ),
        feature(
            "assistant.semantic.search", "جست‌وجوی معنایی (واژگانی)", OsFeaturePillar.ASSISTANT,
            OsFeatureStatus.IMPLEMENTED,
            "جست‌وجوی زندهٔ زیرنویس به‌صورت واژگانی BM25 با تلورانس یک‌ویرایشی اجرا می‌شود و در رابط کاربری صریحاً «واژگانی» برچسب می‌خورد؛ مسیر برداری به جست‌وجوی زنده متصل نیست.",
            "studio/SemanticTranscriptSearch.kt + SemanticTranscriptSearchTest"
        ),
        feature(
            "assistant.library.intelligence", "جست‌وجوی رسانه‌ای کتابخانه", OsFeaturePillar.ASSISTANT,
            OsFeatureStatus.IMPLEMENTED,
            "یک صفحهٔ جست‌وجو که هم‌زمان نام و مسیر ویدیوهای کتابخانه و دیالوگ‌های ذخیره‌شده را با نرمال‌سازی فارسی/عربی می‌گردد، تعداد ویدیوهای دارای متن را صادقانه اعلام می‌کند و از هر جمله به زمان واقعی همان cue می‌پرد. جست‌وجو واژگانی است، نه برداری یا مولد؛ رونویسی خارج از کتابخانه دیده می‌شود ولی پخش آن ممکن نیست و رسانهٔ گنجینه هرگز فهرست نمی‌شود.",
            "ui/os6/MediaIntelligence.kt + MediaIntelligenceTest + ui/MediaIntelligenceScreen.kt"
        ),
        feature(
            "search.cue.fulltext", "شاخص متن کامل دیالوگ", OsFeaturePillar.ASSISTANT,
            OsFeatureStatus.IMPLEMENTED,
            "همهٔ cueهای رونویسی یک‌بار در یک شاخص تغییرناپذیر تاشده (فارسی/عربی و ارقام) با postings سه‌نویسه‌ای فهرست می‌شوند؛ هر جست‌وجو فقط نامزدها را با همان قاعدهٔ واژگانی قبلی بررسی می‌کند و شناسهٔ cue و زمان واقعی را برمی‌گرداند. رسانهٔ گنجینه در ساخت شاخص حذف می‌شود. این شاخص واژگانی است، نه برداری یا معنایی.",
            "ui/os6/CueFullTextIndex.kt + CueFullTextIndexTest + ui/os6/MediaIntelligenceIndex.kt"
        ),
        feature(
            "assistant.summary.grounded", "خلاصه با ارجاع به cue", OsFeaturePillar.ASSISTANT,
            OsFeatureStatus.IMPLEMENTED,
            "هر جملهٔ خلاصه پیش از نمایش با همان رونویسی تطبیق داده می‌شود: زمان و متن باید با یک cue برابر باشد و جمله فقط همراه با شناسهٔ همان cueها نمایش داده می‌شود. جمله‌های بدون پشتوانه حذف می‌شوند و اگر چیزی نماند، خلاصه «در دسترس نیست» اعلام می‌شود.",
            "studio/SummaryGrounding.kt + SummaryGroundingTest + ui/studio/AiStudioScreen.kt"
        ),
        feature(
            "playback.chapters.edit", "ویرایش فصل‌های متن", OsFeaturePillar.PLAYBACK,
            OsFeatureStatus.PARTIAL,
            "تغییر نام و تقسیم فصل‌ها فقط روی مرز cueهای واقعی همان رونویسی انجام می‌شود؛ تقسیم خالی یا خارج از فصل رد می‌شود و زمان cueها بازنویسی نمی‌شود. ویرایش‌ها فقط در همان صفحه و جلسه می‌مانند و ذخیره نمی‌شوند.",
            "feature/player/ChapterEditing.kt + ChapterEditingTest + ui/studio/SearchAndChapters.kt"
        ),
        feature(
            "assistant.frames", "درک فریم تصویری (روی‌دستگاه)", OsFeaturePillar.ASSISTANT,
            OsFeatureStatus.PARTIAL,
            "استخراج فریم واقعی و برچسب/متن با ML Kit روی‌دستگاه، با ارجاع فقط به فریم‌های بررسی‌شده. مدل چندوجهی مولد (VLM) همراه برنامه نیست و پاسخ‌ها توصیفی/استخراجی‌اند، نه تولیدی.",
            "studio/vision/FrameSampler.kt + OnDeviceVisionQa.kt + VisionGrounding.kt + VisionGroundingTest",
            dependencies = listOf("ML Kit image labeling", "ML Kit text recognition")
        ),
        feature(
            "ux.experience.modes", "حالت‌های ساده/پیشرفته/حرفه‌ای", OsFeaturePillar.UX,
            OsFeatureStatus.IMPLEMENTED,
            "حالت تجربه، ناوبری و تنظیمات را بدون حذف قابلیت‌های فعال ساده می‌کند.",
            "os4/OsExperienceMode.kt + OsAppearanceTest"
        ),
        feature(
            "ux.prism.identity", "هویت بصری PRISM", OsFeaturePillar.UX,
            OsFeatureStatus.IMPLEMENTED,
            "نشان برداری PRISM، خط مویی و برچسب‌های فارسی مشترک در سرصفحهٔ خانه، کتابخانه، تنظیمات و استودیو؛ هیچ بیت‌مپ یا انیمیشن تزئینی اضافه نشده و برچسب انگلیسی در رابط راست‌به‌چپ حذف شده است.",
            "designsystem/OsIdentity.kt + ui/components/Os6Components.kt + OsIdentityTest"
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
            "security.vault.export", "خروجی و بازگردانی گنجینه", OsFeaturePillar.SECURITY,
            OsFeatureStatus.PARTIAL,
            "خروجی رمزگشایی‌شده پیش از نوشتن نخستین بایت، یکپارچگی همهٔ تکه‌ها را تأیید می‌کند؛ کانتینر آسیب‌دیده یا دست‌کاری‌شده رد می‌شود و خروجی جزئی ساخته نمی‌شود. بازگردانی به گنجینه یعنی رمزگذاری دوبارهٔ فایل مقصد؛ کانتینر خراب بازیابی نمی‌شود.",
            "security/vault/VaultRepository.kt + VaultExportIntegrityTest + VaultCorruptChunkExportInstrumentedTest",
            blocker = "خروجی و بازگردانی گنجینه در این محیط روی دستگاه آزمون نشد."
        ),
        feature(
            "security.playback.gate", "دروازهٔ پخش در سرویس", OsFeaturePillar.SECURITY,
            OsFeatureStatus.PARTIAL,
            "قفل برنامه و گنجینه در خود سرویس پخش اعمال می‌شوند: فرمان‌های تغییردهنده از کنترلرهای مورداعتماد رد می‌شوند، پخش گیت‌شده فوراً متوقف می‌شود و وضعیت دروازه هنگام رفتن به پس‌زمینه هم‌زمان منتشر می‌شود.",
            "engine/playback/PlaybackAccessGate.kt + OsPlaybackService.kt + OsPlaybackSessionGateInstrumentedTest",
            blocker = "اثبات انتها به انتها به دستگاه با MediaSession، قفل صفحه و اعلان رسانه نیاز دارد؛ اجرا نشد."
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
            "ecosystem.backup.recovery", "بازیابی مقاوم پشتیبان", OsFeaturePillar.ECOSYSTEM,
            OsFeatureStatus.PARTIAL,
            "بازیابی پشتیبان رکورد خراب را نادیده می‌گیرد، بخش و دلیل آن را گزارش می‌کند و رکوردهای سالم را نگه می‌دارد؛ چک‌سام، نسخهٔ schema و سقف‌ها همچنان کل فایل را رد می‌کنند. ژورنال بازگردانی همه‌یا‌هیچ است.",
            "studio/BackupModels.kt + studio/BackupRestoreJournal.kt + BackupCodecReportingTest",
            blocker = "بازگردانی و ژورنال روی دستگاه آزمون نشد."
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
            "studio.export.conversion", "تبدیل و فشرده‌سازی واقعی", OsFeaturePillar.STUDIO,
            OsFeatureStatus.PARTIAL,
            "رمزگشایی و رمزگذاری واقعی با Media3 Transformer روی رمزگذار MediaCodec دستگاه؛ تغییر کدک/رزولوشن و نگاشت تن HDR. ظرف خروجی فعلاً MP4 است و پشتیبانی کدک به سخت‌افزار دستگاه بستگی دارد.",
            "studio/TranscodePlan.kt + services/VideoTranscoder.kt + TranscodePlanTest",
            dependencies = listOf("androidx.media3:media3-transformer")
        ),
        feature(
            "ecosystem.tv", "پشتیبانی Android TV", OsFeaturePillar.ECOSYSTEM,
            OsFeatureStatus.PARTIAL,
            "اعلام leanback اختیاری، بنر تلویزیون و ورودی LEANBACK_LAUNCHER اضافه شده است؛ پیمایش D-pad و تمرکز روی دستگاه تلویزیون هنوز QA نشده.",
            "AndroidManifest.xml + res/drawable/tv_banner.xml"
        ),
        feature(
            "subtitles.translation", "ترجمهٔ عصبی روی‌دستگاه", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.PARTIAL,
            "ترجمهٔ عصبی واقعی با ML Kit برای ۵۹ زبان از جمله فارسی؛ مدل هر جفت‌زبان با رضایت کاربر یک‌بار دانلود و سپس آفلاین اجرا می‌شود. زمان‌بندی و تعداد دیالوگ‌ها تغییر نمی‌کند. کیفیت به مدل ML Kit وابسته است و موتور عصبی جایگزین (NLLB/M2M100) در این نسخه همراه برنامه نیست؛ QA انسانی و دستگاه هنوز انجام نشده است.",
            "services/MlKitTranslationProvider.kt + services/SubtitleTranslationEngine.kt + TranslationLanguagesTest + SubtitleTranslationEngineContextTest",
            dependencies = listOf("com.google.mlkit:translate")
        ),
        feature(
            "subtitles.translation.local.neural", "موتور عصبی جایگزین (NLLB/M2M100)", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.UNAVAILABLE,
            "NLLB-200 distilled 600M (مجوز CC-BY-NC-4.0، چک‌پوینت fp32 ۲٫۴۶GB) و M2M100 418M (MIT، ۱٫۹۴GB) جفت فارسی/انگلیسی دارند، اما هیچ‌کدام با ONNX/توکنایزر و مسیر نصب در برنامه نیستند. OPUS-MT در این محیط تأیید نشد.",
            "services/TranslationEngineCatalog.kt + TranslationEngineCatalogTest",
            blocker = "آرتیفکت ONNX، توکنایزر و مسیر دانلود/نصب قابل‌ادامه برای هیچ مدل عصبی جایگزینی در مخزن نیست؛ NLLB مجوز غیرتجاری دارد و M2M100 حدود ۱٫۹۴GB است. موتور فعال همچنان ML Kit است.",
            dependencies = listOf("onnxruntime-android", "model download/install path")
        ),
        feature(
            "subtitles.translation.glossary", "واژه‌نامهٔ ترجمهٔ محلی", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.IMPLEMENTED,
            "واژه‌های نام/مکان به‌صورت محلی و قابل محدودکردن به جفت‌زبان ذخیره می‌شوند. واژه‌نامه مدل را مجبور به انتخاب واژه نمی‌کند؛ اگر مدل واژهٔ الزامی را کنار بگذارد، همان دیالوگ با متن اصلی و هشدار نگه داشته می‌شود. حذف هر واژه فقط همان جفت‌زبان را تغییر می‌دهد.",
            "subtitles/TranslationGlossary.kt + subtitles/TranslationGlossaryStore.kt + TranslationGlossaryStoreTest + ui/studio/TranslationGlossaryEditor.kt"
        ),
        feature(
            "subtitles.translation.bilingual", "زیرنویس دوزبانه", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.IMPLEMENTED,
            "متن اصلی و ترجمه در یک cue با ترتیب قابل انتخاب (ترجمه اول/متن اصلی اول) ترکیب می‌شوند و زمان‌بندی هر دو یکی می‌ماند. Media3/فرمت SRT سبک جداگانه برای هر خط نمی‌دهد، بنابراین اندازهٔ جداگانه برای هر زبان ارائه نمی‌شود.",
            "subtitles/BilingualSubtitleComposer.kt + BilingualSubtitleComposerTest + studio/asr/TranscriptionService.kt"
        ),
        feature(
            "subtitles.diarization", "تشخیص هویت گوینده (MFCC + خوشه‌بندی)", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.PARTIAL,
            "خط لولهٔ واقعی آکوستیک: MFCC از PCM، embedding آماری گوینده و خوشه‌بندی تجمعی؛ بخش‌های کوتاه یا کم‌اطمینان «نامشخص» برچسب می‌خورند. سبک‌وزن است و به‌جای مدل DNN از ویژگی‌های MFCC استفاده می‌کند.",
            "subtitles/diarization/* + DiarizationPipelineTest + DiarizationEvaluatorTest",
            dependencies = listOf("MediaCodec PCM decode")
        ),
        feature(
            "playback.hdr", "نگاشت تن HDR با مسیر واقعی", OsFeaturePillar.PLAYBACK,
            OsFeatureStatus.PARTIAL,
            "سیاست واقعی: SDR بدون تبدیل، HDR روی نمایشگر HDR بدون تبدیل، و HDR روی SDR با نگاشت تن MediaCodec (API 31+) یا OpenGL؛ در نبود مسیر، SDR تقریبی با برچسب افت کیفیت. تصمیم به hdrMode واقعی Media3 Transformer وصل شده است.",
            "feature/player/HdrToneMapping.kt + HdrToneMappingTest + services/VideoTranscoder.kt",
            dependencies = listOf("Media3 Transformer HDR modes")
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
            "ecosystem.second.device", "همگام‌سازی و کنترل دستگاه دوم", OsFeaturePillar.ECOSYSTEM,
            OsFeatureStatus.PARTIAL,
            "پروتکل واقعی شبکهٔ محلی: جفت‌سازی با کلید مشترک و کد تأیید، کانال AES-256-GCM با شمارندهٔ ضدبازپخش، فرمان‌های محدود و ادغام وضعیت با تشخیص تعارض؛ کشف سرویس با NSD. فرمان‌ها به پخش‌کنندهٔ واقعی وصل‌اند. QA با دو دستگاه فیزیکی هنوز انجام نشده و همگام‌سازی ابری وجود ندارد.",
            "sync/SyncCrypto.kt + SyncProtocol.kt + SyncState.kt + LocalSyncTransport.kt + SyncDiscovery.kt + SyncCryptoTest + SyncProtocolTest",
            dependencies = listOf("Android NSD", "JCE AES-GCM")
        ),
        feature(
            "ecosystem.plugins", "سامانهٔ افزونهٔ امن", OsFeaturePillar.ECOSYSTEM,
            OsFeatureStatus.PARTIAL,
            "مانیفست نسخه‌دار با مجوزهای محدود، امضای ECDSA P-256 و فهرست کلیدهای مورد اعتماد، نصب/فعال/غیرفعال/حذف پایدار و سندباکس قاعدهٔ جایگزینی محدود بدون کد دلخواه درون‌فرایندی. قواعد هنوز به‌طور خودکار روی زیرنویس پخش اعمال نمی‌شوند و اجرای DEX ثالث عمداً پشتیبانی نمی‌شود.",
            "plugin/PluginManifest.kt + PluginSignature.kt + PluginRegistry.kt + PluginRuntime.kt + plugin tests",
            dependencies = listOf("JCE ECDSA")
        ),
        feature(
            "asr.offline.vosk", "گفتار به متن آفلاین (Vosk)", OsFeaturePillar.SUBTITLES,
            OsFeatureStatus.IMPLEMENTED,
            "تشخیص گفتار آفلاین واقعی با Vosk روی مدل‌های رسمی که با رضایت کاربر دانلود می‌شوند؛ Vosk فقط ASR است و ترجمه ادعا نمی‌شود.",
            "studio/asr/VoskSpeechToTextProvider.kt + VoskModelArchive.kt"
        ),
        feature(
            "search.embedding", "جست‌وجوی معنایی برداری (ONNX)", OsFeaturePillar.STUDIO,
            OsFeatureStatus.UNAVAILABLE,
            "موتور embedding (ONNX Runtime + WordPiece + شاخص برداری) واقعی و آزمون‌شده است، اما مدل ONNX و فایل واژگان همراه برنامه نیستند، هیچ مسیر نصب درون‌برنامه‌ای برای آن‌ها وجود ندارد و موتور برداری به جست‌وجوی زنده متصل نشده است. جست‌وجوی زنده فقط واژگانی (BM25) با برچسب صریح است.",
            "studio/embedding/* + OnnxEmbeddingEngine.kt + EmbeddingIndexTest + HybridTranscriptSearchTest",
            blocker = "مدل embedding و vocab.txt همراه برنامه نیستند و مسیر نصب/اتصال درون‌برنامه‌ای ندارند؛ بنابراین حالت برداری در برنامهٔ فعلی اجرا نمی‌شود.",
            dependencies = listOf("com.microsoft.onnxruntime:onnxruntime-android")
        ),
        feature(
            "vision.vqa", "پرسش تصویری از ویدیو", OsFeaturePillar.STUDIO,
            OsFeatureStatus.PARTIAL,
            "استخراج فریم واقعی با MediaMetadataRetriever و تحلیل روی‌دستگاه با ML Kit (برچسب تصویر و متن لاتین)؛ پاسخ فقط به فریم‌های بررسی‌شده ارجاع می‌دهد. مدل چندوجهی مولد همراه برنامه نیست و OCR فارسی پشتیبانی نمی‌شود.",
            "studio/vision/FrameSampler.kt + OnDeviceVisionQa.kt + VisionGrounding.kt + VisionGroundingTest",
            dependencies = listOf("ML Kit image labeling", "ML Kit text recognition")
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
