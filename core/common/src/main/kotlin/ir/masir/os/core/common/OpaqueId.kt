package ir.masir.os.core.common

/**
 * Generic opaque identifier for operation/request correlation.
 * Domain entities should continue using their dedicated value classes.
 */
@JvmInline
value class OpaqueId(val value: String) {
    init {
        require(value.isNotBlank()) { "OpaqueId must not be blank" }
    }
}
