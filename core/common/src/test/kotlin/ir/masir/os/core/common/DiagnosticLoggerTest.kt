package ir.masir.os.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticLoggerTest {
    private fun event(
        code: DiagnosticEventCode = DiagnosticEventCode.OPERATION_FAILED,
        attributes: List<DiagnosticAttribute> = emptyList()
    ) = DiagnosticEvent(
        code = code,
        severity = DiagnosticSeverity.WARNING,
        component = DiagnosticComponent.PLAYBACK,
        occurredAtEpochMillis = 1234L,
        operationId = OpaqueId("operation-1"),
        attributes = attributes
    )

    @Test fun noOpLoggerAcceptsEvents() {
        NoOpDiagnosticLogger.log(event())
    }

    @Test fun inMemoryLoggerRemainsBoundedAndKeepsNewestEvents() {
        val logger = InMemoryDiagnosticLogger(capacity = 2)
        val first = event(DiagnosticEventCode.OPERATION_STARTED)
        val second = event(DiagnosticEventCode.OPERATION_COMPLETED)
        val third = event(DiagnosticEventCode.OPERATION_FAILED)

        logger.log(first)
        logger.log(second)
        logger.log(third)

        assertEquals(listOf(second, third), logger.snapshot())
    }

    @Test fun eventDefensivelyCopiesInputAttributes() {
        val mutable = mutableListOf(
            DiagnosticAttribute(DiagnosticAttributeKey.ITEM_COUNT, DiagnosticAttributeValue.Number(2))
        )
        val diagnostic = event(attributes = mutable)
        mutable.clear()

        assertEquals(1, diagnostic.attributes.size)
    }

    @Test fun eventRejectsDuplicateKeysAndExcessiveAttributes() {
        val duplicate = listOf(
            DiagnosticAttribute(DiagnosticAttributeKey.ITEM_COUNT, DiagnosticAttributeValue.Number(1)),
            DiagnosticAttribute(DiagnosticAttributeKey.ITEM_COUNT, DiagnosticAttributeValue.Number(2))
        )
        val excessive = DiagnosticEvent.MAX_ATTRIBUTES + 1

        assertTrue(runCatching { event(attributes = duplicate) }.isFailure)
        assertTrue(runCatching {
            event(attributes = (1..excessive).map {
                DiagnosticAttribute(
                    DiagnosticAttributeKey.entries[it - 1],
                    DiagnosticAttributeValue.Number(it.toLong())
                )
            })
        }.isFailure)
    }

    @Test fun structuredAttributesUseStableErrorCodesRatherThanMessages() {
        val attribute = DiagnosticAttribute(
            DiagnosticAttributeKey.ERROR_CODE,
            DiagnosticAttributeValue.ErrorCode(OsError.PermissionDenied.code)
        )

        assertEquals(
            DiagnosticAttributeValue.ErrorCode(OsErrorCode.PERMISSION_DENIED),
            attribute.value
        )
        assertFalse(attribute.value is DiagnosticAttributeValue.Flag)
    }

    @Test fun loggerSnapshotIsDetachedAndClearEmptiesBuffer() {
        val logger = InMemoryDiagnosticLogger()
        logger.log(event())
        val snapshot = logger.snapshot()

        logger.clear()

        assertEquals(1, snapshot.size)
        assertTrue(logger.snapshot().isEmpty())
    }
}
