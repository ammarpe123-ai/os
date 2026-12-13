package com.path.player.feature.library

import java.util.concurrent.atomic.AtomicLong

/**
 * Prevents an older asynchronous folder scan from publishing after a newer
 * selection or an explicit invalidation.
 */
internal class MediaFolderScanGate {
    private val sequence = AtomicLong(0L)

    fun begin(): Long = sequence.incrementAndGet()

    fun isCurrent(token: Long): Boolean = token > 0L && sequence.get() == token

    fun invalidate(): Long = sequence.incrementAndGet()
}
