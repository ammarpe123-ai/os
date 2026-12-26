package com.path.player.security.lock

/**
 * Where the device-credential lock is enforced. OS never implements its own PIN or
 * biometric stack; it delegates to the credential the user already trusts on the device.
 */
enum class AppLockScope(
    val storageValue: String,
    val label: String,
    val description: String
) {
    OFF("off", "خاموش", "بدون قفل ورود."),
    ENTIRE_APP("app", "کل برنامه", "برای بازکردن OS باید قفل صفحهٔ دستگاه را تأیید کنی."),
    VAULT_ONLY("vault", "فقط گنجینهٔ خصوصی", "برنامه آزاد است، اما پیش از بازکردن گنجینه باید قفل را تأیید کنی.");

    val isEnabled: Boolean get() = this != OFF

    companion object {
        /**
         * Security-relevant read of the persisted scope. This is the only parser: a second,
         * lenient one would let a caller silently reopen the fail-open hole.
         *
         * An absent value means the user never enabled the lock, so [OFF] is correct. A value that
         * is present but not recognised can only come from corrupted or tampered preferences, and
         * silently treating it as [OFF] would unlock an app the user had locked. It therefore fails
         * closed to the most protective scope. This is recoverable: the gate verifies the device
         * credential, and the user can pick any scope again in Settings.
         */
        fun fromStorageFailClosed(value: String?): AppLockScope = when {
            value == null -> OFF
            else -> entries.firstOrNull { it.storageValue == value } ?: ENTIRE_APP
        }
    }
}

/** How long the app may stay open in the background before the lock returns. */
enum class AppLockTimeout(
    val storageValue: String,
    val label: String,
    val millis: Long
) {
    IMMEDIATE("immediate", "فوری", 0L),
    THIRTY_SECONDS("30s", "۳۰ ثانیه", 30_000L),
    ONE_MINUTE("1m", "۱ دقیقه", 60_000L),
    FIVE_MINUTES("5m", "۵ دقیقه", 300_000L);

    companion object {
        fun fromStorage(value: String?): AppLockTimeout =
            entries.firstOrNull { it.storageValue == value } ?: IMMEDIATE
    }
}

/** Persisted, non-secret lock settings. No credential material is ever stored here. */
data class AppLockSettings(
    val scope: AppLockScope = AppLockScope.OFF,
    val timeout: AppLockTimeout = AppLockTimeout.IMMEDIATE
) {
    val isEnabled: Boolean get() = scope.isEnabled
    val gatesEntireApp: Boolean get() = scope == AppLockScope.ENTIRE_APP
    val gatesVault: Boolean get() = scope.isEnabled

    fun normalized(): AppLockSettings = copy(
        timeout = if (scope == AppLockScope.OFF) AppLockTimeout.IMMEDIATE else timeout
    )

    companion object {
        val DEFAULT = AppLockSettings()
    }
}

/** Pure lock-state rules, unit-tested without an Android runtime. */
object AppLockPolicy {
    /** A cold start with the lock enabled always starts locked. */
    fun lockedAtStart(settings: AppLockSettings): Boolean = settings.isEnabled

    /**
     * Whether returning to the foreground after [backgroundedForMs] must show the lock.
     * A zero timeout relocks on every return; otherwise the app stays open for the grace
     * window the user selected.
     */
    fun shouldLockOnReturn(settings: AppLockSettings, backgroundedForMs: Long): Boolean {
        if (!settings.isEnabled) return false
        return backgroundedForMs.coerceAtLeast(0L) >= settings.timeout.millis
    }

    /** The vault gate is separate from the whole-app gate. */
    fun requiresVaultGate(settings: AppLockSettings): Boolean =
        settings.scope == AppLockScope.VAULT_ONLY

    /** The root gate is only shown for the whole-app scope. */
    fun requiresAppGate(settings: AppLockSettings): Boolean =
        settings.scope == AppLockScope.ENTIRE_APP

    /**
     * True when the selection can actually be enforced. Enabling the lock on a device with
     * no secure lock screen would promise protection that does not exist, so the UI blocks it.
     */
    fun isUsable(settings: AppLockSettings, deviceSecure: Boolean): Boolean =
        !settings.isEnabled || deviceSecure

    /**
     * Defense in depth for settings writes: an enabled lock on a device without a secure lock
     * screen is stored as OFF instead of a promise the platform cannot keep. It never unlocks
     * the running session by itself; the caller still applies the returned settings normally.
     */
    fun enforceDeviceSecure(settings: AppLockSettings, deviceSecure: Boolean): AppLockSettings =
        if (isUsable(settings, deviceSecure)) settings.normalized() else AppLockSettings.DEFAULT

    /**
     * Human-readable state for the settings screen.
     *
     * The label must describe real behaviour: [AppLockTimeout] applies to the whole-app gate
     * only. The vault gate re-arms on every return, so promising a grace window there would be
     * false.
     */
    fun statusLabel(settings: AppLockSettings, deviceSecure: Boolean): String = when {
        !settings.isEnabled -> "قفل خاموش است."
        !deviceSecure -> "قفل صفحهٔ دستگاه تنظیم نشده است؛ OS نمی‌تواند قفل را اجرا کند."
        settings.scope == AppLockScope.ENTIRE_APP ->
            "کل برنامه قفل می‌شود؛ بازگشت پس از ${settings.timeout.label} قفل می‌کند."
        else -> "گنجینهٔ خصوصی قفل می‌شود؛ هر بازگشت به برنامه، گنجینه را دوباره قفل می‌کند."
    }
}
