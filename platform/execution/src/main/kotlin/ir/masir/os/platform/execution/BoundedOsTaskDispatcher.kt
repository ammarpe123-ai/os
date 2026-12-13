package ir.masir.os.platform.execution

import ir.masir.os.core.common.OsCancellationToken
import ir.masir.os.core.common.OsError
import ir.masir.os.core.common.OsResult
import ir.masir.os.core.common.OsTask
import ir.masir.os.core.common.OsTaskDispatcher
import ir.masir.os.core.common.OsTaskHandle
import ir.masir.os.core.common.OsTaskLane
import ir.masir.os.core.common.OsTaskState
import ir.masir.os.core.common.ResourceLimitKind

import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private class MutableOsCancellationToken : OsCancellationToken {
    private val requested = AtomicBoolean(false)
    override val isCancellationRequested: Boolean
        get() = requested.get()

    fun requestCancellation(): Boolean = requested.compareAndSet(false, true)
}

/**
 * Bounded JVM implementation with isolated queues per work lane.
 * The application/service composition owner must call close() during teardown.
 */
class BoundedOsTaskDispatcher(
    playbackControlThreads: Int = 1,
    playbackControlQueueCapacity: Int = 16,
    interactiveIoThreads: Int = 2,
    interactiveIoQueueCapacity: Int = 32,
    cpuThreads: Int = (Runtime.getRuntime().availableProcessors() - 1).coerceAtLeast(1).coerceAtMost(2),
    cpuQueueCapacity: Int = 16,
    backgroundThreads: Int = 1,
    backgroundQueueCapacity: Int = 32
) : OsTaskDispatcher, AutoCloseable {

    private val executors: Map<OsTaskLane, ThreadPoolExecutor>

    init {
        require(playbackControlThreads > 0 && playbackControlQueueCapacity > 0)
        require(interactiveIoThreads > 0 && interactiveIoQueueCapacity > 0)
        require(cpuThreads > 0 && cpuQueueCapacity > 0)
        require(backgroundThreads > 0 && backgroundQueueCapacity > 0)

        executors = mapOf(
            OsTaskLane.PLAYBACK_CONTROL to executor("os-playback-control", playbackControlThreads, playbackControlQueueCapacity),
            OsTaskLane.INTERACTIVE_IO to executor("os-interactive-io", interactiveIoThreads, interactiveIoQueueCapacity),
            OsTaskLane.CPU_INTENSIVE to executor("os-cpu", cpuThreads, cpuQueueCapacity),
            OsTaskLane.BACKGROUND to executor("os-background", backgroundThreads, backgroundQueueCapacity)
        )
    }

    override fun dispatch(lane: OsTaskLane, task: OsTask): OsResult<OsTaskHandle> {
        val executor = executors.getValue(lane)
        val handle = BoundedTaskHandle(task)
        handle.attach(executor)
        return try {
            executor.execute(handle)
            OsResult.Success(handle)
        } catch (_: RejectedExecutionException) {
            handle.rejectBeforeStart()
            OsResult.Failure(OsError.ResourceLimit(ResourceLimitKind.PROCESSING_CAPACITY))
        }
    }

    /** Stops accepting new work; already accepted tasks are allowed to finish. */
    override fun close() {
        executors.values.forEach { it.shutdown() }
    }

    private fun executor(name: String, threads: Int, queueCapacity: Int): ThreadPoolExecutor =
        ThreadPoolExecutor(
            threads,
            threads,
            0L,
            TimeUnit.MILLISECONDS,
            ArrayBlockingQueue(queueCapacity),
            NamedDaemonThreadFactory(name),
            ThreadPoolExecutor.AbortPolicy()
        )

    private class NamedDaemonThreadFactory(private val prefix: String) : ThreadFactory {
        private var nextId = 0

        @Synchronized
        override fun newThread(runnable: Runnable): Thread =
            Thread(runnable, "$prefix-${++nextId}").apply { isDaemon = true }
    }

    private class BoundedTaskHandle(private val task: OsTask) : Runnable, OsTaskHandle {
        private val token = MutableOsCancellationToken()
        private val stateRef = AtomicReference(OsTaskState.QUEUED)
        @Volatile private var owner: ThreadPoolExecutor? = null

        fun attach(executor: ThreadPoolExecutor) {
            owner = executor
        }

        override val state: OsTaskState
            get() = stateRef.get()

        override val isDone: Boolean
            get() = when (stateRef.get()) {
                OsTaskState.SUCCEEDED, OsTaskState.FAILED, OsTaskState.CANCELLED -> true
                OsTaskState.QUEUED,
                OsTaskState.RUNNING,
                OsTaskState.CANCELLATION_REQUESTED -> false
            }

        override fun cancel(): Boolean {
            while (true) {
                when (val current = stateRef.get()) {
                    OsTaskState.QUEUED -> if (stateRef.compareAndSet(current, OsTaskState.CANCELLED)) {
                        token.requestCancellation()
                        owner?.remove(this)
                        return true
                    }
                    OsTaskState.RUNNING -> if (stateRef.compareAndSet(current, OsTaskState.CANCELLATION_REQUESTED)) {
                        token.requestCancellation()
                        return true
                    }
                    OsTaskState.CANCELLATION_REQUESTED,
                    OsTaskState.SUCCEEDED,
                    OsTaskState.FAILED,
                    OsTaskState.CANCELLED -> return false
                }
            }
        }

        override fun run() {
            if (!stateRef.compareAndSet(OsTaskState.QUEUED, OsTaskState.RUNNING)) return
            try {
                task.run(token)
                if (!stateRef.compareAndSet(OsTaskState.RUNNING, OsTaskState.SUCCEEDED)) {
                    stateRef.compareAndSet(OsTaskState.CANCELLATION_REQUESTED, OsTaskState.CANCELLED)
                }
            } catch (failure: Throwable) {
                // Preserve programmer failures for the executor's uncaught-error policy.
                stateRef.set(OsTaskState.FAILED)
                throw failure
            }
        }

        fun rejectBeforeStart() {
            stateRef.compareAndSet(OsTaskState.QUEUED, OsTaskState.CANCELLED)
        }
    }
}
