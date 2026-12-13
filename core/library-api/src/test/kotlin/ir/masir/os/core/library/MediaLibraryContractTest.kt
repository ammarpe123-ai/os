package ir.masir.os.core.library

import ir.masir.os.core.common.OpaqueId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MediaLibraryContractTest {
    @Test
    fun scanSnapshotRetainsOperationIdentity() {
        val id = OpaqueId("scan-1")
        val snapshot = ScanSnapshot(id, ScanStatus.RUNNING, 3, 0)
        assertEquals(id, snapshot.operationId)
        assertEquals(3, snapshot.discoveredCount)
    }

    @Test
    fun idleSnapshotMayHaveNoOperationIdentity() {
        val snapshot = ScanSnapshot(null, ScanStatus.IDLE, 0, 0)
        assertEquals(ScanStatus.IDLE, snapshot.status)
    }

    @Test
    fun nonIdleSnapshotRequiresOperationIdentity() {
        assertThrows(IllegalArgumentException::class.java) {
            ScanSnapshot(null, ScanStatus.RUNNING, 0, 0)
        }
    }

    @Test
    fun scanSnapshotRejectsNegativeCounters() {
        assertThrows(IllegalArgumentException::class.java) {
            ScanSnapshot(OpaqueId("scan-2"), ScanStatus.RUNNING, -1, 0)
        }
    }
}
