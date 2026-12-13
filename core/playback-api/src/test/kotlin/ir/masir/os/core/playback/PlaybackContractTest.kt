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
    fun playbackSpeedMustBeFiniteAndPositive() {
        assertEquals(1.5f, PlaybackCommand.SetPlaybackSpeed(1.5f).speed)
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            PlaybackCommand.SetPlaybackSpeed(0f)
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            PlaybackCommand.SetPlaybackSpeed(-1f)
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            PlaybackCommand.SetPlaybackSpeed(Float.NaN)
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            PlaybackCommand.SetPlaybackSpeed(Float.POSITIVE_INFINITY)
        }
    }

    @Test
    fun playbackFailuresUseSharedResultContract() {
        val failure: OsResult<PlaybackSnapshot> = OsResult.Failure(OsError.PermissionDenied)
        assertEquals(OsError.PermissionDenied, (failure as OsResult.Failure).error)
    }
}
