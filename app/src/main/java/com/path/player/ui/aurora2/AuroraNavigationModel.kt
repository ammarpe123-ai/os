package com.path.player.ui.aurora2

import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.os4.OsExperienceMode
import com.path.player.ui.OsMainDestination
import com.path.player.ui.OsNavigationModel

internal enum class AuroraNavLayout { BOTTOM_BAR, RAIL }

internal data class AuroraNavRow(
    val destination: OsMainDestination?,
    val label: String,
    val hint: String,
    val isHistory: Boolean = false
)

/**
 * Adaptive navigation plan. The destination model stays authoritative; this only decides
 * how it is presented and keeps the "more" sheet honest about what is available.
 */
internal object AuroraNavigationModel {

    fun layoutFor(widthDp: Int): AuroraNavLayout =
        if (OsLayoutMetrics.isExpandedWidth(widthDp)) AuroraNavLayout.RAIL else AuroraNavLayout.BOTTOM_BAR

    fun bottomTabs(mode: OsExperienceMode): List<OsMainDestination> =
        OsNavigationModel.primaryFor(mode)

    fun overflowRows(mode: OsExperienceMode, historyAvailable: Boolean): List<AuroraNavRow> {
        val rows = OsNavigationModel.overflowFor(mode).map { destination ->
            AuroraNavRow(
                destination = destination,
                label = destination.label,
                hint = when (destination) {
                    OsMainDestination.STUDIO -> "مدیریت مدل‌ها، گنجینه، پشتیبان و ابزارها"
                    OsMainDestination.SETTINGS -> "ظاهر، پخش، زیرنویس و امنیت"
                    else -> ""
                }
            )
        }
        return if (historyAvailable) {
            rows + AuroraNavRow(
                destination = null,
                label = "تاریخچه",
                hint = "ادامهٔ تماشا و پاک‌کردن تاریخچه",
                isHistory = true
            )
        } else rows
    }

    fun activeTab(selected: OsMainDestination): OsMainDestination? =
        OsNavigationModel.activeTab(selected)

    fun moreTabActive(selected: OsMainDestination): Boolean =
        !OsNavigationModel.isPrimary(selected)

    /** Phone labels must stay short; the rail can afford the same strings. */
    fun label(destination: OsMainDestination): String = destination.label
}
