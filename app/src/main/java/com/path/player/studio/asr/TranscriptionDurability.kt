package com.path.player.studio.asr

/**
 * Ordering rule for the post-ASR handoff.
 *
 * The resumable checkpoint may be discarded only after the source transcript has been durably
 * saved. Clearing it first would lose the recognized words if the save fails, forcing a full
 * re-run instead of a cheap resume. [saveTranscriptThenClearCheckpoint] enforces that order so the
 * checkpoint survives a failed save.
 */
object TranscriptionDurability {
    suspend fun saveTranscriptThenClearCheckpoint(
        saveTranscript: suspend () -> Unit,
        clearCheckpoint: () -> Unit
    ) {
        saveTranscript()
        clearCheckpoint()
    }
}
