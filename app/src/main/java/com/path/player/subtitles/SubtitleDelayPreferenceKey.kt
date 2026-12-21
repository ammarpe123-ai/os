package com.path.player.subtitles

import java.security.MessageDigest

/** Stable, non-reversible preference key for one media/subtitle pair. */
object SubtitleDelayPreferenceKey {
    fun forPair(mediaUri: String, subtitleUri: String): String {
        require(mediaUri.isNotBlank()) { "Media URI cannot be blank." }
        require(subtitleUri.isNotBlank()) { "Subtitle URI cannot be blank." }
        val pair = "${mediaUri.length}:$mediaUri${subtitleUri.length}:$subtitleUri"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(pair.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "subtitle.delay.$digest"
    }
}

object SubtitleDelayPolicy {
    const val MIN_OFFSET_MS = -10_000
    const val MAX_OFFSET_MS = 10_000

    fun normalize(offsetMs: Int): Int = offsetMs.coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)

    /** One nudge from the ±250 ms buttons, clamped so the value can never leave the range. */
    fun step(offsetMs: Int, deltaMs: Int): Int =
        normalize(offsetMs.coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS) + deltaMs)
}
