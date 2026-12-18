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
    val text: String? = null,
    /** All EXTRA_STREAM entries for ACTION_SEND_MULTIPLE, in sender order. */
    val streamUris: List<String> = emptyList()
)

internal object MediaIntentResolver {
    const val ACTION_VIEW = "android.intent.action.VIEW"
    const val ACTION_SEND = "android.intent.action.SEND"
    const val ACTION_SEND_MULTIPLE = "android.intent.action.SEND_MULTIPLE"

    fun resolve(payload: MediaIntentPayload): String? = resolveAll(payload).firstOrNull()

    /**
     * Resolves every playable URI an intent supplies, preserving sender order and dropping
     * blanks, unsupported schemes, and exact duplicates. A malformed entry never discards the
     * valid entries around it.
     */
    fun resolveAll(payload: MediaIntentPayload): List<String> {
        val candidates = when (payload.action) {
            ACTION_VIEW -> listOfNotNull(payload.dataUri, payload.clipDataUri)
            ACTION_SEND, ACTION_SEND_MULTIPLE ->
                payload.streamUris + listOfNotNull(
                    payload.streamUri,
                    payload.clipDataUri,
                    uriFromText(payload.text)
                )
            else -> listOfNotNull(payload.dataUri)
        }
        val seen = HashSet<String>(candidates.size)
        return candidates.mapNotNull { candidate ->
            val trimmed = candidate.trim()
            if (trimmed.isEmpty()) return@mapNotNull null
            val scheme = MediaIntentUriPolicy.schemeOf(trimmed) ?: return@mapNotNull null
            if (!MediaIntentUriPolicy.acceptsScheme(scheme)) return@mapNotNull null
            trimmed.takeIf { seen.add(it) }
        }
    }

    private fun uriFromText(text: String?): String? {
        val trimmed = text?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (!trimmed.contains("://") && !trimmed.startsWith("file:", ignoreCase = true)) return null
        return MediaIntentUriPolicy.schemeOf(trimmed)?.let { trimmed }
    }
}
