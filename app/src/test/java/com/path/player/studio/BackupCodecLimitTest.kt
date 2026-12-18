package com.path.player.studio

import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupCodecLimitTest {

    @Test
    fun `oversized transcript payload is rejected by preflight`() {
        val hugeCue = "x".repeat(BackupCodec.MAX_SERIALIZED_CHARACTERS + 1)
        val backup = OsBackup(
            createdAtMs = 1L,
            appVersion = "4.1.0",
            transcripts = listOf(
                BackupTranscript(
                    mediaUri = "content://video/1",
                    languageTag = "fa",
                    source = TranscriptSource.IMPORTED,
                    updatedAtMs = 1L,
                    cues = listOf(TranscriptCue(0L, 1L, hugeCue))
                )
            )
        )

        try {
            BackupCodec.encode(backup)
            fail("Expected the preflight size guard to reject the payload")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("حجم"))
        }
    }

    @Test
    fun `more than five hundred transcripts survive a round trip`() {
        val transcripts = (0 until 600).map { index ->
            BackupTranscript(
                mediaUri = "content://video/$index",
                languageTag = "fa",
                source = TranscriptSource.IMPORTED,
                updatedAtMs = index.toLong(),
                cues = listOf(TranscriptCue(0L, 1_000L, "زیرنویس $index"))
            )
        }

        val decoded = BackupCodec.decode(
            BackupCodec.encode(
                OsBackup(createdAtMs = 1L, appVersion = "4.1.0", transcripts = transcripts)
            )
        )

        assertTrue(decoded.transcripts.size == 600)
    }

    @Test
    fun `decode rejects payloads over the serialized limit`() {
        val oversized = "x".repeat(BackupCodec.MAX_SERIALIZED_CHARACTERS + 1)

        try {
            BackupCodec.decode(oversized)
            fail("Expected decode to reject an oversized payload")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("بزرگ"))
        }
    }
}
