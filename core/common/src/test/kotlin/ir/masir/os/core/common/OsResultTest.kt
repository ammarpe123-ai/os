package ir.masir.os.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class OsResultTest {
    @Test fun mapTransformsSuccess() {
        assertEquals(OsResult.Success(6), OsResult.Success(3).map { it * 2 })
    }

    @Test fun mapPreservesFailure() {
        val failure = OsResult.Failure(OsError.PermissionDenied)
        assertEquals(failure, failure.map { it.toString() })
    }

    @Test fun flatMapChainsSuccess() {
        assertEquals(OsResult.Success("ok"), OsResult.Success(1).flatMap { OsResult.Success("ok") })
    }
}
