package ir.masir.os.core.playback

import ir.masir.os.core.common.OsError
import ir.masir.os.core.common.OsResult
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackContractTest {
    @Test
    fun seekRejectsNegativePosition() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            PlaybackCommand.SeekTo(-1)
        }
    }

    @Test
    fun playbackFailuresUseSharedResultContract() {
        val failure: OsResult<PlaybackSnapshot> = OsResult.Failure(OsError.PermissionDenied)
        assertEquals(OsError.PermissionDenied, (failure as OsResult.Failure).error)
    }
}
