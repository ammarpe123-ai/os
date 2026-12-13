package com.path.player.subtitles

import java.util.concurrent.atomic.AtomicLong

/** Prevents stale asynchronous subtitle-import results from replacing newer selections. */
internal class SubtitleImportGate {
    private val generation = AtomicLong(0L)

    fun begin(): Long = generation.incrementAndGet()

    fun isCurrent(requestId: Long): Boolean = generation.get() == requestId

    fun invalidate() {
        generation.incrementAndGet()
    }
}
