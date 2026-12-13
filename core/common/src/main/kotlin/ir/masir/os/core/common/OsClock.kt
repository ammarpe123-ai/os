package ir.masir.os.core.common

/**
 * Injectable wall-clock boundary. Values are Unix epoch milliseconds (UTC).
 *
 * Use only for calendar timestamps and persisted event times. Wall time can
 * jump when the user or network changes the device clock; never measure
 * durations, timeouts, retry delays or performance with this interface.
 */
fun interface OsClock {
    fun nowEpochMillis(): Long
}

/** Production wall clock; tests should inject a deterministic fake. */
object SystemOsClock : OsClock {
    override fun nowEpochMillis(): Long = System.currentTimeMillis()
}

/**
 * Monotonic time source for elapsed durations and deadlines.
 *
 * The origin is arbitrary and values must never be persisted or shown as dates.
 * Implementations must provide the same monotonic semantics as System.nanoTime.
 */
fun interface OsMonotonicClock {
    fun nowNanos(): Long
}

/** Production monotonic clock. */
object SystemOsMonotonicClock : OsMonotonicClock {
    override fun nowNanos(): Long = System.nanoTime()
}

/**
 * A monotonic deadline. It is valid only with the clock used to create it.
 * Durations are bounded to the positive Long nanosecond range.
 */
class OsDeadline private constructor(
    private val deadlineNanos: Long
) {
    fun isExpired(clock: OsMonotonicClock): Boolean =
        clock.nowNanos() - deadlineNanos >= 0L

    fun remainingNanos(clock: OsMonotonicClock): Long {
        val remaining = deadlineNanos - clock.nowNanos()
        return if (remaining <= 0L) 0L else remaining
    }

    companion object {
        fun afterMillis(clock: OsMonotonicClock, timeoutMillis: Long): OsDeadline {
            require(timeoutMillis > 0L) { "Timeout must be positive" }
            require(timeoutMillis <= Long.MAX_VALUE / NANOS_PER_MILLI) {
                "Timeout is too large"
            }
            val timeoutNanos = timeoutMillis * NANOS_PER_MILLI
            return OsDeadline(clock.nowNanos() + timeoutNanos)
        }

        private const val NANOS_PER_MILLI = 1_000_000L
    }
}

/**
 * Measures elapsed monotonic time. The start value must come from the same
 * monotonic clock instance used for subsequent measurements.
 */
class OsElapsedTimer private constructor(
    private val startedAtNanos: Long
) {
    fun elapsedNanos(clock: OsMonotonicClock): Long {
        val elapsed = clock.nowNanos() - startedAtNanos
        check(elapsed >= 0L) { "Monotonic clock moved backwards or interval overflowed" }
        return elapsed
    }

    companion object {
        fun start(clock: OsMonotonicClock): OsElapsedTimer =
            OsElapsedTimer(clock.nowNanos())
    }
}
