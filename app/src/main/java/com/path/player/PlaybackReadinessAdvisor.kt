package com.path.player

enum class PlaybackReadiness { READY, CAUTION, UNSUPPORTED }

data class PlaybackReadinessReport(
    val readiness: PlaybackReadiness,
    val findings: List<String>,
    val recommendations: List<String>
)

object PlaybackReadinessAdvisor {
    fun assess(report: MediaPreflightReport): PlaybackReadinessReport {
        val findings = mutableListOf<String>()
        val recommendations = mutableListOf<String>()
        var unsupported = false
        var caution = false

        val relevantTracks = report.tracks.filter { it.kind == MediaTrackKind.VIDEO || it.kind == MediaTrackKind.AUDIO }
        if (relevantTracks.isEmpty()) {
            caution = true
            findings += "ترک صوتی یا تصویری قابل ارزیابی پیدا نشد."
            recommendations += "ساختار فایل و پشتیبانی ظرف رسانه را بررسی کن."
        }

        relevantTracks.forEach { track ->
            val trackLabel = if (track.kind == MediaTrackKind.VIDEO) "تصویر" else "صدا"
            if (!track.decoderAvailable) {
                unsupported = true
                findings += "برای ترک $trackLabel با کدک ${track.mimeType} رمزگشای منطبق پیدا نشد."
                recommendations += "نسخه‌ای با کدک رایج‌تر و سازگار با دستگاه انتخاب کن."
                return@forEach
            }

            if (track.kind == MediaTrackKind.VIDEO) {
                val pixels = if (track.width != null && track.height != null) {
                    track.width.toLong() * track.height.toLong()
                } else null
                if (pixels != null && pixels > 8_294_400L) {
                    caution = true
                    findings += "وضوح تصویر بالاتر از 4K است و فشار پردازشی زیادی دارد."
                    recommendations += "در صورت لگ، نسخهٔ 4K یا پایین‌تر را امتحان کن."
                }
                if (track.frameRate != null && track.frameRate > 60f) {
                    caution = true
                    findings += "نرخ فریم بالاتر از 60fps است."
                    recommendations += "اگر پخش روان نبود، نسخهٔ 30 یا 60fps را انتخاب کن."
                }
                if (track.bitRate != null && track.bitRate > 80_000_000) {
                    caution = true
                    findings += "بیت‌ریت تصویر بسیار بالاست و ممکن است خواندن فایل یا رمزگشایی را سنگین کند."
                    recommendations += "نسخه‌ای با بیت‌ریت پایین‌تر را امتحان کن."
                }
            } else {
                if (track.channelCount != null && track.channelCount > 6) {
                    caution = true
                    findings += "صدای چندکاناله با بیش از 6 کانال شناسایی شد."
                    recommendations += "در صورت بی‌صدایی یا ناسازگاری، ترک صوتی استریو را انتخاب کن."
                }
                if (track.sampleRate != null && track.sampleRate > 96_000) {
                    caution = true
                    findings += "نرخ نمونه‌برداری صدا بالاتر از 96kHz است."
                    recommendations += "در صورت اختلال صوتی، نسخهٔ صوتی با نرخ نمونه‌برداری پایین‌تر را امتحان کن."
                }
            }
        }

        val readiness = when {
            unsupported -> PlaybackReadiness.UNSUPPORTED
            caution -> PlaybackReadiness.CAUTION
            else -> PlaybackReadiness.READY
        }
        if (readiness == PlaybackReadiness.READY) {
            findings += "نشانهٔ پرخطری در مشخصات قابل بررسی پیدا نشد."
            recommendations += "پخش را با تنظیمات فعلی آغاز کن؛ این ارزیابی جای آزمایش واقعی را نمی‌گیرد."
        }
        return PlaybackReadinessReport(
            readiness = readiness,
            findings = findings.distinct(),
            recommendations = recommendations.distinct()
        )
    }
}
