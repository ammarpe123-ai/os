package com.path.player.feature.player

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

class PlayerBehaviorPreferencesTest {
    @Test
    fun `defaults keep gestures enabled and standard controls`() {
        val preferences = PlayerBehaviorStore(FakePreferenceStore()).load()

        assertEquals(PlayerBehaviorPreferences.DEFAULT, preferences)
        assertEquals(OsPlayerControlScale.STANDARD, preferences.controlScale)
        assertEquals(OsGestureMode.ALL, preferences.gestureMode)
        assertFalse(preferences.oneHandMode)
        assertTrue(preferences.autoHideControls)
        assertEquals(7, preferences.autoHideDelaySeconds)
        assertTrue(preferences.keepScreenOn)
        assertEquals(30, preferences.defaultSleepTimerMinutes)
    }

    @Test
    fun `save and load round-trips every behaviour preference`() {
        val store = FakePreferenceStore()
        val behaviorStore = PlayerBehaviorStore(store)
        val preferences = PlayerBehaviorPreferences(
            controlScale = OsPlayerControlScale.LARGE,
            gestureMode = OsGestureMode.SEEK_ONLY,
            oneHandMode = true,
            autoHideControls = false,
            autoHideDelaySeconds = 10,
            keepScreenOn = false,
            defaultSleepTimerMinutes = 45
        )

        behaviorStore.save(preferences)

        assertEquals(preferences, behaviorStore.load())
        assertEquals("large", store.strings[PlayerBehaviorStore.KEY_CONTROL_SCALE])
        assertEquals("seek_only", store.strings[PlayerBehaviorStore.KEY_GESTURE_MODE])
        assertEquals("10", store.strings[PlayerBehaviorStore.KEY_AUTO_HIDE_SECONDS])
        assertEquals("45", store.strings[PlayerBehaviorStore.KEY_SLEEP_TIMER_MINUTES])
    }

    @Test
    fun `unknown stored values fall back to safe defaults`() {
        val store = FakePreferenceStore()
        store.strings[PlayerBehaviorStore.KEY_CONTROL_SCALE] = "huge"
        store.strings[PlayerBehaviorStore.KEY_GESTURE_MODE] = "telepathy"
        store.strings[PlayerBehaviorStore.KEY_AUTO_HIDE_SECONDS] = "999"
        store.strings[PlayerBehaviorStore.KEY_SLEEP_TIMER_MINUTES] = "999"

        val preferences = PlayerBehaviorStore(store).load()

        assertEquals(OsPlayerControlScale.STANDARD, preferences.controlScale)
        assertEquals(OsGestureMode.ALL, preferences.gestureMode)
        assertEquals(7, preferences.autoHideDelaySeconds)
        assertEquals(30, preferences.defaultSleepTimerMinutes)
    }

    @Test
    fun `gesture mode exposes consistent capability flags`() {
        assertTrue(OsGestureMode.ALL.allowsSwipeSeek)
        assertTrue(OsGestureMode.ALL.allowsVerticalGestures)
        assertTrue(OsGestureMode.ALL.allowsDoubleTapSeek)

        assertTrue(OsGestureMode.SEEK_ONLY.allowsSwipeSeek)
        assertFalse(OsGestureMode.SEEK_ONLY.allowsVerticalGestures)
        assertTrue(OsGestureMode.SEEK_ONLY.allowsDoubleTapSeek)

        assertFalse(OsGestureMode.VERTICAL_ONLY.allowsSwipeSeek)
        assertTrue(OsGestureMode.VERTICAL_ONLY.allowsVerticalGestures)
        assertFalse(OsGestureMode.VERTICAL_ONLY.allowsDoubleTapSeek)

        assertFalse(OsGestureMode.NONE.allowsSwipeSeek)
        assertFalse(OsGestureMode.NONE.allowsVerticalGestures)
        assertFalse(OsGestureMode.NONE.allowsDoubleTapSeek)
    }
}
