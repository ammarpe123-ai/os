package ir.masir.os.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OsErrorTest {
    @Test
    fun permissionFailureIsRepresentableWithoutPlatformTypes() {
        val error: OsError = OsError.PermissionDenied
        assertTrue(error is OsError.PermissionDenied)
        assertEquals(OsErrorCode.PERMISSION_DENIED, error.code)
    }

    @Test
    fun everyErrorSubtypeMapsToOneStableCode() {
        val cases = listOf(
            OsError.Validation("invalid-query") to OsErrorCode.VALIDATION,
            OsError.NotFound("video") to OsErrorCode.NOT_FOUND,
            OsError.PermissionDenied to OsErrorCode.PERMISSION_DENIED,
            OsError.Unsupported("codec") to OsErrorCode.UNSUPPORTED,
            OsError.StorageUnavailable to OsErrorCode.STORAGE_UNAVAILABLE,
            OsError.MediaCorrupt to OsErrorCode.MEDIA_CORRUPT,
            OsError.DecoderUnavailable to OsErrorCode.DECODER_UNAVAILABLE,
            OsError.IoFailure to OsErrorCode.IO_FAILURE,
            OsError.OperationTimeout to OsErrorCode.OPERATION_TIMEOUT,
            OsError.ProviderUnavailable("local-asr") to OsErrorCode.PROVIDER_UNAVAILABLE,
            OsError.ConsentRequired to OsErrorCode.CONSENT_REQUIRED,
            OsError.ResourceLimit(ResourceLimitKind.THERMAL) to OsErrorCode.RESOURCE_LIMIT,
            OsError.Internal to OsErrorCode.INTERNAL,
        )

        cases.forEach { (error, expectedCode) ->
            assertEquals(expectedCode, error.code)
        }
        assertEquals(OsErrorCode.values().toSet(), cases.map { it.second }.toSet())
    }

    @Test
    fun onlyPotentiallyTransientFailuresAreMarkedRetryable() {
        assertTrue(OsError.StorageUnavailable.isRetryable)
        assertTrue(OsError.IoFailure.isRetryable)
        assertTrue(OsError.OperationTimeout.isRetryable)
        assertTrue(OsError.ProviderUnavailable("cloud-asr").isRetryable)

        assertFalse(OsError.PermissionDenied.isRetryable)
        assertFalse(OsError.MediaCorrupt.isRetryable)
        assertFalse(OsError.ConsentRequired.isRetryable)
        assertFalse(OsError.Validation("invalid-query").isRetryable)
        assertFalse(OsError.Unsupported("codec").isRetryable)
        assertFalse(OsError.ResourceLimit(ResourceLimitKind.MEMORY).isRetryable)
    }

    @Test
    fun resourceLimitKindsAreExplicit() {
        assertEquals(
            ResourceLimitKind.MEMORY,
            OsError.ResourceLimit(ResourceLimitKind.MEMORY).resource
        )
    }
}
