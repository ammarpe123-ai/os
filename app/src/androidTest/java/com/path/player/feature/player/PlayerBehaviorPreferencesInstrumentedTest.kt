package com.path.player.feature.player

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.path.player.designsystem.SharedPreferencesOsPreferenceStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerBehaviorPreferencesInstrumentedTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() {
        preferences().edit().clear().commit()
    }

    @After
    fun tearDown() {
        preferences().edit().clear().commit()
    }

    private fun preferences() = context.getSharedPreferences(
        PlayerBehaviorStore.PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    private fun store() = PlayerBehaviorStore(SharedPreferencesOsPreferenceStore(preferences()))

    @Test
    fun behaviorPreferencesSurviveStoreRecreation() {
        val expected = PlayerBehaviorPreferences(
            controlScale = OsPlayerControlScale.LARGE,
            gestureMode = OsGestureMode.SEEK_ONLY,
            oneHandMode = true,
            autoHideControls = false,
            keepScreenOn = false,
            defaultSleepTimerMinutes = 45
        )
        store().save(expected)
        assertEquals(expected, store().load())
    }

    @Test
    fun defaultsRemainSafeAndBackwardCompatible() {
        assertEquals(PlayerBehaviorPreferences.DEFAULT, store().load())
    }
}
