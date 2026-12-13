package com.path.player.feature.player

import androidx.media3.common.Format
import androidx.media3.common.Tracks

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

internal fun selectedTrackFormat(tracks: Tracks, type: Int): Format? {
    val selectedGroup = tracks.groups.firstOrNull { it.type == type }
        ?: return null
    val selectedIndex = (0 until selectedGroup.length)
        .firstOrNull { selectedGroup.isTrackSelected(it) }
        ?: return null
    return selectedGroup.getTrackFormat(selectedIndex)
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
                fingerprint = listOfNotNull(language, description, format.sampleMimeType, format.codecs, format.channelCount.takeIf { it > 0 }?.toString()).joinToString("|").lowercase(),
                selected = group.isTrackSelected(trackIndex)
            )
        }
    }
