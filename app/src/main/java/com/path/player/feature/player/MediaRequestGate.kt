package com.path.player.feature.player

import java.util.concurrent.atomic.AtomicLong

/**
 * Identifies the newest media-opening request.
 *
 * Long-running preflight work may complete out of order. Only the request
 * holding the latest token is allowed to publish results or start playback.
 */
internal class MediaRequestGate {
    private val sequence = AtomicLong(0L)

    fun begin(): Long = sequence.incrementAndGet()

    fun isCurrent(token: Long): Boolean = token > 0L && sequence.get() == token

    fun invalidate(): Long = sequence.incrementAndGet()
}
