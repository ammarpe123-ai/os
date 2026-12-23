package com.path.player.feature.player

import android.media.AudioDeviceInfo
import androidx.media3.common.Player
import com.path.player.designsystem.OsNumbers
import kotlin.math.roundToInt

/** Physical output route reported by the platform for the connected audio devices. */
enum class AudioOutputRoute {
    SPEAKER,
    EARPIECE,
    WIRED_HEADPHONES,
    WIRED_HEADSET,
    BLUETOOTH,
    USB,
    HEARING_AID,
    UNKNOWN
}

/**
 * Connected output devices and the most specific one. Android does not expose a supported
 * API for an app to pick the media output route, so this is a status snapshot, never a
 * selector: the platform keeps ownership of routing.
 */
data class AudioRouteSnapshot(
    val routes: List<AudioOutputRoute>,
    val primary: AudioOutputRoute?
) {
    val hasExternal: Boolean
        get() = routes.any {
            it != AudioOutputRoute.SPEAKER &&
                it != AudioOutputRoute.EARPIECE &&
                it != AudioOutputRoute.UNKNOWN
        }

    val isKnown: Boolean get() = routes.isNotEmpty()

    companion object {
        val UNKNOWN = AudioRouteSnapshot(routes = emptyList(), primary = null)
    }
}

/**
 * Truthful audio focus situation derived from Media3 playback suppression. The player keeps
 * requesting focus (`handleAudioFocus = true`); this model only reports what it observes.
 */
enum class AudioFocusState { NO_MEDIA, ACTIVE, TRANSIENT_LOSS, OUTPUT_UNSUITABLE, PAUSED }

/** Which session-bound effects the device actually granted. Nothing here is assumed. */
data class AudioEffectSupport(
    val equalizer: Boolean,
    val bassBoost: Boolean,
    val loudness: Boolean
) {
    val anyAvailable: Boolean get() = equalizer || bassBoost || loudness

    val availableNamesFa: List<String>
        get() = buildList {
            if (equalizer) add("اکولایزر")
            if (bassBoost) add("تقویت باس")
            if (loudness) add("تقویت بلندی صدا")
        }

    val summaryFa: String
        get() = if (anyAvailable) availableNamesFa.joinToString("، ") else "افکت صوتی در دسترس نیست"
}

/** One effect row in the audio panel. Unsupported effects are shown disabled with a reason. */
data class AudioEffectRow(
    val label: String,
    val available: Boolean,
    val hint: String
)

data class AudioSurfaceInput(
    val hasMedia: Boolean,
    val isAudioOnly: Boolean,
    val isPlaying: Boolean,
    val suppressionReason: Int,
    val routes: AudioRouteSnapshot,
    val volume: Float,
    val effects: AudioEffectSupport,
    val hasTranscript: Boolean,
    val queueSize: Int
)

/**
 * Everything the audio surface may render, already resolved to real state. It deliberately
 * carries no route-changing action because the platform does not support one for media.
 */
data class AudioSurfacePlan(
    val isAudioOnly: Boolean,
    val routeLabel: String,
    val routeDetail: String,
    val routeHint: String,
    val focus: AudioFocusState,
    val focusLabel: String,
    val focusHint: String,
    val volume: Float,
    val volumePercent: Int,
    val volumeLabel: String,
    val volumeEnabled: Boolean,
    val effectRows: List<AudioEffectRow>,
    val effectsSummary: String,
    val canChangeRouteInApp: Boolean,
    val statusPills: List<String>
) {
    val showTransientFocusNotice: Boolean get() = focus == AudioFocusState.TRANSIENT_LOSS
}

object AudioSurfaceModel {
    const val ROUTE_UNAVAILABLE_HINT_FA =
        "مسیر خروجی را اندروید تعیین می‌کند؛ اتصال یا قطع هدفون و بلوتوث خودکار اعمال می‌شود. " +
            "تغییر دستی مسیر رسانه در برنامه پشتیبانی نمی‌شود."

    /** Maps a raw `AudioDeviceInfo.type` to a human output route. */
    fun routeForDeviceType(type: Int): AudioOutputRoute = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> AudioOutputRoute.SPEAKER
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> AudioOutputRoute.EARPIECE

        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> AudioOutputRoute.WIRED_HEADPHONES
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> AudioOutputRoute.WIRED_HEADSET

        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET -> AudioOutputRoute.BLUETOOTH

        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_ACCESSORY,
        AudioDeviceInfo.TYPE_USB_HEADSET -> AudioOutputRoute.USB

        AudioDeviceInfo.TYPE_HEARING_AID -> AudioOutputRoute.HEARING_AID
        else -> AudioOutputRoute.UNKNOWN
    }

    fun routeSnapshot(deviceTypes: Collection<Int>): AudioRouteSnapshot {
        val routes = deviceTypes
            .map(::routeForDeviceType)
            .filter { it != AudioOutputRoute.UNKNOWN }
            .distinct()
            .sortedByDescending(::routePriority)
        return AudioRouteSnapshot(routes = routes, primary = routes.firstOrNull())
    }

    fun routeLabel(route: AudioOutputRoute?): String = when (route) {
        AudioOutputRoute.SPEAKER -> "بلندگوی دستگاه"
        AudioOutputRoute.EARPIECE -> "گوشی تلفن"
        AudioOutputRoute.WIRED_HEADPHONES -> "هدفون سیمی"
        AudioOutputRoute.WIRED_HEADSET -> "هدست سیمی"
        AudioOutputRoute.BLUETOOTH -> "بلوتوث"
        AudioOutputRoute.USB -> "خروجی USB"
        AudioOutputRoute.HEARING_AID -> "سمعک"
        AudioOutputRoute.UNKNOWN, null -> "خروجی نامشخص"
    }

    fun focusState(hasMedia: Boolean, isPlaying: Boolean, suppressionReason: Int): AudioFocusState = when {
        !hasMedia -> AudioFocusState.NO_MEDIA
        suppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS ->
            AudioFocusState.TRANSIENT_LOSS
        suppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_UNSUITABLE_AUDIO_OUTPUT ->
            AudioFocusState.OUTPUT_UNSUITABLE
        isPlaying -> AudioFocusState.ACTIVE
        else -> AudioFocusState.PAUSED
    }

    fun clampVolume(value: Float): Float =
        if (!value.isFinite()) 1f else value.coerceIn(0f, 1f)

    fun volumePercent(value: Float): Int = (clampVolume(value) * 100f).roundToInt()

    fun plan(input: AudioSurfaceInput): AudioSurfacePlan {
        val focus = focusState(input.hasMedia, input.isPlaying, input.suppressionReason)
        val volume = clampVolume(input.volume)
        val percent = volumePercent(volume)
        val routeLabel = routeLabel(input.routes.primary)
        val routeDetail = if (input.routes.routes.isEmpty()) {
            "هیچ خروجی صدایی گزارش نشد."
        } else {
            input.routes.routes.joinToString("، ") { routeLabel(it) }
        }

        return AudioSurfacePlan(
            isAudioOnly = input.isAudioOnly,
            routeLabel = routeLabel,
            routeDetail = routeDetail,
            routeHint = ROUTE_UNAVAILABLE_HINT_FA,
            focus = focus,
            focusLabel = focusLabel(focus),
            focusHint = focusHint(focus),
            volume = volume,
            volumePercent = percent,
            volumeLabel = "${OsNumbers.count(percent)}٪",
            volumeEnabled = input.hasMedia,
            effectRows = effectRows(input.effects),
            effectsSummary = input.effects.summaryFa,
            canChangeRouteInApp = false,
            statusPills = statusPills(input, routeLabel)
        )
    }

    private fun statusPills(input: AudioSurfaceInput, routeLabel: String): List<String> = buildList {
        if (input.isAudioOnly) add("صدا")
        if (input.routes.hasExternal) add(routeLabel)
        if (input.hasTranscript) add("متن موجود")
        if (input.queueSize > 1) add("${OsNumbers.count(input.queueSize)} در صف")
    }

    private fun effectRows(support: AudioEffectSupport): List<AudioEffectRow> = listOf(
        AudioEffectRow(
            label = "اکولایزر",
            available = support.equalizer,
            hint = if (support.equalizer) "باندهای واقعی این دستگاه" else "این دستگاه اکولایزر نشستی ارائه نکرد"
        ),
        AudioEffectRow(
            label = "تقویت باس",
            available = support.bassBoost,
            hint = if (support.bassBoost) "قدرت باس این دستگاه" else "این دستگاه تقویت باس ارائه نکرد"
        ),
        AudioEffectRow(
            label = "تقویت بلندی صدا",
            available = support.loudness,
            hint = if (support.loudness) "افزایش بلندی تا سقف دستگاه" else "این دستگاه تقویت بلندی ارائه نکرد"
        )
    )

    private fun focusLabel(focus: AudioFocusState): String = when (focus) {
        AudioFocusState.NO_MEDIA -> "رسانه‌ای در حال پخش نیست"
        AudioFocusState.ACTIVE -> "تمرکز صدا در اختیار پخش‌کننده است"
        AudioFocusState.TRANSIENT_LOSS -> "تمرکز صدا موقتاً از دست رفت"
        AudioFocusState.OUTPUT_UNSUITABLE -> "خروجی صدای فعلی برای پخش مناسب نیست"
        AudioFocusState.PAUSED -> "پخش متوقف است"
    }

    private fun focusHint(focus: AudioFocusState): String = when (focus) {
        AudioFocusState.NO_MEDIA -> "برای دیدن وضعیت صدا، رسانه‌ای را پخش کن."
        AudioFocusState.ACTIVE -> "صدا در حال پخش است؛ برنامهٔ دیگری که تمرکز بگیرد، پخش را موقتاً متوقف می‌کند."
        AudioFocusState.TRANSIENT_LOSS -> "برنامهٔ دیگری تمرکز صدا را گرفته؛ پس از آزادشدن، پخش خودکار ادامه می‌یابد."
        AudioFocusState.OUTPUT_UNSUITABLE -> "هدفون یا خروجی را بررسی کن؛ پخش تا آماده‌شدن خروجی متوقف می‌ماند."
        AudioFocusState.PAUSED -> "با زدن پخش، تمرکز صدا دوباره درخواست می‌شود."
    }

    private fun routePriority(route: AudioOutputRoute): Int = when (route) {
        AudioOutputRoute.HEARING_AID -> 6
        AudioOutputRoute.BLUETOOTH -> 5
        AudioOutputRoute.USB -> 4
        AudioOutputRoute.WIRED_HEADSET -> 3
        AudioOutputRoute.WIRED_HEADPHONES -> 2
        AudioOutputRoute.SPEAKER -> 1
        AudioOutputRoute.EARPIECE -> 1
        AudioOutputRoute.UNKNOWN -> 0
    }
}
