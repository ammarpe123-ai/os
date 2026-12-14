package com.path.player.studio

import java.time.Instant
import java.time.ZoneId

data class WatchEvent(
    val mediaUri: String,
    val epochDay: Long,
    val watchedMs: Long
) {
    init {
        require(mediaUri.isNotBlank()) { "Watch event media URI cannot be blank." }
        require(watchedMs > 0L) { "Watch event duration must be positive." }
    }
}

data class WatchDayTotal(val epochDay: Long, val watchedMs: Long)

data class WatchMediaTotal(val mediaUri: String, val watchedMs: Long)

data class WatchSummary(
    val todayMs: Long,
    val last7DaysMs: Long,
    val last30DaysMs: Long,
    val totalMs: Long,
    val daily: List<WatchDayTotal>,
    val topMedia: List<WatchMediaTotal>
) {
    val isEmpty: Boolean get() = totalMs <= 0L
}

object WatchAnalytics {
    const val MAX_EVENTS = 10_000

    fun epochDay(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate().toEpochDay()

    fun addWatch(
        events: List<WatchEvent>,
        mediaUri: String,
        watchedMs: Long,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<WatchEvent> {
        if (watchedMs <= 0L) return events
        require(mediaUri.isNotBlank()) { "Watch media URI cannot be blank." }
        val day = epochDay(nowMs, zone)
        val existing = events.firstOrNull { it.mediaUri == mediaUri && it.epochDay == day }
        val updated = if (existing != null) {
            events.map {
                if (it === existing) it.copy(watchedMs = it.watchedMs + watchedMs) else it
            }
        } else {
            events + WatchEvent(mediaUri, day, watchedMs)
        }
        return updated.sortedWith(
            compareByDescending<WatchEvent> { it.epochDay }.thenBy { it.mediaUri }
        ).take(MAX_EVENTS)
    }

    fun summarize(
        events: List<WatchEvent>,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): WatchSummary {
        val today = epochDay(nowMs, zone)
        val daily = events.groupBy { it.epochDay }
            .map { (day, items) -> WatchDayTotal(day, items.sumOf { it.watchedMs }) }
            .sortedByDescending { it.epochDay }
        val topMedia = events.groupBy { it.mediaUri }
            .map { (uri, items) -> WatchMediaTotal(uri, items.sumOf { it.watchedMs }) }
            .sortedByDescending { it.watchedMs }
            .take(10)
        return WatchSummary(
            todayMs = daily.firstOrNull { it.epochDay == today }?.watchedMs ?: 0L,
            last7DaysMs = daily.filter { it.epochDay in (today - 6)..today }.sumOf { it.watchedMs },
            last30DaysMs = daily.filter { it.epochDay in (today - 29)..today }.sumOf { it.watchedMs },
            totalMs = events.sumOf { it.watchedMs },
            daily = daily.take(90),
            topMedia = topMedia
        )
    }
}

/**
 * Converts periodic player samples into wall-clock watch time.
 * Position deltas are not used because they do not equal viewing time at
 * non-1x speeds. Large time gaps (paused process, background throttle) are
 * discarded instead of inflating the total.
 */
class WatchTimeAccumulator(
    private val maxSampleGapMs: Long = 5_000L
) {
    private var lastMediaUri: String? = null
    private var lastSampleElapsedMs: Long? = null

    fun sample(mediaUri: String?, isPlaying: Boolean, nowElapsedMs: Long): Long {
        if (!isPlaying || mediaUri == null) {
            lastMediaUri = mediaUri
            lastSampleElapsedMs = null
            return 0L
        }
        val previousMedia = lastMediaUri
        val previousTime = lastSampleElapsedMs
        lastMediaUri = mediaUri
        lastSampleElapsedMs = nowElapsedMs
        if (previousMedia != mediaUri || previousTime == null) return 0L
        val delta = nowElapsedMs - previousTime
        return if (delta in 0L..maxSampleGapMs) delta else 0L
    }

    fun reset() {
        lastMediaUri = null
        lastSampleElapsedMs = null
    }
}
