package ir.masir.os.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OsTimeAndExecutionTest {

    private class FakeMonotonicClock(var now: Long = 1_000L) : OsMonotonicClock {
        override fun nowNanos(): Long = now
    }

    @Test
    fun elapsedTimerUsesMonotonicTimeNotWallClock() {
        val monotonic = FakeMonotonicClock(100L)
        val timer = OsElapsedTimer.start(monotonic)
        monotonic.now = 450L
        assertEquals(350L, timer.elapsedNanos(monotonic))
    }

    @Test
    fun deadlineReportsRemainingTimeAndExpiry() {
        val clock = FakeMonotonicClock(1_000L)
        val deadline = OsDeadline.afterMillis(clock, timeoutMillis = 2L)
        clock.now = 1_501_000L
        assertEquals(500_000L, deadline.remainingNanos(clock))
        assertFalse(deadline.isExpired(clock))
        clock.now = 3_000_000L
        assertEquals(0L, deadline.remainingNanos(clock))
        assertTrue(deadline.isExpired(clock))
    }

    @Test
    fun deadlineRejectsInvalidOrOverflowingTimeouts() {
        val clock = FakeMonotonicClock()
        assertTrue(runCatching { OsDeadline.afterMillis(clock, 0L) }.isFailure)
        assertTrue(runCatching { OsDeadline.afterMillis(clock, -1L) }.isFailure)
        assertTrue(runCatching { OsDeadline.afterMillis(clock, Long.MAX_VALUE) }.isFailure)
    }

    @Test
    fun elapsedTimerDetectsBrokenMonotonicClock() {
        val clock = FakeMonotonicClock(100L)
        val timer = OsElapsedTimer.start(clock)
        clock.now = 99L
        assertTrue(runCatching { timer.elapsedNanos(clock) }.isFailure)
    }

    @Test
    fun dispatcherContractCarriesLaneAndReturnsHandle() {
        var receivedLane: OsTaskLane? = null
        var receivedTask: OsTask? = null
        val handle = object : OsTaskHandle {
            override fun cancel(): Boolean = true
            override val isDone: Boolean = false
            override val state: OsTaskState = OsTaskState.QUEUED
        }
        val dispatcher = OsTaskDispatcher { lane, task ->
            receivedLane = lane
            receivedTask = task
            OsResult.Success(handle)
        }
        val result = dispatcher.dispatch(OsTaskLane.BACKGROUND, OsTask { _ -> })
        assertEquals(OsTaskLane.BACKGROUND, receivedLane)
        assertTrue(receivedTask != null)
        assertTrue(result is OsResult.Success)
        assertTrue((result as OsResult.Success).value === handle)
    }

    @Test
    fun saturatedDispatcherCanReturnProcessingCapacityFailure() {
        val dispatcher = OsTaskDispatcher { _, _ ->
            OsResult.Failure(OsError.ResourceLimit(ResourceLimitKind.PROCESSING_CAPACITY))
        }
        val result = dispatcher.dispatch(OsTaskLane.CPU_INTENSIVE, OsTask { _ -> })
        assertEquals(
            OsResult.Failure(OsError.ResourceLimit(ResourceLimitKind.PROCESSING_CAPACITY)),
            result
        )
    }
}
