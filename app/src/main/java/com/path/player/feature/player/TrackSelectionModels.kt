package com.path.player.feature.player

import androidx.media3.common.Format
import androidx.media3.common.Tracks
import java.util.Locale

/** Stable UI model and helpers for selecting audio/video/subtitle tracks. */
internal data class TrackOption(
    val key: String,
    val label: String,
    val group: Tracks.Group,
    val trackIndex: Int,
    val fingerprint: String,
    val selected: Boolean
)

internal fun trackPreferenceKey(mediaUri: String, trackType: Int): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
        .digest(mediaUri.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
    return "track.$trackType.$digest"
}

internal fun trackPreferenceDisabledKey(mediaUri: String): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
        .digest(mediaUri.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
    return "track.subtitles.disabled.$digest"
}

internal fun selectedTrackFormat(tracks: Tracks, type: Int): Format? =
    tracks.groups.asSequence()
        .filter { it.type == type }
        .mapNotNull { group ->
            (0 until group.length)
                .firstOrNull { group.isTrackSelected(it) }
                ?.let { group.getTrackFormat(it) }
        }
        .firstOrNull()

internal fun trackFingerprint(
    language: String?,
    label: String?,
    sampleMimeType: String?,
    codecs: String?,
    channelCount: Int,
    roleFlags: Int = 0,
    selectionFlags: Int = 0
): String = listOfNotNull(
    language,
    label,
    sampleMimeType,
    codecs,
    channelCount.takeIf { it > 0 }?.toString(),
    roleFlags.takeIf { it != 0 }?.let { "r$it" },
    selectionFlags.takeIf { it != 0 }?.let { "s$it" }
).joinToString("|").lowercase(Locale.ROOT)

internal data class SubtitleTrackIdentity(
    val mimeType: String?,
    val id: String?,
    val label: String?,
    val language: String?
)

/**
 * Matches the subtitle that was just attached. It never falls back to the first
 * unrelated text track; when identity cannot be proven it returns null and leaves
 * the player's current selection alone.
 */
internal object AttachedSubtitleMatcher {
    fun best(
        candidates: List<SubtitleTrackIdentity>,
        mimeType: String?,
        uri: String?,
        fileName: String?,
        languageTag: String?
    ): Int? {
        if (candidates.isEmpty()) return null
        if (uri != null) {
            candidates.indexOfFirst { it.id == uri }.takeIf { it >= 0 }?.let { return it }
        }
        if (fileName != null) {
            candidates.indexOfFirst {
                it.label?.contains(fileName, ignoreCase = true) == true
            }.takeIf { it >= 0 }?.let { return it }
        }
        if (mimeType != null) {
            val mimeMatches = candidates.indices.filter { candidates[it].mimeType == mimeType }
            if (mimeMatches.isNotEmpty()) {
                val language = languageTag?.replace('_', '-')?.lowercase()
                if (language != null) {
                    val languageMatches = mimeMatches.filter {
                        candidates[it].language?.replace('_', '-')?.lowercase() == language
                    }
                    if (languageMatches.size == 1) return languageMatches.single()
                }
                if (mimeMatches.size == 1) return mimeMatches.single()
            }
        }
        return null
    }
}

internal fun trackOptions(tracks: Tracks, type: Int): List<TrackOption> =
    tracks.groups.flatMapIndexed { groupIndex, group ->
        if (group.type != type || !group.isSupported) emptyList()
        else (0 until group.length).mapNotNull { trackIndex ->
            if (!group.isTrackSupported(trackIndex)) return@mapNotNull null
            val format = group.getTrackFormat(trackIndex)
            val language = format.language?.takeIf { it.isNotBlank() && it != "und" }
            val description = format.label?.takeIf { it.isNotBlank() }
            val fallback = language ?: format.sampleMimeType ?: ("Track " + (trackIndex + 1))
            TrackOption(
                key = groupIndex.toString() + "-" + trackIndex + "-" + type,
                label = listOfNotNull(description, language).distinct().joinToString(" • ").ifBlank { fallback },
                group = group,
                trackIndex = trackIndex,
                fingerprint = trackFingerprint(
                    language = language,
                    label = description,
                    sampleMimeType = format.sampleMimeType,
                    codecs = format.codecs,
                    channelCount = format.channelCount,
                    roleFlags = format.roleFlags,
                    selectionFlags = format.selectionFlags
                ),
                selected = group.isTrackSelected(trackIndex)
            )
        }
    }
