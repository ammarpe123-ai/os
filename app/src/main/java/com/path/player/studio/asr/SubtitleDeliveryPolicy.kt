package com.path.player.studio.asr

/**
 * Decides whether a transcription run really produced a deliverable subtitle file.
 *
 * A run is only successful when cues exist **and** a durable subtitle file was written.
 * This keeps the UI from announcing success when recognition or file creation failed.
 */
sealed interface SubtitleDelivery {
    data class Delivered(val cueCount: Int) : SubtitleDelivery
    data class Rejected(val message: String) : SubtitleDelivery
}

object SubtitleDeliveryPolicy {
    fun evaluate(
        cueCount: Int,
        attachmentPath: String?,
        attachmentExists: Boolean,
        attachmentFailure: String? = null
    ): SubtitleDelivery {
        if (cueCount <= 0) {
            return SubtitleDelivery.Rejected("هیچ دیالوگی تولید نشد؛ زیرنویس ساخته نشد. مدل زبان و صدای ویدیو را بررسی کن.")
        }
        if (!attachmentFailure.isNullOrBlank()) {
            val detail = attachmentFailure.take(200)
            return SubtitleDelivery.Rejected("ذخیرهٔ فایل زیرنویس ناموفق بود؛ خروجی معتبر نیست. دوباره تلاش کن. ($detail)")
        }
        if (attachmentPath.isNullOrBlank()) {
            return SubtitleDelivery.Rejected("فایل زیرنویس ذخیره نشد؛ خروجی ساخته نشد. دوباره تلاش کن.")
        }
        if (!attachmentExists) {
            return SubtitleDelivery.Rejected("فایل زیرنویس ذخیره‌شده پیدا نشد؛ خروجی معتبر نیست. دوباره تلاش کن.")
        }
        return SubtitleDelivery.Delivered(cueCount)
    }

    /** Only a durable delivery may discard the resumable checkpoint. */
    fun shouldClearCheckpoint(delivery: SubtitleDelivery): Boolean =
        delivery is SubtitleDelivery.Delivered
}
