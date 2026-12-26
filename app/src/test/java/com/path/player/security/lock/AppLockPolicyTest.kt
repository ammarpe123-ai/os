package com.path.player.security.lock

import com.path.player.designsystem.OsPreferenceStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakePreferenceStore : OsPreferenceStore {
    val strings = mutableMapOf<String, String>()
    val booleans = mutableMapOf<String, Boolean>()

    override fun getString(key: String, defaultValue: String?): String? = strings[key] ?: defaultValue
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = booleans[key] ?: defaultValue
    override fun putString(key: String, value: String) {
        strings[key] = value
    }

    override fun putBoolean(key: String, value: Boolean) {
        booleans[key] = value
    }
}

class AppLockPolicyTest {
    private val enabledApp = AppLockSettings(AppLockScope.ENTIRE_APP, AppLockTimeout.THIRTY_SECONDS)
    private val enabledVault = AppLockSettings(AppLockScope.VAULT_ONLY, AppLockTimeout.IMMEDIATE)

    @Test
    fun `off scope never locks`() {
        val settings = AppLockSettings.DEFAULT
        assertFalse(AppLockPolicy.lockedAtStart(settings))
        assertFalse(AppLockPolicy.shouldLockOnReturn(settings, 0L))
        assertFalse(AppLockPolicy.shouldLockOnReturn(settings, 10_000_000L))
        assertFalse(AppLockPolicy.requiresVaultGate(settings))
    }

    @Test
    fun `enabled scope locks at cold start`() {
        assertTrue(AppLockPolicy.lockedAtStart(enabledApp))
        assertTrue(AppLockPolicy.lockedAtStart(enabledVault))
    }

    @Test
    fun `grace window keeps the app open before the timeout`() {
        assertFalse(AppLockPolicy.shouldLockOnReturn(enabledApp, 29_999L))
        assertTrue(AppLockPolicy.shouldLockOnReturn(enabledApp, 30_000L))
        assertTrue(AppLockPolicy.shouldLockOnReturn(enabledApp, 300_000L))
    }

    @Test
    fun `immediate timeout relocks on any return`() {
        assertTrue(AppLockPolicy.shouldLockOnReturn(enabledVault, 0L))
        assertTrue(AppLockPolicy.shouldLockOnReturn(enabledVault, 1L))
    }

    @Test
    fun `negative elapsed time is treated as zero`() {
        assertTrue(AppLockPolicy.shouldLockOnReturn(enabledVault, -5_000L))
        assertFalse(AppLockPolicy.shouldLockOnReturn(enabledApp, -5_000L))
    }

    @Test
    fun `vault gate is only separate for the vault scope`() {
        assertTrue(AppLockPolicy.requiresVaultGate(enabledVault))
        assertFalse(AppLockPolicy.requiresVaultGate(enabledApp))
        assertFalse(AppLockPolicy.requiresVaultGate(AppLockSettings.DEFAULT))
    }

    @Test
    fun `vault status copy never promises a grace window it does not grant`() {
        // The vault gate re-arms on every return, so the label must not advertise the
        // configured AppLockTimeout for that scope.
        val vault = AppLockSettings(AppLockScope.VAULT_ONLY, AppLockTimeout.FIVE_MINUTES)
        val label = AppLockPolicy.statusLabel(vault, deviceSecure = true)
        assertFalse(label.contains(AppLockTimeout.FIVE_MINUTES.label))

        val app = AppLockSettings(AppLockScope.ENTIRE_APP, AppLockTimeout.FIVE_MINUTES)
        assertTrue(AppLockPolicy.statusLabel(app, deviceSecure = true).contains(AppLockTimeout.FIVE_MINUTES.label))
    }

    @Test
    fun `app gate is only shown for the whole-app scope`() {
        assertTrue(AppLockPolicy.requiresAppGate(enabledApp))
        assertFalse(AppLockPolicy.requiresAppGate(enabledVault))
        assertFalse(AppLockPolicy.requiresAppGate(AppLockSettings.DEFAULT))
    }

    @Test
    fun `scope targets the expected surface`() {
        assertTrue(enabledApp.gatesEntireApp)
        assertTrue(enabledApp.gatesVault)
        assertTrue(enabledVault.gatesVault)
        assertFalse(enabledVault.gatesEntireApp)
    }

    @Test
    fun `usability requires a secure device only when enabled`() {
        assertTrue(AppLockPolicy.isUsable(AppLockSettings.DEFAULT, deviceSecure = false))
        assertFalse(AppLockPolicy.isUsable(enabledApp, deviceSecure = false))
        assertTrue(AppLockPolicy.isUsable(enabledApp, deviceSecure = true))
    }

    @Test
    fun `off scope forces the timeout back to immediate when normalized`() {
        val settings = AppLockSettings(AppLockScope.OFF, AppLockTimeout.FIVE_MINUTES).normalized()
        assertEquals(AppLockTimeout.IMMEDIATE, settings.timeout)
    }
}

class AppLockStoreTest {
    @Test
    fun `defaults are off and immediate`() {
        val store = AppLockStore(FakePreferenceStore())
        assertEquals(AppLockSettings.DEFAULT, store.load())
    }

    @Test
    fun `save and load round-trips the settings`() {
        val preferences = FakePreferenceStore()
        val store = AppLockStore(preferences)
        val settings = AppLockSettings(AppLockScope.VAULT_ONLY, AppLockTimeout.ONE_MINUTE)

        store.save(settings)

        assertEquals(settings, store.load())
        assertEquals("vault", preferences.strings[AppLockStore.KEY_SCOPE])
        assertEquals("1m", preferences.strings[AppLockStore.KEY_TIMEOUT])
    }

    @Test
    fun `unknown stored scope fails closed instead of unlocking`() {
        // A stored-but-unrecognised scope can only come from corrupted or tampered preferences.
        // Treating it as OFF would silently unlock an app the user had locked, so the read must
        // fail closed to the most protective scope; an unknown timeout already falls back to the
        // strictest window.
        val preferences = FakePreferenceStore()
        preferences.strings[AppLockStore.KEY_SCOPE] = "tampered"
        preferences.strings[AppLockStore.KEY_TIMEOUT] = "forever"

        val loaded = AppLockStore(preferences).load()

        assertEquals(AppLockScope.ENTIRE_APP, loaded.scope)
        assertEquals(AppLockTimeout.IMMEDIATE, loaded.timeout)
        assertTrue(AppLockPolicy.lockedAtStart(loaded))
    }

    @Test
    fun `absent scope is still off because nothing was ever enabled`() {
        val preferences = FakePreferenceStore()

        val loaded = AppLockStore(preferences).load()

        assertEquals(AppLockSettings.DEFAULT, loaded)
        assertFalse(AppLockPolicy.lockedAtStart(loaded))
    }

    @Test
    fun `fail closed read never invents a lock on a device without a secure lock screen`() {
        // The fail-closed scope is only allowed because the gate stays recoverable: the same
        // device check used for settings writes downgrades it instead of trapping the user.
        val corrupted = AppLockSettings(
            AppLockScope.fromStorageFailClosed("tampered"),
            AppLockTimeout.IMMEDIATE
        )
        assertEquals(AppLockScope.ENTIRE_APP, corrupted.scope)
        assertEquals(AppLockSettings.DEFAULT, AppLockPolicy.enforceDeviceSecure(corrupted, deviceSecure = false))
        assertEquals(corrupted, AppLockPolicy.enforceDeviceSecure(corrupted, deviceSecure = true))
    }

    @Test
    fun `off scope stores immediate timeout`() {
        val preferences = FakePreferenceStore()
        val store = AppLockStore(preferences)

        store.save(AppLockSettings(AppLockScope.OFF, AppLockTimeout.FIVE_MINUTES))

        assertEquals("off", preferences.strings[AppLockStore.KEY_SCOPE])
        assertEquals("immediate", preferences.strings[AppLockStore.KEY_TIMEOUT])
    }
}
