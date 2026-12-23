package com.path.player.services

/**
 * Resolves how many adjacent cues a translation job may send to a provider.
 *
 * The provider is the source of truth: a provider that reports `contextWindowCues = 1`
 * (ML Kit and the OS server today) is always translated cue by cue, even if the UI asks
 * for more. A future provider that reports a wider window may receive up to
 * [SubtitleTranslationEngine.MAX_CONTEXT_CUES] adjacent cues.
 */
object TranslationContextPolicy {
    val MAX_CONTEXT_CUES: Int get() = SubtitleTranslationEngine.MAX_CONTEXT_CUES

    /** Selectable window sizes for a provider, in ascending order. */
    fun supportedWindowSizes(capabilities: TranslationCapabilities): List<Int> =
        (1..maximumWindow(capabilities)).toList()

    /** True only when the provider itself reports a window wider than one cue. */
    fun supportsContext(capabilities: TranslationCapabilities): Boolean =
        maximumWindow(capabilities) > 1

    /**
     * Clamps a requested window to what the provider actually supports.
     *
     * A null [requested] keeps the provider default. Zero or negative becomes 1, and values
     * above the provider's window are clamped, so a malformed request can never exceed what
     * the provider actually supports.
     */
    fun resolve(requested: Int?, capabilities: TranslationCapabilities): Int {
        val maximum = maximumWindow(capabilities)
        val candidate = requested ?: capabilities.contextWindowCues
        return candidate.coerceIn(1, maximum)
    }

    private fun maximumWindow(capabilities: TranslationCapabilities): Int =
        capabilities.contextWindowCues.coerceIn(1, MAX_CONTEXT_CUES)
}
