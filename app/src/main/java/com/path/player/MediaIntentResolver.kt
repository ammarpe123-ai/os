package com.path.player

/**
 * Pure resolution of externally supplied media. Android intents are reduced to
 * primitives here so the accepted-scheme rules can be unit-tested without an
 * Activity, and so VIEW/SEND never fall through to arbitrary text.
 */
internal data class MediaIntentPayload(
    val action: String?,
    val dataUri: String? = null,
    val streamUri: String? = null,
    val clipDataUri: String? = null,
    val text: String? = null
)

internal object MediaIntentResolver {
    const val ACTION_VIEW = "android.intent.action.VIEW"
    const val ACTION_SEND = "android.intent.action.SEND"
    const val ACTION_SEND_MULTIPLE = "android.intent.action.SEND_MULTIPLE"

    fun resolve(payload: MediaIntentPayload): String? {
        val candidate = when (payload.action) {
            ACTION_VIEW -> payload.dataUri ?: payload.clipDataUri
            ACTION_SEND, ACTION_SEND_MULTIPLE ->
                payload.streamUri ?: payload.clipDataUri ?: uriFromText(payload.text)
            else -> payload.dataUri
        } ?: return null
        val trimmed = candidate.trim()
        val scheme = MediaIntentUriPolicy.schemeOf(trimmed) ?: return null
        return trimmed.takeIf { MediaIntentUriPolicy.acceptsScheme(scheme) }
    }

    private fun uriFromText(text: String?): String? {
        val trimmed = text?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (!trimmed.contains("://") && !trimmed.startsWith("file:", ignoreCase = true)) return null
        return MediaIntentUriPolicy.schemeOf(trimmed)?.let { trimmed }
    }
}
