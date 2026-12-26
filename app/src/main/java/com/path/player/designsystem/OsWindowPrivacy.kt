package com.path.player.designsystem

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/**
 * Screenshot / screen-recording / cast protection for the surfaces that show real secrets.
 *
 * `FLAG_SECURE` is a property of the *window*, not of a composable, so it is applied only while a
 * secret-bearing surface is actually composed and is removed again on dispose. Ordinary playback,
 * library browsing and casting therefore stay unaffected.
 */
object OsWindowPrivacy {
    /** True when the host window must carry `FLAG_SECURE`. Pure so the rule is unit-tested. */
    fun shouldSecure(
        vaultSurfaceVisible: Boolean,
        pairingSecretVisible: Boolean,
        vaultMediaActive: Boolean
    ): Boolean = vaultSurfaceVisible || pairingSecretVisible || vaultMediaActive
}

/**
 * Applies [OsWindowPrivacy] to the current Activity window while [enabled] is true.
 *
 * The viewer/MediaProjection pipeline is blocked by the platform once the flag is set, which also
 * stops casting and mirroring of these frames. On dispose the flag is cleared, so leaving the vault
 * (or the player, for ordinary media) restores normal capture behaviour.
 *
 * Two surfaces can be composed over the same window at once — the vault screen under the player it
 * launched, for example — so the flag is reference counted per window. A plain add/clear pair would
 * drop protection as soon as either owner disposed.
 */
@Composable
fun OsSecureWindow(enabled: Boolean) {
    val view = LocalView.current
    val window = view.context.findHostActivity()?.window
    DisposableEffect(window, enabled) {
        if (window == null || !enabled) {
            onDispose { }
        } else {
            acquire(window)
            onDispose { release(window) }
        }
    }
}

private val secureOwners = mutableMapOf<Window, Int>()

private fun acquire(window: Window) {
    synchronized(secureOwners) {
        val owners = (secureOwners[window] ?: 0) + 1
        secureOwners[window] = owners
        if (owners == 1) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}

private fun release(window: Window) {
    synchronized(secureOwners) {
        val owners = (secureOwners[window] ?: 0) - 1
        if (owners > 0) {
            secureOwners[window] = owners
        } else {
            secureOwners.remove(window)
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
