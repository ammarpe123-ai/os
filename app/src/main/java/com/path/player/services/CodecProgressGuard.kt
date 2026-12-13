package com.path.player.services

import java.io.IOException
import java.io.InterruptedIOException

/**
 * Stops a codec pipeline when it is cancelled or makes no observable progress.
 * The timeout is an inactivity limit, not a total media-duration limit.
 */
internal class CodecProgressGuard(
    private val idleTimeoutMs: Long = 30_000L,
    private val clockNanos: () -> Long = System::nanoTime
) {
    private var lastProgressNanos: Long = clockNanos()

    init {
        require(idleTimeoutMs > 0L) { "idleTimeoutMs must be positive" }
    }

    fun markProgress() {
        lastProgressNanos = clockNanos()
    }

    fun check(stage: String) {
        if (Thread.currentThread().isInterrupted) {
            throw InterruptedIOException("پردازش صوت لغو شد.")
        }
        val idleMs = (clockNanos() - lastProgressNanos).coerceAtLeast(0L) / 1_000_000L
        if (idleMs > idleTimeoutMs) {
            throw IOException("پردازش صوت در مرحلهٔ $stage بیش از ${idleTimeoutMs / 1000} ثانیه پیشرفتی نداشت.")
        }
    }
}
