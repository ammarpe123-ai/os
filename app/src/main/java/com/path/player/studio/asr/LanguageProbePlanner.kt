package com.path.player.studio.asr

data class ProbeWindow(val startMs: Long, val endMs: Long) {
    init {
        require(startMs >= 0L) { "Probe start cannot be negative." }
        require(endMs > startMs) { "Probe end must follow its start." }
    }

    val durationMs: Long get() = endMs - startMs
}

/**
 * Chooses short, bounded audio windows for language identification.
 *
 * Windows avoid the first 10% of the file (intros, logos, music) and are spread across
 * the middle and end, so one musical or silent stretch cannot decide the language alone.
 * The total probing budget is capped to keep a one-tap run responsive.
 */
object LanguageProbePlanner {
    const val DEFAULT_WINDOW_MS = 20_000L
    const val MAX_TOTAL_PROBE_MS = 60_000L

    fun plan(
        durationMs: Long,
        windowDurationMs: Long = DEFAULT_WINDOW_MS,
        maxWindows: Int = 3
    ): List<ProbeWindow> {
        require(windowDurationMs in 5_000L..30_000L)
        require(maxWindows in 1..5)
        if (durationMs <= 0L) {
            return listOf(ProbeWindow(0L, windowDurationMs))
        }
        val budget = minOf(durationMs, MAX_TOTAL_PROBE_MS, windowDurationMs * maxWindows)
        if (durationMs <= 15_000L) {
            return listOf(ProbeWindow(0L, durationMs))
        }
        if (durationMs <= 45_000L) {
            val start = (durationMs / 10).coerceAtLeast(0L)
            if (maxWindows >= 2 && durationMs >= 20_000L) {
                val available = durationMs - start
                val length = minOf(windowDurationMs, available / 2).coerceAtLeast(5_000L)
                val first = ProbeWindow(start, minOf(durationMs, start + length))
                val secondStart = maxOf(first.endMs, durationMs - length)
                val second = ProbeWindow(secondStart, minOf(durationMs, secondStart + length))
                if (second.endMs > second.startMs) return listOf(first, second)
            }
            val end = minOf(durationMs, start + windowDurationMs)
            return listOf(ProbeWindow(start, end))
        }

        val windows = ArrayList<ProbeWindow>()
        val fractions = when (maxWindows) {
            1 -> listOf(0.5)
            2 -> listOf(0.3, 0.7)
            else -> listOf(0.2, 0.5, 0.8)
        }
        var used = 0L
        fractions.forEach { fraction ->
            if (used >= budget) return@forEach
            val length = minOf(windowDurationMs, budget - used)
            if (length < 5_000L) return@forEach
            val center = (durationMs * fraction).toLong()
            var start = (center - length / 2).coerceAtLeast(durationMs / 10)
            start = start.coerceAtMost((durationMs - length).coerceAtLeast(0L))
            val end = minOf(durationMs, start + length)
            if (windows.none { it.startMs < end && start < it.endMs }) {
                windows += ProbeWindow(start, end)
                used += end - start
            }
        }
        return windows.ifEmpty { listOf(ProbeWindow(0L, minOf(durationMs, windowDurationMs))) }
    }
}
