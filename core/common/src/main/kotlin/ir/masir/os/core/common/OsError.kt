package ir.masir.os.core.common

/**
 * Stable, platform-neutral failure categories.
 *
 * Values carried by an error must be safe identifiers or short validation
 * codes. Never store exception messages, stack traces, media paths, URIs,
 * filenames, transcript text, credentials or other private content here.
 */
sealed interface OsError {
    data class Validation(val reason: String) : OsError
    data class NotFound(val resource: String) : OsError
    data object PermissionDenied : OsError
    data class Unsupported(val capability: String) : OsError
    data object StorageUnavailable : OsError
    data object MediaCorrupt : OsError
    data object DecoderUnavailable : OsError
    data object IoFailure : OsError
    data object OperationTimeout : OsError
    data class ProviderUnavailable(val provider: String) : OsError
    data object ConsentRequired : OsError
    data class ResourceLimit(val resource: ResourceLimitKind) : OsError
    data object Internal : OsError
}

/** Stable machine-readable categories; presentation layers localize these codes. */
enum class OsErrorCode {
    VALIDATION,
    NOT_FOUND,
    PERMISSION_DENIED,
    UNSUPPORTED,
    STORAGE_UNAVAILABLE,
    MEDIA_CORRUPT,
    DECODER_UNAVAILABLE,
    IO_FAILURE,
    OPERATION_TIMEOUT,
    PROVIDER_UNAVAILABLE,
    CONSENT_REQUIRED,
    RESOURCE_LIMIT,
    INTERNAL,
}

enum class ResourceLimitKind {
    MEMORY,
    STORAGE,
    THERMAL,
    BATTERY,
    PROCESSING_CAPACITY,
}

/** Stable code suitable for analytics/diagnostics; never use raw exception text as a code. */
val OsError.code: OsErrorCode
    get() = when (this) {
        is OsError.Validation -> OsErrorCode.VALIDATION
        is OsError.NotFound -> OsErrorCode.NOT_FOUND
        OsError.PermissionDenied -> OsErrorCode.PERMISSION_DENIED
        is OsError.Unsupported -> OsErrorCode.UNSUPPORTED
        OsError.StorageUnavailable -> OsErrorCode.STORAGE_UNAVAILABLE
        OsError.MediaCorrupt -> OsErrorCode.MEDIA_CORRUPT
        OsError.DecoderUnavailable -> OsErrorCode.DECODER_UNAVAILABLE
        OsError.IoFailure -> OsErrorCode.IO_FAILURE
        OsError.OperationTimeout -> OsErrorCode.OPERATION_TIMEOUT
        is OsError.ProviderUnavailable -> OsErrorCode.PROVIDER_UNAVAILABLE
        OsError.ConsentRequired -> OsErrorCode.CONSENT_REQUIRED
        is OsError.ResourceLimit -> OsErrorCode.RESOURCE_LIMIT
        OsError.Internal -> OsErrorCode.INTERNAL
    }

/**
 * Retry is a policy hint, not an instruction to retry automatically.
 * Callers must still enforce bounded attempts, backoff and operation idempotency.
 */
val OsError.isRetryable: Boolean
    get() = when (this) {
        OsError.StorageUnavailable,
        OsError.IoFailure,
        OsError.OperationTimeout,
        is OsError.ProviderUnavailable -> true
        else -> false
    }
