package com.path.player.graphics

/**
 * The catalogue of graphics controls AGS can show, each with a truthful status. Only controls
 * with [AgsControlStatus.APPLIED] are interactive; the rest are listed so the user can see why
 * they are not offered, instead of being faked with a dead toggle.
 *
 * [AgsControlStatus.PLAYER_OWNED] exists for one control: video fit. It is real and supported,
 * but it belongs to the player and its own persisted setting, so AGS never edits it.
 */
enum class AgsControlStatus(val label: String, val interactive: Boolean) {
    APPLIED("اعمال می‌شود", true),
    NOT_APPLIED("به خط لولهٔ پخش اعمال نمی‌شود", false),
    PLAYER_OWNED("در پخش‌کننده، نه AGS", false)
}

/** Which editable profile field a control maps to, or null for read-only informational rows. */
enum class AgsProfileField { MOTION, AMBIENT, GLASS, DEPTH, VIGNETTE }

data class AgsControlEntry(
    val id: String,
    val title: String,
    val status: AgsControlStatus,
    val detail: String,
    val field: AgsProfileField? = null
)

object AgsControlCatalog {

    val entries: List<AgsControlEntry> = listOf(
        AgsControlEntry(
            id = "animation",
            title = "کیفیت پویانمایی",
            status = AgsControlStatus.APPLIED,
            detail = "با توکن‌های حرکت OS جفت است؛ حالت کاهش‌یافته همهٔ مدت‌زمان‌ها را صفر می‌کند.",
            field = AgsProfileField.MOTION
        ),
        AgsControlEntry(
            id = "ambient",
            title = "نورپردازی محیطی و جلوه‌های بصری",
            status = AgsControlStatus.APPLIED,
            detail = "شدت درخشش پس‌زمینهٔ رابط را واقعاً تغییر می‌دهد.",
            field = AgsProfileField.AMBIENT
        ),
        AgsControlEntry(
            id = "glass",
            title = "شفافیت سطوح شیشه‌ای",
            status = AgsControlStatus.APPLIED,
            detail = "کدری پنل‌های شیشه‌ای (نوارها، برگه‌ها، پوشش پخش) را واقعاً تغییر می‌دهد.",
            field = AgsProfileField.GLASS
        ),
        AgsControlEntry(
            id = "depth",
            title = "عمق سطوح",
            status = AgsControlStatus.APPLIED,
            detail = "سایه، هایلایت لبه و برق سطح را کم یا زیاد می‌کند؛ «مسطح» سایه را کامل حذف می‌کند.",
            field = AgsProfileField.DEPTH
        ),
        AgsControlEntry(
            id = "vignette",
            title = "قاب لبهٔ رابط",
            status = AgsControlStatus.APPLIED,
            detail = "تیره‌شدن ملایم لبه‌های صفحه را تغییر می‌دهد؛ فقط پشت رابط، هرگز روی ویدیو.",
            field = AgsProfileField.VIGNETTE
        ),
        AgsControlEntry(
            id = "video_fit",
            title = "تناسب تصویر ویدیو",
            status = AgsControlStatus.PLAYER_OWNED,
            detail = "واقعی است اما مال پخش‌کننده است: از تنظیمات و پوشش پخش تغییر می‌کند و در " +
                "os_player_settings ذخیره می‌شود. AGS عمداً هیچ کنترلی روی آن ندارد تا تغییر " +
                "پروفایل هرگز اندازهٔ تصویر را جابه‌جا نکند."
        ),
        AgsControlEntry(
            id = "anti_aliasing",
            title = "پادسایه‌زدن لبه‌ها (AA)",
            status = AgsControlStatus.NOT_APPLIED,
            detail = "فریم‌های ویدیو رمزگشایی و مستقیم روی Surface نمایش داده می‌شوند؛ OS مرحلهٔ سایه‌زن برای AA ندارد."
        ),
        AgsControlEntry(
            id = "shadows",
            title = "سایهٔ صحنه",
            status = AgsControlStatus.NOT_APPLIED,
            detail = "سایهٔ سطوح رابط با «عمق سطوح» کنترل می‌شود، اما OS سایهٔ سه‌بعدی صحنه ندارد."
        ),
        AgsControlEntry(
            id = "lighting",
            title = "نورپردازی صحنه",
            status = AgsControlStatus.NOT_APPLIED,
            detail = "ویدیو رمزگشایی‌شده است؛ صحنهٔ سه‌بعدی رندر نمی‌شود تا نورپردازی معنا داشته باشد."
        ),
        AgsControlEntry(
            id = "shaders",
            title = "سایه‌زن‌ها",
            status = AgsControlStatus.NOT_APPLIED,
            detail = "خط لولهٔ پخش زنده هیچ سایه‌زن سفارشی‌ای اجرا نمی‌کند."
        ),
        AgsControlEntry(
            id = "blur",
            title = "محوشدگی",
            status = AgsControlStatus.NOT_APPLIED,
            detail = "شیشه در OS شفافیت است نه محوشدگی بلادرنگ؛ محوشدگی پشتیبانی نمی‌شود."
        ),
        AgsControlEntry(
            id = "color",
            title = "پردازش رنگ ویدیو",
            status = AgsControlStatus.NOT_APPLIED,
            detail = "HDR/SDR توسط سکو مدیریت می‌شود؛ OS خط لولهٔ رنگ جداگانه‌ای ندارد."
        ),
        AgsControlEntry(
            id = "render_quality",
            title = "کیفیت رندر ویدیو",
            status = AgsControlStatus.NOT_APPLIED,
            detail = "کیفیت از رمزگشای سخت‌افزاری و خود فایل می‌آید؛ OS تصویر را بازنمونه‌برداری نمی‌کند."
        )
    )

    val applied: List<AgsControlEntry> get() = entries.filter { it.status == AgsControlStatus.APPLIED }

    val informational: List<AgsControlEntry> get() = entries.filter { it.status == AgsControlStatus.NOT_APPLIED }

    /** Controls that are real but owned by the player, so AGS never edits them. */
    val playerOwned: List<AgsControlEntry> get() = entries.filter { it.status == AgsControlStatus.PLAYER_OWNED }
}
