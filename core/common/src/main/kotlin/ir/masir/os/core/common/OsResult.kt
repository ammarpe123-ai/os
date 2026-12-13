package ir.masir.os.core.common

/** Explicit success/failure boundary for expected domain and platform operations. */
sealed interface OsResult<out T> {
    data class Success<T>(val value: T) : OsResult<T>
    data class Failure(val error: OsError) : OsResult<Nothing>
}

inline fun <T, R> OsResult<T>.map(transform: (T) -> R): OsResult<R> = when (this) {
    is OsResult.Success -> OsResult.Success(transform(value))
    is OsResult.Failure -> this
}

inline fun <T, R> OsResult<T>.flatMap(transform: (T) -> OsResult<R>): OsResult<R> = when (this) {
    is OsResult.Success -> transform(value)
    is OsResult.Failure -> this
}
