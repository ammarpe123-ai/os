package ir.masir.os.core.common

/**
 * Work categories are scheduling hints, not Android thread names or priorities.
 * Implementations own the actual pools and must document their mapping.
 */
enum class OsTaskLane {
    PLAYBACK_CONTROL,
    INTERACTIVE_IO,
    CPU_INTENSIVE,
    BACKGROUND
}

/** Cooperative cancellation signal visible to a running task. */
interface OsCancellationToken {
    val isCancellationRequested: Boolean
}

enum class OsTaskState {
    QUEUED,
    RUNNING,
    CANCELLATION_REQUESTED,
    SUCCEEDED,
    FAILED,
    CANCELLED
}

/** A unit of work. Implementations must not execute it on the dispatch caller. */
fun interface OsTask {
    fun run(cancellationToken: OsCancellationToken)
}

/** Handle for cooperative cancellation and completion observation. */
interface OsTaskHandle {
    /** Requests cancellation; it does not guarantee interruption of running code. */
    fun cancel(): Boolean

    /** True after the task has completed or has been cancelled before starting. */
    val isDone: Boolean

    /** Current lifecycle state; FAILED tasks remain observable to their owner. */
    val state: OsTaskState
}

/**
 * Platform-neutral asynchronous execution port.
 *
 * dispatch() must return promptly and must never run the task inline.
 * A saturated/rejecting bounded queue should return
 * Failure(ResourceLimit(PROCESSING_CAPACITY)); callers must not block waiting
 * for queue capacity. Playback-control work must be short and bounded.
 */
fun interface OsTaskDispatcher {
    fun dispatch(lane: OsTaskLane, task: OsTask): OsResult<OsTaskHandle>
}
