package com.path.player.studio.asr

/**
 * Lifecycle transitions for the process-wide transcription state.
 *
 * A paused job is a resumable user state, not a cancelled one: when the service stops after
 * a pause, the state must stay [TranscriptionUiState.Paused] so the Studio panel can offer
 * resume. A running job that disappears without a pause is still reported as cancelled.
 */
internal object TranscriptionStatePolicy {
    fun afterServiceDestroyed(current: TranscriptionUiState): TranscriptionUiState =
        when (current) {
            is TranscriptionUiState.Running ->
                TranscriptionUiState.Cancelled(current.mediaUri, current.modelId)
            else -> current
        }

    fun afterUserCancel(current: TranscriptionUiState): TranscriptionUiState =
        when (current) {
            is TranscriptionUiState.Running ->
                TranscriptionUiState.Cancelled(current.mediaUri, current.modelId)
            is TranscriptionUiState.Paused ->
                TranscriptionUiState.Cancelled(
                    current.mediaUri,
                    current.modelId,
                    "رونویسی لغو شد."
                )
            else -> current
        }
}
