package com.path.player.services

import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class CodecProgressGuardTest {
    @Test
    fun `failsAfterInactivityLimit`() {
        var now = 1_000_000_000L
        val guard = CodecProgressGuard(idleTimeoutMs = 30, clockNanos = { now })

        now += 31_000_000L

        assertThrows(IOException::class.java) { guard.check("decoder") }
    }

    @Test
    fun `progressResetsInactivityWindow`() {
        var now = 1_000_000_000L
        val guard = CodecProgressGuard(idleTimeoutMs = 30, clockNanos = { now })

        now += 25_000_000L
        guard.markProgress()
        now += 25_000_000L

        guard.check("encoder")
    }

    @Test
    fun `doesNotApplyTotalRuntimeLimitWhenProgressContinues`() {
        var now = 1_000_000_000L
        val guard = CodecProgressGuard(idleTimeoutMs = 30, clockNanos = { now })

        repeat(10) {
            now += 25_000_000L
            guard.markProgress()
            guard.check("codec")
        }
    }
}
