package com.path.player.studio

/**
 * Phases of an app-managed model install. Kept as a pure state machine so the UI can
 * render truthful progress and the transitions can be unit-tested without Android.
 */
enum class ModelInstallPhase {
    IDLE,
    PREPARING,
    DOWNLOADING,
    VERIFYING,
    EXTRACTING,
    INSTALLED,
    FAILED,
    CANCELLED
}

data class ModelInstallState(
    val modelId: String,
    val phase: ModelInstallPhase,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long? = null,
    val extractedBytes: Long = 0L,
    val extractedTotalBytes: Long? = null,
    val error: String? = null,
    /** Bytes kept on disk for a later resume after cancel or a network failure. */
    val partialBytes: Long = 0L
) {
    init {
        require(modelId.isNotBlank()) { "Install state needs a model id." }
        require(downloadedBytes >= 0L && extractedBytes >= 0L && partialBytes >= 0L)
    }

    val fraction: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let {
            (downloadedBytes.toFloat() / it.toFloat()).coerceIn(0f, 1f)
        }

    val isTerminal: Boolean
        get() = phase == ModelInstallPhase.INSTALLED ||
            phase == ModelInstallPhase.FAILED ||
            phase == ModelInstallPhase.CANCELLED

    val isBusy: Boolean
        get() = phase == ModelInstallPhase.PREPARING ||
            phase == ModelInstallPhase.DOWNLOADING ||
            phase == ModelInstallPhase.VERIFYING ||
            phase == ModelInstallPhase.EXTRACTING

    fun withPhase(phase: ModelInstallPhase, error: String? = null): ModelInstallState {
        ModelInstallStateMachine.requireTransition(this.phase, phase)
        return copy(phase = phase, error = error)
    }
}

object ModelInstallStateMachine {
    private val allowed: Map<ModelInstallPhase, Set<ModelInstallPhase>> = mapOf(
        ModelInstallPhase.IDLE to setOf(ModelInstallPhase.PREPARING),
        ModelInstallPhase.PREPARING to setOf(
            ModelInstallPhase.DOWNLOADING,
            ModelInstallPhase.VERIFYING,
            ModelInstallPhase.FAILED,
            ModelInstallPhase.CANCELLED
        ),
        ModelInstallPhase.DOWNLOADING to setOf(
            ModelInstallPhase.VERIFYING,
            ModelInstallPhase.FAILED,
            ModelInstallPhase.CANCELLED
        ),
        ModelInstallPhase.VERIFYING to setOf(
            ModelInstallPhase.EXTRACTING,
            ModelInstallPhase.FAILED,
            ModelInstallPhase.CANCELLED
        ),
        ModelInstallPhase.EXTRACTING to setOf(
            ModelInstallPhase.INSTALLED,
            ModelInstallPhase.FAILED,
            ModelInstallPhase.CANCELLED
        ),
        ModelInstallPhase.INSTALLED to setOf(ModelInstallPhase.IDLE),
        ModelInstallPhase.FAILED to setOf(ModelInstallPhase.PREPARING, ModelInstallPhase.IDLE),
        ModelInstallPhase.CANCELLED to setOf(ModelInstallPhase.PREPARING, ModelInstallPhase.IDLE)
    )

    fun canTransition(from: ModelInstallPhase, to: ModelInstallPhase): Boolean =
        from == to || allowed[from]?.contains(to) == true

    fun requireTransition(from: ModelInstallPhase, to: ModelInstallPhase) {
        require(canTransition(from, to)) { "Illegal model install transition: $from -> $to" }
    }
}

/** Decision for a partial download. Resume is only chosen when it is safe. */
sealed interface DownloadResumePlan {
    data object FreshStart : DownloadResumePlan
    data object AlreadyComplete : DownloadResumePlan
    data class Resume(val offsetBytes: Long) : DownloadResumePlan
}

object ModelDownloadResumePolicy {
    /**
     * Resume is offered only when the server advertises byte ranges and the partial file
     * is smaller than the expected total. A larger-than-expected file is treated as
     * corrupt and restarted. The archive is always re-validated after download, so a bad
     * resume cannot be activated.
     */
    fun plan(
        partialBytes: Long,
        expectedBytes: Long?,
        serverSupportsRange: Boolean
    ): DownloadResumePlan {
        require(partialBytes >= 0L) { "Partial size cannot be negative." }
        if (partialBytes == 0L) return DownloadResumePlan.FreshStart
        if (expectedBytes != null) {
            if (partialBytes == expectedBytes) return DownloadResumePlan.AlreadyComplete
            if (partialBytes > expectedBytes) return DownloadResumePlan.FreshStart
        }
        if (!serverSupportsRange) return DownloadResumePlan.FreshStart
        return DownloadResumePlan.Resume(partialBytes)
    }
}
