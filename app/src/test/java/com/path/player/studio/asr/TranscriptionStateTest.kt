package com.path.player.studio.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class TranscriptionStateTest {

    @Test
    fun `a retry with the same cue count still gets a distinct attach key`() {
        val first = TranscriptionUiState.Completed(
            mediaUri = "content://video/1",
            modelId = "vosk-small-fa-0.42",
            cueCount = 42,
            attachmentPath = "/subtitles/1.srt",
            completedAtMs = 1_000L
        )
        val retry = first.copy(completedAtMs = 2_000L)

        assertNotEquals(
            transcriptionCompletionKey(first),
            transcriptionCompletionKey(retry)
        )
    }

    @Test
    fun `completion key includes media, count, path and run time`() {
        val state = TranscriptionUiState.Completed(
            mediaUri = "content://video/1",
            modelId = "vosk-small-fa-0.42",
            cueCount = 42,
            attachmentPath = "/subtitles/1.srt",
            completedAtMs = 1_000L
        )
        assertEquals(
            "content://video/1|42|/subtitles/1.srt|1000",
            transcriptionCompletionKey(state)
        )
    }
}
