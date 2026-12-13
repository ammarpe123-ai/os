package com.path.player.feature.player

import androidx.media3.common.PlaybackException

data class PlaybackErrorDescription(
    val title: String,
    val action: String,
    val errorCode: Int
) {
    fun toUserMessage(): String =
        "$title\n$action\nکد فنی: $errorCode"
}

/**
 * Converts Media3 error categories into actionable Persian guidance.
 * Raw exception messages are intentionally not exposed to the UI.
 */
object PlaybackErrorClassifier {
    fun describe(errorCode: Int): PlaybackErrorDescription {
        val (title, action) = when (errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "اتصال به ویدیو برقرار نشد." to
                    "اینترنت، درستی لینک و در دسترس بودن سرور را بررسی کن؛ سپس دوباره تلاش کن."

            PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                "سرور ویدیو پاسخ قابل پخش نداد." to
                    "ممکن است لینک مستقیم نباشد، منقضی شده باشد یا سرور به ورود حساب نیاز داشته باشد."

            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                "فایل ویدیو پیدا نشد." to
                    "فایل را دوباره انتخاب کن و مطمئن شو جابه‌جا یا حذف نشده است."

            PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
            PlaybackException.ERROR_CODE_PERMISSION_DENIED ->
                "دسترسی به فایل صادر نشده است." to
                    "فایل را دوباره از انتخاب‌گر گوشی باز کن تا دسترسی لازم داده شود."

            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED ->
                "این اتصال ناامن توسط اندروید مسدود شد." to
                    "اگر امکان دارد از لینک HTTPS استفاده کن."

            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                "ساختار فایل یا استریم خراب است." to
                    "نسخهٔ سالم فایل را امتحان کن؛ تغییر پسوند به‌تنهایی فرمت را تبدیل نمی‌کند."

            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                "ساختار این رسانه پشتیبانی نمی‌شود." to
                    "یک نسخه با ظرف رسانه‌ای رایج‌تر مانند MP4 یا MKV امتحان کن."

            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
                "رمزگشایی ویدیو یا صدا ناموفق بود." to
                    "ممکن است کدک روی دستگاه پشتیبانی نشود؛ نسخهٔ دیگری از فایل یا کدک سازگارتر را امتحان کن."

            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
                "کیفیت یا مشخصات این رسانه از توان رمزگشایی دستگاه بالاتر است." to
                    "نسخه‌ای با وضوح، نرخ فریم یا پروفایل کدک پایین‌تر امتحان کن."

            PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED ->
                "منابع رمزگشایی دستگاه در اختیار برنامهٔ دیگری قرار گرفت." to
                    "برنامه‌های سنگین دیگر را ببند و پخش را دوباره شروع کن."

            PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_OFFLOAD_INIT_FAILED,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_OFFLOAD_WRITE_FAILED ->
                "خروجی صدای دستگاه آماده نشد." to
                    "صدای رسانه یا دستگاه را بررسی کن؛ هدفون را جدا و وصل کن یا برنامه را دوباره باز کن."

            PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW ->
                "جایگاه پخش از پنجرهٔ پخش زنده عقب افتاده است." to
                    "پخش زنده را از موقعیت فعلی دوباره آغاز کن."

            PlaybackException.ERROR_CODE_TIMEOUT ->
                "زمان انتظار پخش به پایان رسید." to
                    "اتصال یا پاسخ منبع رسانه کند است؛ کمی بعد دوباره تلاش کن."

            else ->
                "پخش این رسانه با خطای پیش‌بینی‌نشده متوقف شد." to
                    "فایل یا لینک دیگری را امتحان کن. اگر مشکل تکرار شد، کد فنی را برای بررسی نگه دار."
        }
        return PlaybackErrorDescription(title, action, errorCode)
    }
}
