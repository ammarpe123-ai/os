package com.path.player.designsystem

import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics

/**
 * AURORA 3.0 accessibility vocabulary.
 *
 * Every icon-only action in OS must carry a Persian description, and the same action must be
 * announced with the same wording wherever it appears. Centralising the strings here stops a
 * screen from shipping "بازگشت" in one place and an empty description in another, and lets a
 * JVM test assert that no label is blank or duplicated by accident.
 *
 * Touch targets: [MIN_TOUCH_TARGET_DP] is the app-wide floor. A user preference may shrink the
 * glyph, never the tappable area (see `PlayerTouchTarget`).
 */
enum class OsActionId {
    BACK,
    CLOSE,
    SEARCH,
    SETTINGS,
    HISTORY,
    MORE,
    PLAY,
    PAUSE,
    REWIND,
    FORWARD,
    NEXT,
    PREVIOUS,
    FULLSCREEN_ENTER,
    FULLSCREEN_EXIT,
    LOCK,
    FAVORITE,
    ADD_TO_PLAYLIST,
    PICTURE_IN_PICTURE,
    SLEEP_TIMER,
    OPEN_VIDEO,
    CHOOSE_FOLDER,
    SCAN_DEVICE,
    REFRESH,
    CLEAR_QUERY,
    SUBTITLE,
    AUDIO,
    VOLUME,
    SPEED
}

object OsA11y {
    const val MIN_TOUCH_TARGET_DP = OsLayoutMetrics.MIN_TOUCH_TARGET_DP

    private val labels: Map<OsActionId, String> = mapOf(
        OsActionId.BACK to "بازگشت",
        OsActionId.CLOSE to "بستن",
        OsActionId.SEARCH to "جست‌وجوی هوشمند رسانه",
        OsActionId.SETTINGS to "تنظیمات",
        OsActionId.HISTORY to "تاریخچهٔ تماشا",
        OsActionId.MORE to "گزینه‌های بیشتر",
        OsActionId.PLAY to "پخش",
        OsActionId.PAUSE to "توقف موقت",
        OsActionId.REWIND to "عقب رفتن",
        OsActionId.FORWARD to "جلو رفتن",
        OsActionId.NEXT to "ویدیوی بعدی",
        OsActionId.PREVIOUS to "ویدیوی قبلی",
        OsActionId.FULLSCREEN_ENTER to "ورود به تمام‌صفحه",
        OsActionId.FULLSCREEN_EXIT to "خروج از تمام‌صفحه",
        OsActionId.LOCK to "قفل کنترل‌ها",
        OsActionId.FAVORITE to "علاقه‌مندی",
        OsActionId.ADD_TO_PLAYLIST to "افزودن به فهرست پخش",
        OsActionId.PICTURE_IN_PICTURE to "تصویر در تصویر",
        OsActionId.SLEEP_TIMER to "تایمر خواب",
        OsActionId.OPEN_VIDEO to "باز کردن فایل ویدیو",
        OsActionId.CHOOSE_FOLDER to "انتخاب پوشه",
        OsActionId.SCAN_DEVICE to "اسکن رسانهٔ دستگاه",
        OsActionId.REFRESH to "تازه‌سازی",
        OsActionId.CLEAR_QUERY to "پاک‌کردن جست‌وجو",
        OsActionId.SUBTITLE to "مدیریت زیرنویس",
        OsActionId.AUDIO to "تنظیمات صدا",
        OsActionId.VOLUME to "تنظیم صدا",
        OsActionId.SPEED to "تغییر سرعت پخش"
    )

    fun label(id: OsActionId): String = labels.getValue(id)

    /** Every id that must be announced; the inventory test walks this list. */
    fun allLabels(): Map<OsActionId, String> = labels
}

/**
 * Marks a clickable, icon-only control: role button plus the shared Persian description. The
 * call site still owns the 48 dp floor ([MIN_TOUCH_TARGET_DP]) because only it knows the glyph size.
 */
fun Modifier.osIconAction(id: OsActionId): Modifier = this
    .semantics(mergeDescendants = true) {
        role = Role.Button
        contentDescription = OsA11y.label(id)
    }

/** Convenience for controls whose description depends on live state (play vs pause). */
fun Modifier.osActionSemantics(description: String): Modifier = this
    .semantics(mergeDescendants = true) {
        role = Role.Button
        contentDescription = description
    }

/**
 * Visible keyboard/D-pad focus ring for a shared interactive surface.
 *
 * Compose already moves focus, but on a TV remote or a hardware keyboard an unfocused control
 * and a focused one look identical when the only feedback is a touch ripple. The ring uses the
 * [OsPalette.focus] role, so it is distinct from the accent (selection) and the error colour
 * (destructive) and never relies on colour alone: it is a 2 dp outline plus the platform's own
 * focus semantics state.
 */
@Composable
fun Modifier.osFocusRing(shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.small): Modifier {
    val ringColor = OsPalette.focus
    var focused by remember { mutableStateOf(false) }
    return this
        .onFocusChanged { focused = it.isFocused }
        .then(if (focused) Modifier.border(OsStroke.focus, ringColor, shape) else Modifier)
}
