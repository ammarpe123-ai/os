package com.path.player.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The OS icon vocabulary.
 *
 * One concept maps to exactly one glyph for the whole app, so a screen cannot pick a passable
 * Material icon that disagrees with the same action elsewhere. Two rules decide the style:
 *
 * 1. **Transport over media is filled.** Play, pause, fullscreen-enter and fullscreen-exit sit on
 *    video and read as solid shapes there — a hairline glyph disappears on a bright frame.
 * 2. **Everything else is outlined.** Navigation, lists, menus, status and dialogs use the
 *    outlined family, including the lock toggle and the audio/speed tools.
 *
 * Direction-sensitive glyphs use the AutoMirrored variants so RTL Persian reverses them without a
 * second asset. Nothing here is decorative: an icon-only control still needs an [OsA11y] label.
 */
object OsIconography {
    // Navigation and structure
    val home: ImageVector = Icons.Outlined.Home
    val library: ImageVector = Icons.Outlined.VideoLibrary
    val folder: ImageVector = Icons.Outlined.FolderOpen
    val studio: ImageVector = Icons.Outlined.AutoAwesome
    val playlist: ImageVector = Icons.AutoMirrored.Outlined.PlaylistPlay
    val settings: ImageVector = Icons.Outlined.Settings
    val history: ImageVector = Icons.Outlined.History
    val movie: ImageVector = Icons.Outlined.Movie
    val series: ImageVector = Icons.Outlined.LiveTv
    val search: ImageVector = Icons.Outlined.Search

    // Movement and dismissal
    val back: ImageVector = Icons.AutoMirrored.Outlined.ArrowBack
    /** RTL-aware "leads to the next screen" chevron, not a back affordance. */
    val chevronForward: ImageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft
    val expandMore: ImageVector = Icons.Outlined.ExpandMore
    val close: ImageVector = Icons.Outlined.Close
    val add: ImageVector = Icons.Outlined.Add
    val check: ImageVector = Icons.Outlined.Check
    /** Per-item overflow on a card or row. */
    val moreVertical: ImageVector = Icons.Outlined.MoreVert
    /** Overflow inside the navigation bar, where the row is horizontal. */
    val moreHorizontal: ImageVector = Icons.Outlined.MoreHoriz

    // State pairs (never the same glyph, so state is not colour-only)
    val favoriteOn: ImageVector = Icons.Outlined.Favorite
    val favoriteOff: ImageVector = Icons.Outlined.FavoriteBorder
    val volumeOn: ImageVector = Icons.AutoMirrored.Outlined.VolumeUp
    val volumeOff: ImageVector = Icons.AutoMirrored.Outlined.VolumeOff
    val locked: ImageVector = Icons.Outlined.Lock
    val unlocked: ImageVector = Icons.Outlined.LockOpen

    // Feedback
    val info: ImageVector = Icons.Outlined.Info
    val success: ImageVector = Icons.Outlined.CheckCircle
    val warning: ImageVector = Icons.Outlined.WarningAmber
    val error: ImageVector = Icons.Outlined.ErrorOutline
    val help: ImageVector = Icons.Outlined.HelpOutline
    val delete: ImageVector = Icons.Outlined.DeleteOutline

    // Player transport (filled, see rule 1) and player tools (outlined, rule 2)
    val playFilled: ImageVector = Icons.Filled.PlayArrow
    val pauseFilled: ImageVector = Icons.Filled.Pause
    val fullscreenEnter: ImageVector = Icons.Filled.Fullscreen
    val fullscreenExit: ImageVector = Icons.Outlined.FullscreenExit
    val next: ImageVector = Icons.Outlined.SkipNext
    val previous: ImageVector = Icons.Outlined.SkipPrevious
    val subtitles: ImageVector = Icons.Outlined.Subtitles
    val audioTrack: ImageVector = Icons.Outlined.Audiotrack
    val speed: ImageVector = Icons.Outlined.Speed
    val tools: ImageVector = Icons.Outlined.Tune
    val sleepTimer: ImageVector = Icons.Outlined.Bedtime
    val pictureInPicture: ImageVector = Icons.Outlined.PictureInPictureAlt
    val aspectRatio: ImageVector = Icons.Outlined.AspectRatio
    val orientation: ImageVector = Icons.Outlined.ScreenRotation
}
