package com.path.player.ui.aurora2

import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsNumbers

internal enum class AuroraPlayerToolId {
    PLAYBACK,
    AUDIO,
    SUBTITLE,
    TIMELINE,
    TECHNICAL,
    AUDIO_STUDIO,
    SLEEP,
    QUEUE
}

/** One tool row in the playback sheet. Disabled tools state why, instead of hiding truth. */
internal data class AuroraPlayerTool(
    val id: AuroraPlayerToolId,
    val label: String,
    val enabled: Boolean,
    val hint: String
)

internal data class AuroraPlayerCapabilities(
    val hasMedia: Boolean,
    val hasAudioTracks: Boolean,
    val hasSubtitleTracks: Boolean,
    val hasVideoFormat: Boolean,
    val hasSmartTimeline: Boolean,
    val queueSize: Int,
    val audioStudioAvailable: Boolean,
    val sleepTimerAvailable: Boolean,
    val pipAvailable: Boolean
)

internal data class AuroraPlayerOverlay(
    val showTopBar: Boolean,
    val showTransport: Boolean,
    val showTimeline: Boolean,
    val showInfo: Boolean,
    val showTools: Boolean
)

internal data class AuroraTransportSummary(
    val clock: String,
    val queueLabel: String?
)

internal enum class AuroraPlayerStatusId { SUBTITLES, TRANSCRIPT, QUEUE, ROUTE }

/** A measured fact about the current playback, rendered as a status pill. */
internal data class AuroraPlayerStatus(
    val id: AuroraPlayerStatusId,
    val label: String
)

/**
 * Pure chrome policy for the player. It answers two questions: what may be shown right now,
 * and which tools are genuinely usable. Playback itself stays in Media3 and is untouched.
 */
internal object AuroraPlayerChromeModel {

    fun overlay(
        controlsVisible: Boolean,
        controlsLocked: Boolean,
        isFullscreen: Boolean,
        sheetOpen: Boolean,
        menuOpen: Boolean,
        hasSmartTimeline: Boolean
    ): AuroraPlayerOverlay {
        val visible = controlsVisible && !controlsLocked
        val blockedBySurface = sheetOpen || menuOpen
        return AuroraPlayerOverlay(
            // The top bar owns the overflow menu's anchor. Hiding it while the menu is open
            // would dispose the popup before it can dismiss itself and strand `menuOpen`.
            showTopBar = visible && !sheetOpen,
            showTransport = visible && !blockedBySurface,
            showTimeline = visible && !blockedBySurface && hasSmartTimeline,
            showInfo = visible && !blockedBySurface && !isFullscreen,
            showTools = visible
        )
    }

    fun tools(capabilities: AuroraPlayerCapabilities): List<AuroraPlayerTool> = listOf(
        AuroraPlayerTool(
            id = AuroraPlayerToolId.PLAYBACK,
            label = "سرعت و پروفایل",
            enabled = capabilities.hasMedia,
            hint = if (capabilities.hasMedia) "سرعت پخش و حالت تماشا" else "ویدیویی در حال پخش نیست"
        ),
        AuroraPlayerTool(
            id = AuroraPlayerToolId.AUDIO,
            label = "صدای چندزبانه",
            enabled = capabilities.hasMedia && capabilities.hasAudioTracks,
            hint = if (capabilities.hasAudioTracks) "انتخاب ترک صدا" else "این رسانه ترک صدای جایگزین ندارد"
        ),
        AuroraPlayerTool(
            id = AuroraPlayerToolId.SUBTITLE,
            label = "زیرنویس",
            enabled = capabilities.hasMedia,
            hint = if (capabilities.hasSubtitleTracks) {
                "انتخاب، هم‌زمان‌سازی و ظاهر زیرنویس"
            } else {
                "افزودن زیرنویس، یا ساخت خودکار فارسی پس از نصب مدل"
            }
        ),
        AuroraPlayerTool(
            id = AuroraPlayerToolId.TIMELINE,
            label = "خط زمانی هوشمند",
            enabled = capabilities.hasSmartTimeline,
            hint = if (capabilities.hasSmartTimeline) {
                "فصل‌ها و سکوت‌ها از روی رونویسی"
            } else {
                "بدون رونویسی، خط زمانی ساخته نمی‌شود"
            }
        ),
        AuroraPlayerTool(
            id = AuroraPlayerToolId.TECHNICAL,
            label = "مشخصات فنی",
            enabled = capabilities.hasVideoFormat,
            hint = if (capabilities.hasVideoFormat) "کدک، رزولوشن و مسیر پخش" else "اطلاعات فنی هنوز آماده نیست"
        ),
        AuroraPlayerTool(
            id = AuroraPlayerToolId.AUDIO_STUDIO,
            label = "استودیوی صدا",
            enabled = capabilities.audioStudioAvailable,
            hint = if (capabilities.audioStudioAvailable) "اکولایزر و تقویت صدا" else "افکت صوتی روی این دستگاه در دسترس نیست"
        ),
        AuroraPlayerTool(
            id = AuroraPlayerToolId.SLEEP,
            label = "تایمر خواب",
            enabled = capabilities.sleepTimerAvailable,
            hint = if (capabilities.sleepTimerAvailable) "توقف خودکار پس از زمان مشخص" else "تایمر خواب در دسترس نیست"
        ),
        AuroraPlayerTool(
            id = AuroraPlayerToolId.QUEUE,
            label = "صف پخش",
            enabled = capabilities.queueSize > 1,
            hint = if (capabilities.queueSize > 1) {
                "${OsNumbers.count(capabilities.queueSize)} مورد در صف"
            } else {
                "صفی برای پخش وجود ندارد"
            }
        )
    )

    /**
     * Real, measured facts only. A pill appears when the fact is true and never as decoration.
     */
    fun statuses(
        hasSubtitle: Boolean,
        hasTranscript: Boolean,
        queueSize: Int,
        audioRouteLabel: String? = null
    ): List<AuroraPlayerStatus> = buildList {
        if (hasSubtitle) add(AuroraPlayerStatus(AuroraPlayerStatusId.SUBTITLES, "زیرنویس روشن"))
        if (hasTranscript) add(AuroraPlayerStatus(AuroraPlayerStatusId.TRANSCRIPT, "متن موجود"))
        if (queueSize > 1) {
            add(AuroraPlayerStatus(AuroraPlayerStatusId.QUEUE, "${OsNumbers.count(queueSize)} در صف"))
        }
        if (audioRouteLabel != null) {
            add(AuroraPlayerStatus(AuroraPlayerStatusId.ROUTE, audioRouteLabel))
        }
    }

    fun transport(positionMs: Long, durationMs: Long, queueIndex: Int, queueSize: Int): AuroraTransportSummary =
        AuroraTransportSummary(
            clock = OsBidiText.clockPair(positionMs, durationMs),
            queueLabel = if (queueSize > 1 && queueIndex in 0 until queueSize) {
                "${OsNumbers.count(queueIndex + 1)} از ${OsNumbers.count(queueSize)}"
            } else null
        )

    fun pipEnabled(pipAvailable: Boolean, hasMedia: Boolean, isFullscreen: Boolean): Boolean =
        pipAvailable && hasMedia && isFullscreen
}
