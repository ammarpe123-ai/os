package com.path.player.studio.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptionStatePolicyTest {
    private fun paused() = TranscriptionUiState.Paused(
        mediaUri = "content://video/1",
        modelId = "vosk-en",
        phase = TranscriptionPhase.TRANSCRIBING,
        words = 42,
        detectedLanguageTag = "en"
    )

    @Test
    fun `service destruction keeps a paused job resumable`() {
        val state = TranscriptionStatePolicy.afterServiceDestroyed(paused())
        assertTrue(state is TranscriptionUiState.Paused)
        assertEquals("content://video/1", (state as TranscriptionUiState.Paused).mediaUri)
    }

    @Test
    fun `service destruction cancels a running job`() {
        val state = TranscriptionStatePolicy.afterServiceDestroyed(
            TranscriptionUiState.Running(
                mediaUri = "content://video/1",
                modelId = "vosk-en",
                progress = 0.4f,
                words = 10
            )
        )
        assertTrue(state is TranscriptionUiState.Cancelled)
        assertEquals("content://video/1", (state as TranscriptionUiState.Cancelled).mediaUri)
    }

    @Test
    fun `service destruction preserves terminal states`() {
        val completed = TranscriptionUiState.Completed(
            mediaUri = "content://video/1",
            modelId = "vosk-en",
            cueCount = 3,
            completedAtMs = 9L
        )
        assertEquals(completed, TranscriptionStatePolicy.afterServiceDestroyed(completed))
    }

    @Test
    fun `user cancel clears a paused job`() {
        val state = TranscriptionStatePolicy.afterUserCancel(paused())
        assertTrue(state is TranscriptionUiState.Cancelled)
        assertEquals("content://video/1", (state as TranscriptionUiState.Cancelled).mediaUri)
        assertEquals("رونویسی لغو شد.", state.message)
    }
}
