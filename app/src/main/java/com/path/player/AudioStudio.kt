package com.path.player

import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class AudioStudioBand(
    val index: Int,
    val centerFrequencyHz: Int,
    val minLevelMb: Int,
    val maxLevelMb: Int
)

data class AudioStudioSettings(
    val enabled: Boolean = true,
    val bandLevelsMb: List<Int> = emptyList(),
    val bassStrength: Int = 0,
    val loudnessGainMb: Int = 0
) {
    fun normalized(bands: List<AudioStudioBand>): AudioStudioSettings {
        // An audio session without a usable equalizer exposes no bands. Collapsing the saved
        // levels to an empty list here would then be persisted back and destroy the user's
        // per-media settings before the effects become available.
        val levels = if (bands.isEmpty()) {
            bandLevelsMb
        } else {
            bands.mapIndexed { index, band ->
                (bandLevelsMb.getOrNull(index) ?: 0).coerceIn(band.minLevelMb, band.maxLevelMb)
            }
        }
        return copy(
            bandLevelsMb = levels,
            bassStrength = bassStrength.coerceIn(0, 700),
            loudnessGainMb = loudnessGainMb.coerceIn(0, MAX_LOUDNESS_GAIN_MB)
        )
    }

    companion object {
        const val MAX_LOUDNESS_GAIN_MB = 600
    }
}

/**
 * Wraps Android's session-bound audio effects. Each effect is optional:
 * devices without an implementation still retain the rest of the player.
 */
class AudioStudioController(audioSessionId: Int) {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    val bands: List<AudioStudioBand>
    val equalizerAvailable: Boolean
    val bassBoostAvailable: Boolean
    val loudnessAvailable: Boolean

    init {
        var eq: Equalizer? = null
        var bass: BassBoost? = null
        var loudness: LoudnessEnhancer? = null
        if (audioSessionId > 0) {
            eq = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
            bass = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
            loudness = runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull()
        }
        equalizer = eq
        bassBoost = bass
        loudnessEnhancer = loudness
        equalizerAvailable = runCatching { eq?.hasControl() == true }.getOrDefault(false)
        bassBoostAvailable = runCatching { bass?.hasControl() == true }.getOrDefault(false)
        loudnessAvailable = runCatching { loudness?.hasControl() == true }.getOrDefault(false)
        bands = eq?.takeIf { equalizerAvailable }?.let { effect ->
            runCatching {
                val range = effect.bandLevelRange
                (0 until effect.numberOfBands.toInt()).map { index ->
                    val centerMilliHz = effect.getCenterFreq(index.toShort()).toInt()
                    AudioStudioBand(
                        index = index,
                        centerFrequencyHz = (centerMilliHz / 1000).coerceAtLeast(1),
                        minLevelMb = range[0].toInt(),
                        maxLevelMb = range[1].toInt()
                    )
                }
            }.getOrDefault(emptyList())
        } ?: emptyList()
    }

    fun apply(input: AudioStudioSettings) {
        val settings = input.normalized(bands)
        runCatching {
            equalizer?.let { effect ->
                effect.enabled = settings.enabled
                if (settings.enabled) {
                    settings.bandLevelsMb.forEachIndexed { index, level ->
                        if (index < effect.numberOfBands.toInt()) {
                            effect.setBandLevel(index.toShort(), level.toShort())
                        }
                    }
                }
            }
        }
        runCatching {
            bassBoost?.let { effect ->
                effect.enabled = settings.enabled
                if (settings.enabled) effect.setStrength(settings.bassStrength.toShort())
            }
        }
        runCatching {
            loudnessEnhancer?.let { effect ->
                effect.enabled = settings.enabled
                if (settings.enabled) effect.setTargetGain(settings.loudnessGainMb)
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
    }
}

object AudioStudioSettingsStore {
    fun load(preferences: SharedPreferences, mediaKey: String, bands: List<AudioStudioBand>): AudioStudioSettings {
        val key = keyFor(mediaKey)
        val raw = preferences.getString(key, null) ?: return AudioStudioSettings().normalized(bands)
        return runCatching {
            val json = JSONObject(raw)
            val levels = json.optJSONArray("bands") ?: JSONArray()
            AudioStudioSettings(
                enabled = json.optBoolean("enabled", true),
                bandLevelsMb = (0 until levels.length()).map { levels.optInt(it, 0) },
                bassStrength = json.optInt("bass", 0),
                loudnessGainMb = json.optInt("loudness", 0)
            ).normalized(bands)
        }.getOrDefault(AudioStudioSettings().normalized(bands))
    }

    fun save(preferences: SharedPreferences, mediaKey: String, settings: AudioStudioSettings) {
        val json = JSONObject()
            .put("enabled", settings.enabled)
            .put("bass", settings.bassStrength)
            .put("loudness", settings.loudnessGainMb)
        val levels = JSONArray()
        settings.bandLevelsMb.forEach(levels::put)
        json.put("bands", levels)
        preferences.edit().putString(keyFor(mediaKey), json.toString()).apply()
    }

    private fun keyFor(mediaKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(mediaKey.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "media.$digest"
    }
}

enum class AudioStudioPreset {
    FLAT, VOICE, CINEMA, BASS
}

fun AudioStudioSettings.withPreset(
    preset: AudioStudioPreset,
    bands: List<AudioStudioBand>
): AudioStudioSettings {
    val levels = bands.map { band ->
        val frequency = band.centerFrequencyHz
        val desired = when (preset) {
            AudioStudioPreset.FLAT -> 0
            AudioStudioPreset.VOICE -> when {
                frequency < 250 -> -250
                frequency < 1000 -> 100
                frequency < 5000 -> 350
                else -> 100
            }
            AudioStudioPreset.CINEMA -> when {
                frequency < 150 -> 250
                frequency < 500 -> 50
                frequency < 3000 -> -100
                else -> 250
            }
            AudioStudioPreset.BASS -> when {
                frequency < 250 -> 500
                frequency < 1000 -> 150
                frequency < 5000 -> -100
                else -> 100
            }
        }
        desired.coerceIn(band.minLevelMb, band.maxLevelMb)
    }
    return copy(
        enabled = true,
        bandLevelsMb = levels,
        bassStrength = when (preset) {
            AudioStudioPreset.BASS, AudioStudioPreset.CINEMA -> 350
            else -> 0
        },
        loudnessGainMb = 0
    ).normalized(bands)
}
