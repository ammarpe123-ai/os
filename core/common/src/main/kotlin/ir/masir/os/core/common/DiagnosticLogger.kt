package ir.masir.os.core.common

/**
 * Privacy-safe diagnostic contract.
 *
 * Implementations must be best-effort, non-blocking and non-throwing. They must
 * never persist event payloads beyond their documented retention policy.
 */
fun interface DiagnosticLogger {
    fun log(event: DiagnosticEvent)
}

/** Explicit no-op implementation for builds/compositions without diagnostics. */
object NoOpDiagnosticLogger : DiagnosticLogger {
    override fun log(event: DiagnosticEvent) = Unit
}

enum class DiagnosticSeverity { DEBUG, INFO, WARNING, ERROR }

enum class DiagnosticComponent {
    APP, PLAYBACK, MEDIA_LIBRARY, SCANNER, SUBTITLE, AI, AUDIO, STORAGE
}

/** Stable event identifiers; do not encode user/content data in these values. */
enum class DiagnosticEventCode {
    OPERATION_STARTED,
    OPERATION_COMPLETED,
    OPERATION_FAILED,
    PERMISSION_STATE_CHANGED,
    RESOURCE_LIMIT_REACHED,
    CAPABILITY_FALLBACK,
    MEDIA_SCAN_ISSUE,
    SUBTITLE_STAGE_FAILED,
    AI_STAGE_FAILED,
    PLAYBACK_DECODER_FALLBACK
}

/** Keys are an allowlist. Do not add keys that can carry user or media content. */
enum class DiagnosticAttributeKey {
    ERROR_CODE,
    ITEM_COUNT,
    DURATION_MILLIS,
    RETRYABLE,
    STAGE_CODE,
    CAPABILITY_CODE,
    RESOURCE_KIND
}

/** Values are deliberately structured; free-form strings are not accepted. */
sealed interface DiagnosticAttributeValue {
    data class Number(val value: Long) : DiagnosticAttributeValue {
        init { require(value >= 0L) { "Diagnostic numbers must be non-negative" } }
    }
    data class Flag(val value: Boolean) : DiagnosticAttributeValue
    data class ErrorCode(val value: OsErrorCode) : DiagnosticAttributeValue
    data class ResourceKind(val value: ResourceLimitKind) : DiagnosticAttributeValue
}

data class DiagnosticAttribute(
    val key: DiagnosticAttributeKey,
    val value: DiagnosticAttributeValue
)

/**
 * Immutable event envelope. It intentionally has no message, path, URI,
 * filename, exception, stack-trace, transcript or arbitrary string field.
 */
class DiagnosticEvent(
    val code: DiagnosticEventCode,
    val severity: DiagnosticSeverity,
    val component: DiagnosticComponent,
    val occurredAtEpochMillis: Long,
    val operationId: OpaqueId? = null,
    attributes: List<DiagnosticAttribute> = emptyList()
) {
    private val storedAttributes = attributes.toList()
    val attributes: List<DiagnosticAttribute>
        get() = storedAttributes.toList()

    init {
        require(occurredAtEpochMillis >= 0L) { "Timestamp must be non-negative" }
        require(storedAttributes.size <= MAX_ATTRIBUTES) { "Too many diagnostic attributes" }
        require(storedAttributes.map { it.key }.distinct().size == storedAttributes.size) {
            "Diagnostic attribute keys must be unique"
        }
    }

    companion object {
        const val MAX_ATTRIBUTES: Int = 6
    }
}

/**
 * Bounded, process-local implementation for tests and development diagnostics.
 * It is not persistent telemetry and must not be used as a crash-reporting store.
 */
class InMemoryDiagnosticLogger(private val capacity: Int = 128) : DiagnosticLogger {
    private val lock = Any()
    private val events = ArrayDeque<DiagnosticEvent>()

    init {
        require(capacity > 0) { "Capacity must be positive" }
    }

    override fun log(event: DiagnosticEvent) {
        synchronized(lock) {
            if (events.size == capacity) events.removeFirst()
            events.addLast(event)
        }
    }

    fun snapshot(): List<DiagnosticEvent> = synchronized(lock) { events.toList() }
    fun clear() = synchronized(lock) { events.clear() }
}
