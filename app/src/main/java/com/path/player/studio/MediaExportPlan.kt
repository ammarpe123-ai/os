package com.path.player.studio

enum class MediaExportMode { VIDEO_AND_AUDIO, AUDIO_ONLY }

data class MediaExportRequest(
    val sourceDurationMs: Long,
    val startMs: Long,
    val endMs: Long,
    val mode: MediaExportMode = MediaExportMode.VIDEO_AND_AUDIO
)

data class MediaExportPlan(
    val startMs: Long,
    val endMs: Long,
    val mode: MediaExportMode
) {
    val durationMs: Long get() = endMs - startMs
    val isAudioOnly: Boolean get() = mode == MediaExportMode.AUDIO_ONLY
}

/**
 * Validates a clip range before it reaches MediaExtractor/MediaMuxer. The trim is a lossless
 * remux; the video start snaps back to the previous keyframe, so the plan is honest about the
 * requested range and does not promise frame-accurate cutting.
 */
object MediaExportPlanner {
    const val MIN_CLIP_MS = 500L
    const val MAX_CLIP_MS = 6L * 60L * 60L * 1_000L

    fun plan(request: MediaExportRequest): MediaExportPlan {
        require(request.sourceDurationMs > 0L) { "مدت ویدیو مشخص نیست؛ برش ممکن نیست." }
        require(request.startMs >= 0L) { "زمان شروع برش نمی‌تواند منفی باشد." }
        require(request.endMs > request.startMs) { "زمان پایان باید بعد از شروع باشد." }
        val end = request.endMs.coerceAtMost(request.sourceDurationMs)
        val start = request.startMs.coerceAtMost(end)
        require(end > start) { "بازهٔ برش خالی است." }
        require(end - start >= MIN_CLIP_MS) {
            "بازهٔ برش باید دست‌کم ${MIN_CLIP_MS / 1000} ثانیه باشد."
        }
        require(end - start <= MAX_CLIP_MS) { "بازهٔ برش بیش از حد طولانی است." }
        return MediaExportPlan(start, end, request.mode)
    }
}
