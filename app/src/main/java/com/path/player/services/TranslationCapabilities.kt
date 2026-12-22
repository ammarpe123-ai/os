package com.path.player.services

/**
 * Honest, provider-neutral description of what a translation provider can actually do.
 *
 * The UI reads this instead of assuming ML Kit behaviour, so a future local neural provider
 * can be shown as "model not installed" or "unsupported pair" without pretending to translate.
 * [modelDownloadBytes] stays null when the real artifact size is controlled by an SDK and is
 * not known exactly; callers must not invent a number.
 */
data class TranslationCapabilities(
    val providerId: String,
    val displayName: String,
    /** True when translation runs on the device after the one-time model download. */
    val offlineAfterDownload: Boolean,
    /** True when the first use of a pair needs a network model download. */
    val requiresNetworkForFirstUse: Boolean,
    /** True when every translation call leaves the device. */
    val requiresNetworkAlways: Boolean,
    /** Number of source cues the provider can see at once. 1 means cue-by-cue only. */
    val contextWindowCues: Int,
    /** The provider can verify/repair user glossary terms, but never forces the model to choose one. */
    val supportsGlossaryVerification: Boolean,
    /** Exact artifact size when the project ships it; null when an SDK owns the download. */
    val modelDownloadBytes: Long?,
    val notes: String
) {
    init {
        require(providerId.isNotBlank()) { "Translation provider id cannot be blank." }
        require(displayName.isNotBlank()) { "Translation provider name cannot be blank." }
        require(contextWindowCues >= 1) { "A provider must see at least one cue." }
        require(!(offlineAfterDownload && requiresNetworkAlways)) {
            "A provider cannot be offline-capable and network-only at the same time."
        }
    }

    val worksOffline: Boolean get() = offlineAfterDownload && !requiresNetworkAlways

    companion object {
        /** Conservative descriptor for a test or placeholder provider that translates one cue at a time. */
        fun singleCue(
            providerId: String,
            displayName: String = providerId,
            requiresNetworkAlways: Boolean = false
        ): TranslationCapabilities = TranslationCapabilities(
            providerId = providerId,
            displayName = displayName,
            offlineAfterDownload = false,
            requiresNetworkForFirstUse = false,
            requiresNetworkAlways = requiresNetworkAlways,
            contextWindowCues = 1,
            supportsGlossaryVerification = true,
            modelDownloadBytes = null,
            notes = ""
        )
    }
}

/** Availability of a concrete source→target pair for a provider, without guessing. */
enum class TranslationProviderAvailability {
    READY,
    MODEL_NOT_DOWNLOADED,
    PAIR_UNSUPPORTED,
    UNAVAILABLE
}

data class TranslationProviderStatus(
    val providerId: String,
    val sourceLanguageTag: String,
    val targetLanguageTag: String,
    val availability: TranslationProviderAvailability,
    val message: String
) {
    val canTranslate: Boolean get() = availability == TranslationProviderAvailability.READY ||
        availability == TranslationProviderAvailability.MODEL_NOT_DOWNLOADED
}
