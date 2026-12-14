package ir.masir.os.platform.execution

import ir.masir.os.core.common.OsError
import ir.masir.os.core.common.OsResult
import ir.masir.os.core.common.OsTask
import ir.masir.os.core.common.OsTaskLane
import ir.masir.os.core.common.OsTaskState
import ir.masir.os.core.common.ResourceLimitKind
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoundedOsTaskDispatcherTest {

    private fun dispatcher() = BoundedOsTaskDispatcher(
        playbackControlThreads = 1,
        playbackControlQueueCapacity = 1,
        interactiveIoThreads = 1,
        interactiveIoQueueCapacity = 1,
        cpuThreads = 1,
        cpuQueueCapacity = 1,
        backgroundThreads = 1,
        backgroundQueueCapacity = 1
    )

    @Test
    fun executesOffCallerThreadAndCompletes() {
        val dispatcher = dispatcher()
        try {
            val caller = Thread.currentThread()
            val ranOn = AtomicReference<Thread>()
            val finished = CountDownLatch(1)
            val result = dispatcher.dispatch(OsTaskLane.BACKGROUND, OsTask { _ ->
                ranOn.set(Thread.currentThread())
                finished.countDown()
            })
            assertTrue(result is OsResult.Success)
            val handle = (result as OsResult.Success).value
            assertTrue(finished.await(2, TimeUnit.SECONDS))
            assertTrue(ranOn.get() !== caller)
            // The latch is released inside the task, before the dispatcher publishes the
            // terminal state, so poll the handle instead of asserting immediately.
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
            while (!handle.isDone && System.nanoTime() < deadline) Thread.sleep(5)
            assertTrue(handle.isDone)
            assertEquals(OsTaskState.SUCCEEDED, handle.state)
        } finally {
            dispatcher.close()
        }
    }

    @Test
    fun cancellingQueuedTaskPreventsExecutionAndReleasesCapacity() {
        val dispatcher = dispatcher()
        val release = CountDownLatch(1)
        try {
            val entered = CountDownLatch(1)
            val ranQueued = AtomicBoolean(false)
            val first = dispatcher.dispatch(OsTaskLane.BACKGROUND, OsTask { _ ->
                entered.countDown()
                release.await()
            })
            assertTrue(first is OsResult.Success)
            assertTrue(entered.await(2, TimeUnit.SECONDS))

            val queued = dispatcher.dispatch(OsTaskLane.BACKGROUND, OsTask { _ ->
                ranQueued.set(true)
            })
            assertTrue(queued is OsResult.Success)
            val queuedHandle = (queued as OsResult.Success).value
            assertTrue(queuedHandle.cancel())
            assertEquals(OsTaskState.CANCELLED, queuedHandle.state)

            val replacementFinished = CountDownLatch(1)
            val replacement = dispatcher.dispatch(OsTaskLane.BACKGROUND, OsTask { _ ->
                replacementFinished.countDown()
            })
            assertTrue(replacement is OsResult.Success)
            release.countDown()
            assertTrue(replacementFinished.await(2, TimeUnit.SECONDS))
            assertFalse(ranQueued.get())
        } finally {
            release.countDown()
            dispatcher.close()
        }
    }

    @Test
    fun runningTaskReceivesCooperativeCancellationSignal() {
        val dispatcher = dispatcher()
        val release = CountDownLatch(1)
        try {
            val entered = CountDownLatch(1)
            val observedCancellation = AtomicBoolean(false)
            val result = dispatcher.dispatch(OsTaskLane.CPU_INTENSIVE, OsTask { token ->
                entered.countDown()
                release.await()
                observedCancellation.set(token.isCancellationRequested)
            })
            assertTrue(result is OsResult.Success)
            val handle = (result as OsResult.Success).value
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            assertTrue(handle.cancel())
            release.countDown()
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
            while (!handle.isDone && System.nanoTime() < deadline) Thread.yield()
            assertTrue(observedCancellation.get())
            assertEquals(OsTaskState.CANCELLED, handle.state)
        } finally {
            release.countDown()
            dispatcher.close()
        }
    }

    @Test
    fun backgroundSaturationDoesNotConsumePlaybackControlCapacity() {
        val dispatcher = dispatcher()
        val release = CountDownLatch(1)
        try {
            val entered = CountDownLatch(1)
            val first = dispatcher.dispatch(OsTaskLane.BACKGROUND, OsTask { _ ->
                entered.countDown()
                release.await()
            })
            assertTrue(first is OsResult.Success)
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            assertTrue(dispatcher.dispatch(OsTaskLane.BACKGROUND, OsTask { _ -> }) is OsResult.Success)
            val saturated = dispatcher.dispatch(OsTaskLane.BACKGROUND, OsTask { _ -> })
            assertTrue(saturated is OsResult.Failure)
            assertEquals(
                OsError.ResourceLimit(ResourceLimitKind.PROCESSING_CAPACITY),
                (saturated as OsResult.Failure).error
            )

            val playback = dispatcher.dispatch(OsTaskLane.PLAYBACK_CONTROL, OsTask { _ -> })
            assertTrue(playback is OsResult.Success)
            release.countDown()
        } finally {
            release.countDown()
            dispatcher.close()
        }
    }

    @Test
    fun dispatcherRejectsNewWorkAfterClose() {
        val dispatcher = dispatcher()
        dispatcher.close()
        val result = dispatcher.dispatch(OsTaskLane.BACKGROUND, OsTask { _ -> })
        assertTrue(result is OsResult.Failure)
    }

    @Test
    fun constructorRejectsUnboundedOrInvalidQueueConfiguration() {
        assertTrue(runCatching {
            BoundedOsTaskDispatcher(backgroundQueueCapacity = 0)
        }.isFailure)
        assertTrue(runCatching {
            BoundedOsTaskDispatcher(cpuThreads = 0)
        }.isFailure)
    }
}
