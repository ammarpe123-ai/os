package com.path.player.ui.ags

/**
 * The Settings entry-point copy for the AGS graphics center.
 *
 * Kept as constants so a unit test can guard the boundary claim: AGS tunes the interface only
 * and never touches the video. Video fit, crop, decoder and colour stay player-owned, so the
 * entry copy must not advertise a video control here.
 */
internal object AgsSettingsCopy {

    const val CARD_TITLE = "مرکز گرافیک AGS"

    const val CARD_SUBTITLE = "پروفایل‌های ظاهری، عمق، جلوه‌ها و عیب‌یابی گرافیک"

    const val CARD_BODY =
        "ظاهر، درخشش محیطی، شفافیت شیشه و عمق سطوح را در یک مرکز واحد مدیریت کن. " +
            "AGS فقط ظاهر رابط را تغییر می‌دهد و به تصویر ویدیو دست نمی‌زند؛ " +
            "هر پروفایل پیکربندی مستقل خودش را دارد و هیچ تنظیمی بدون تأیید تو جایگزین نمی‌شود."

    const val OPEN_LABEL = "بازکردن مرکز گرافیک AGS"
}
