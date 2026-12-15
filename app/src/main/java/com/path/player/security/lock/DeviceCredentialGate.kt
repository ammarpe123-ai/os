package com.path.player.security.lock

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent

/**
 * Thin adapter over the platform lock-screen credential prompt (`KeyguardManager`). The
 * verification happens in the system process, so OS never sees the PIN, pattern, password
 * or biometric data. `createConfirmDeviceCredentialIntent` returns null when no secure lock
 * screen is configured, which the UI reports instead of pretending the app is protected.
 */
class DeviceCredentialGate(private val context: Context) {
    private val keyguard: KeyguardManager?
        get() = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

    fun isDeviceSecure(): Boolean = keyguard?.isDeviceSecure == true

    fun createPromptIntent(title: String, description: String): Intent? =
        keyguard?.createConfirmDeviceCredentialIntent(title, description)
}
